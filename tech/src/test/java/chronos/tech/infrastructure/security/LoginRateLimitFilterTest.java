package chronos.tech.infrastructure.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LoginRateLimitFilterTest {
    @Test
    void limitaTentativasFalhasPorEnderecoEInformaRetryAfter() throws Exception {
        LoginRateLimitFilter filter = new LoginRateLimitFilter(2, 60);
        AtomicInteger chainCalls = new AtomicInteger();

        for (int i = 0; i < 2; i++) {
            MockHttpServletResponse response = perform(filter, chainCalls, 401);
            assertEquals(401, response.getStatus());
        }

        MockHttpServletResponse limitedResponse = perform(filter, chainCalls, 401);

        assertEquals(429, limitedResponse.getStatus());
        assertEquals("60", limitedResponse.getHeader("Retry-After"));
        assertEquals(2, chainCalls.get());
    }

    private MockHttpServletResponse perform(LoginRateLimitFilter filter, AtomicInteger chainCalls, int status)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/auth/login");
        request.setServletPath("/auth/login");
        request.setRemoteAddr("192.0.2.15");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (servletRequest, servletResponse) -> {
            chainCalls.incrementAndGet();
            ((jakarta.servlet.http.HttpServletResponse) servletResponse).setStatus(status);
        };

        filter.doFilter(request, response, chain);
        return response;
    }
}
