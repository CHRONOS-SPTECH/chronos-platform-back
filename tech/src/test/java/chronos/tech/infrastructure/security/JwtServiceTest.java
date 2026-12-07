package chronos.tech.infrastructure.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {
    private final JwtService jwtService = new JwtService("01234567890123456789012345678901", 60_000);

    @Test
    void accessTokenNaoERefreshToken() {
        String token = jwtService.generateToken("usuario@chronos.org");

        assertTrue(jwtService.isAccessToken(token));
        assertFalse(jwtService.isRefreshToken(token));
        assertTrue(jwtService.isTokenValid(token, "usuario@chronos.org"));
    }

    @Test
    void refreshTokenNaoEAccessToken() {
        String token = jwtService.generateRefreshToken("usuario@chronos.org");

        assertTrue(jwtService.isRefreshToken(token));
        assertFalse(jwtService.isAccessToken(token));
    }
}
