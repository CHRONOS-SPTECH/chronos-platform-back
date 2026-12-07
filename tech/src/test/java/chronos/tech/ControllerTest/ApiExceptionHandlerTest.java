package chronos.tech.ControllerTest;

import chronos.tech.infrastructure.web.ApiExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.dao.DataIntegrityViolationException;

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

    @Test
    void traduzErrosComunsParaRespostasSeguras() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/recurso");
        assertEquals(400, handler.invalidRequest(new IllegalArgumentException("raw"), request).getStatusCode().value());
        assertEquals(400, handler.invalidArgument(new IllegalArgumentException(), request).getStatusCode().value());
        assertEquals(409, handler.conflict(new DataIntegrityViolationException("constraint"), request).getStatusCode().value());
        assertEquals(404, handler.status(new ResponseStatusException(HttpStatus.NOT_FOUND), request).getStatusCode().value());
        assertEquals(500, handler.unexpected(new Exception("sensitive"), request).getStatusCode().value());
    }

    @Test
    void classificaRuntimeConhecidoEOcultaDetalhesDeErroInterno() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/pessoas");
        assertEquals(409, handler.knownRuntime(new RuntimeException("Registro duplicado"), request).getStatusCode().value());
        assertEquals(404, handler.knownRuntime(new RuntimeException("Aluno não encontrado"), request).getStatusCode().value());
        assertEquals(500, handler.knownRuntime(new RuntimeException(), request).getStatusCode().value());
        assertEquals("Não foi possível concluir a solicitação.",
                handler.knownRuntime(new RuntimeException(), request).getBody().message());
    }
}
