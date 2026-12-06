package chronos.tech.ControllerTest;

import chronos.tech.application.dto.pessoa.PessoaFichaResponseDTO;
import chronos.tech.application.dto.pessoa.PessoaRequestDTO;
import chronos.tech.application.dto.pessoa.PessoaDetalhadaResponseDTO;
import chronos.tech.application.dto.pessoa.PessoaResponseDTO;
import chronos.tech.application.port.in.PessoaUseCase;
import chronos.tech.infrastructure.security.CustomUserDetailsService;
import chronos.tech.infrastructure.security.JwtAuthenticationFilter;
import chronos.tech.infrastructure.security.JwtService;
import chronos.tech.infrastructure.web.PessoaController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.context.annotation.Import;
import chronos.tech.TestCacheConfiguration;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PessoaController.class)
@Import(TestCacheConfiguration.class)
@AutoConfigureMockMvc(addFilters = false)
class PessoaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PessoaUseCase service;

    // Beans da segurança
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void deveRetornarListaDePessoas() throws Exception {

        when(service.getAllPersons(any(Pageable.class)))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/pessoas"))
                .andExpect(status().isOk());

        verify(service).getAllPersons(any(Pageable.class));
    }

    @Test
    void deveRetornarPessoaPorId() throws Exception {

        Long id = 1L;

        PessoaResponseDTO pessoa = mock(PessoaResponseDTO.class);

        when(service.pegarPorId(id))
                .thenReturn(pessoa);

        mockMvc.perform(get("/pessoas/{id}", id))
                .andExpect(status().isOk());

        verify(service).pegarPorId(id);
    }

    @Test
    void deveRetornarListaDePessoasDetalhadas() throws Exception {

        PessoaDetalhadaResponseDTO pessoa =
                mock(PessoaDetalhadaResponseDTO.class);

        when(service.getAllPersonsDetails(any(Pageable.class)))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/pessoas/details"))
                .andExpect(status().isOk());

        verify(service).getAllPersonsDetails(any(Pageable.class));
    }

    @Test
    void deveRetornarPessoaDetalhadaPorId() throws Exception {

        Long id = 1L;

        PessoaFichaResponseDTO pessoa =
                mock(PessoaFichaResponseDTO.class);

        when(service.getPersonsDetailsId(id))
                .thenReturn(pessoa);

        mockMvc.perform(get("/pessoas/details/{id}", id))
                .andExpect(status().isOk());

        verify(service).getPersonsDetailsId(id);
    }

    @Test
    void deveCriarPessoa() throws Exception {

        PessoaResponseDTO response =
                mock(PessoaResponseDTO.class);

        when(service.createPessoa(any(PessoaRequestDTO.class)))
                .thenReturn(response);

        String json = """
        {
            "nome":"João Silva",
            "email":"joao@email.com",
            "telefone":"11999999999",
            "tipo_vinculo_id":1
        }
        """;

        mockMvc.perform(post("/pessoas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated());

        verify(service).createPessoa(any(PessoaRequestDTO.class));
    }

    @Test
    void deveAtualizarPessoa() throws Exception {

        Long id = 1L;

        PessoaResponseDTO response = mock(PessoaResponseDTO.class);

        when(service.updatePessoa(eq(id), any(PessoaRequestDTO.class)))
                .thenReturn(response);

        String json = """
        {
            "nome":"João Silva",
            "email":"joao@email.com",
            "telefone":"11999999999",
            "tipo_vinculo_id":1
        }
        """;

        mockMvc.perform(put("/pessoas/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());

        verify(service).updatePessoa(eq(id), any(PessoaRequestDTO.class));
    }

    @Test
    void deveDeletarPessoa() throws Exception {

        Long id = 1L;

        doNothing().when(service).deletePessoa(id);

        mockMvc.perform(delete("/pessoas/{id}", id))
                .andExpect(status().isNoContent());

        verify(service).deletePessoa(id);
    }
}
