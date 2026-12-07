package chronos.tech.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import chronos.tech.infrastructure.web.UsuarioController;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
class AuthorizationIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void administradorDoSeedPodeConsultarGestaoDeUsuarios() throws Exception {
        mockMvc.perform(get("/usuarios").with(user("admin").roles("ADMINISTRADOR")))
                .andExpect(status().isOk());
    }

    @Test
    void instrutorNaoPodeGerenciarUsuarios() throws Exception {
        mockMvc.perform(post("/usuarios")
                        .with(user("instrutor").roles("INSTRUTOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void instrutorNaoPodeConsultarChamadaDeAulaSemVinculo() throws Exception {
        mockMvc.perform(get("/chamadas-aula/aula/{id_aula}", 1)
                        .with(user("instrutor").roles("INSTRUTOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "INSTRUTOR")
    void instrutorNaoPodeModificarPessoa() throws Exception {
        mockMvc.perform(post("/pessoas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Teste","email":"teste@example.org","telefone":"11999999999","tipo_vinculo_id":1}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void administradorPodeConsultarMetricas() throws Exception {
        mockMvc.perform(get("/actuator/metrics")
                        .with(user("admin").roles("ADMINISTRADOR")))
                .andExpect(status().isOk());
    }

    @Test
    void instrutorNaoPodeConsultarMetricas() throws Exception {
        mockMvc.perform(get("/actuator/metrics")
                        .with(user("instrutor").roles("INSTRUTOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void operacoesDeUsuarioExigemPapelAdministradorCorreto() throws Exception {
        assertEquals("hasRole('ADMINISTRADOR')", UsuarioController.class
                .getMethod("cadastrar", chronos.tech.application.dto.usuario.UsuarioRequestDTO.class)
                .getAnnotation(PreAuthorize.class).value());
        assertEquals("hasRole('ADMINISTRADOR')", UsuarioController.class
                .getMethod("atualizar", Long.class, chronos.tech.application.dto.usuario.UsuarioRequestDTO.class)
                .getAnnotation(PreAuthorize.class).value());
        assertEquals("hasRole('ADMINISTRADOR')", UsuarioController.class
                .getMethod("deletar", Long.class)
                .getAnnotation(PreAuthorize.class).value());
    }
}
