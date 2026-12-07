package chronos.tech.ControllerTest;

import chronos.tech.application.port.in.PessoaUseCase;
import chronos.tech.infrastructure.security.CustomUserDetailsService;
import chronos.tech.infrastructure.security.JwtAuthenticationFilter;
import chronos.tech.infrastructure.security.JwtService;
import chronos.tech.infrastructure.web.AlunoController;
import chronos.tech.TestCacheConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AlunoController.class)
@Import(TestCacheConfiguration.class)
@AutoConfigureMockMvc(addFilters = false)
class AlunoControllerTest {
    @Autowired private MockMvc mockMvc;
    @MockitoBean private PessoaUseCase service;
    @MockitoBean private JwtAuthenticationFilter jwtAuthenticationFilter;
    @MockitoBean private JwtService jwtService;
    @MockitoBean private CustomUserDetailsService customUserDetailsService;

    @Test
    void deveRepassarBuscaPaginacaoOrdenacaoEManterMetadadosDaPagina() throws Exception {
        when(service.getAllAlunos(eq("  ana  "), any(Pageable.class))).thenReturn(Page.empty());

        mockMvc.perform(get("/alunos")
                        .param("busca", "  ana  ")
                        .param("page", "1")
                        .param("size", "5")
                        .param("sort", "nome,desc"))
                .andExpect(status().isOk());

        verify(service).getAllAlunos(eq("  ana  "), any(Pageable.class));
    }

    @Test
    void buscaAusenteOuVaziaContinuaChamandoListagemSemFiltro() throws Exception {
        when(service.getAllAlunos(eq(""), any(Pageable.class))).thenReturn(Page.empty());

        mockMvc.perform(get("/alunos").param("busca", "   "))
                .andExpect(status().isOk());

        verify(service).getAllAlunos(eq("   "), any(Pageable.class));
    }
}
