package chronos.tech.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class LoginRateLimitFilter extends OncePerRequestFilter {
    private static final Logger LOGGER = LoggerFactory.getLogger(LoginRateLimitFilter.class);
    private final ConcurrentHashMap<String, FailureWindow> failuresByAddress = new ConcurrentHashMap<>();
    private final AtomicLong requestCount = new AtomicLong();
    private final int maxFailures;
    private final long windowMillis;

    public LoginRateLimitFilter(
            @Value("${security.login.rate-limit.max-failures:20}") int maxFailures,
            @Value("${security.login.rate-limit.window-seconds:900}") long windowSeconds) {
        if (maxFailures < 1 || windowSeconds < 1) {
            throw new IllegalArgumentException("Login rate limit values must be positive");
        }
        this.maxFailures = maxFailures;
        this.windowMillis = Math.multiplyExact(windowSeconds, 1000L);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equalsIgnoreCase(request.getMethod())
                || !"/auth/login".equals(request.getServletPath());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long now = System.currentTimeMillis();
        String address = request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
        FailureWindow existing = failuresByAddress.get(address);

        if (existing != null && now - existing.startedAtMillis() < windowMillis
                && existing.failures() >= maxFailures) {
            long retrySeconds = Math.max(1, (windowMillis - (now - existing.startedAtMillis()) + 999) / 1000);
            response.setStatus(429);
            response.setHeader("Retry-After", Long.toString(retrySeconds));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"status\":429,\"message\":\"Muitas tentativas de login. Tente novamente mais tarde.\"}");
            return;
        }

        chain.doFilter(request, response);
        if (response.getStatus() == HttpServletResponse.SC_UNAUTHORIZED) {
            FailureWindow updated = failuresByAddress.compute(address, (key, current) -> {
                if (current == null || now - current.startedAtMillis() >= windowMillis) {
                    return new FailureWindow(now, 1);
                }
                return new FailureWindow(current.startedAtMillis(), current.failures() + 1);
            });
            if (updated.failures() == maxFailures) {
                LOGGER.warn("Login failure limit reached for a client address");
            }
            if (requestCount.incrementAndGet() % 128 == 0) {
                failuresByAddress.entrySet().removeIf(entry -> now - entry.getValue().startedAtMillis() >= windowMillis);
            }
        } else if (response.getStatus() >= 200 && response.getStatus() < 300) {
            failuresByAddress.remove(address);
        }
    }

    private record FailureWindow(long startedAtMillis, int failures) {}
}
