package chronos.tech.infrastructure.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertNull;

class JwtAuthenticationFilterTest {
    private final JwtService jwtService = new JwtService("01234567890123456789012345678901", 60_000);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void tokenDeContaInativaNaoAutentica() throws Exception {
        UserDetails userDetails = User.withUsername("inativo@chronos.org").password("x")
                .authorities("ROLE_ADMINISTRADOR").disabled(true).build();
        assertRequestDoesNotAuthenticate(jwtService.generateToken("inativo@chronos.org"), userDetails);
    }

    @Test
    void refreshTokenNaoAutenticaRequisicaoDeApi() throws Exception {
        UserDetails userDetails = User.withUsername("usuario@chronos.org").password("x")
                .authorities("ROLE_ADMINISTRADOR").build();
        assertRequestDoesNotAuthenticate(jwtService.generateRefreshToken("usuario@chronos.org"), userDetails);
    }

    private void assertRequestDoesNotAuthenticate(String token, UserDetails userDetails) throws Exception {
        SecurityContextHolder.clearContext();
        CustomUserDetailsService userDetailsService = new CustomUserDetailsService(null, null) {
            @Override
            public UserDetails loadUserByUsername(String username) {
                return userDetails;
            }
        };
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, userDetailsService);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/pessoas");
        request.setServletPath("/pessoas");
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<Authentication> observedAuthentication = new AtomicReference<>();
        FilterChain chain = (servletRequest, servletResponse) ->
                observedAuthentication.set(SecurityContextHolder.getContext().getAuthentication());

        filter.doFilter(request, response, chain);

        assertNull(observedAuthentication.get());
    }
}
