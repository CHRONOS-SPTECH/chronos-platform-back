package chronos.tech.ControllerTest;

import chronos.tech.infrastructure.web.ApiExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ApiExceptionHandlerTest {
    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void conflitoMantem409EMensagemLegivel() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/turmas");
        var response = handler.status(new ResponseStatusException(HttpStatus.CONFLICT, "Já existe uma turma com esse nome"), request);
        assertEquals(409, response.getStatusCode().value());
        assertEquals("Já existe uma turma com esse nome", response.getBody().message());
    }

    @Test
    void autenticacaoNaoExpoeQualCredencialFalhou() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/auth/login");
        var response = handler.authentication(new org.springframework.security.authentication.BadCredentialsException("bad"), request);
        assertEquals(401, response.getStatusCode().value());
        assertEquals("E-mail ou senha incorretos.", response.getBody().message());
    }
}
