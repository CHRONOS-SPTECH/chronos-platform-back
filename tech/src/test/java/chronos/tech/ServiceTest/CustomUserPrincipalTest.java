package chronos.tech.ServiceTest;

import chronos.tech.domain.model.classes.PerfilAcesso;
import chronos.tech.domain.model.classes.Usuario;
import chronos.tech.domain.model.classes.UsuarioPerfil;
import chronos.tech.infrastructure.security.CustomUserPrincipal;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CustomUserPrincipalTest {
    @Test
    void convertePerfisEmAutoridadesERefleteStatusDaConta() {
        Usuario usuario = new Usuario(); usuario.setEmailLogin("user@example.com"); usuario.setSenhaHash("hash"); usuario.setStatusAtivo(true);
        PerfilAcesso admin = new PerfilAcesso(); admin.setNomePerfil("Administrador");
        PerfilAcesso vazio = new PerfilAcesso(); vazio.setNomePerfil(" ");
        UsuarioPerfil first = new UsuarioPerfil(); first.setPerfil(admin);
        UsuarioPerfil second = new UsuarioPerfil(); second.setPerfil(vazio);
        CustomUserPrincipal principal = new CustomUserPrincipal(usuario, List.of(first, second));

        assertEquals("user@example.com", principal.getUsername());
        assertEquals("hash", principal.getPassword());
        assertEquals("ROLE_ADMINISTRADOR", principal.getAuthorities().iterator().next().getAuthority());
        assertTrue(principal.isEnabled());
        assertTrue(principal.isAccountNonExpired());
        assertTrue(principal.isAccountNonLocked());
        assertTrue(principal.isCredentialsNonExpired());
        usuario.setStatusAtivo(false);
        assertFalse(principal.isEnabled());
        assertEquals("ROLE_USER", new CustomUserPrincipal(usuario, List.of()).getAuthorities()
                .iterator().next().getAuthority());
        assertEquals("ROLE_USER", new CustomUserPrincipal(usuario, null).getAuthorities()
                .iterator().next().getAuthority());
    }
}
