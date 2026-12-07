package chronos.tech.ServiceTest;

import chronos.tech.application.dto.auth.*;
import chronos.tech.application.dto.cadastro.PerfilAcessoResponseDTO;
import chronos.tech.application.mapper.*;
import chronos.tech.application.service.AuthService;
import chronos.tech.domain.model.classes.*;
import chronos.tech.domain.port.*;
import chronos.tech.infrastructure.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock private UsuarioRepository usuarios;
    @Mock private PerfilAcessoRepository perfis;
    @Mock private PessoaMapper pessoaMapper;
    @Mock private UsuarioMapper usuarioMapper;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwt;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private UsuarioPerfilRepository vinculos;
    @Mock private PerfilAcessoMapper perfilMapper;
    @InjectMocks private AuthService service;

    @Test
    void registraUsuarioEAssociaPerfilPadrao() {
        PerfilAcesso perfil = new PerfilAcesso(); perfil.setIdPerfil(1);
        Usuario saved = new Usuario(); saved.setIdUsuario(8); saved.setEmailLogin("ana@teste.com");
        when(usuarios.findByEmailLogin("ana@teste.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("senha123")).thenReturn("hash");
        when(usuarios.save(any(Usuario.class))).thenReturn(saved);
        when(perfis.findById(1L)).thenReturn(Optional.of(perfil));
        when(jwt.generateToken("ana@teste.com")).thenReturn("access");
        when(jwt.generateRefreshToken("ana@teste.com")).thenReturn("refresh");

        var result = service.register(new AuthRegisterRequestDTO(null, "ana@teste.com", "senha123"));

        assertEquals("access", result.token());
        assertEquals("refresh", result.refreshToken());
        verify(vinculos).save(any(UsuarioPerfil.class));
    }

    @Test
    void loginAutenticaECarregaPerfis() {
        Usuario user = usuario();
        PerfilAcesso perfil = new PerfilAcesso();
        UsuarioPerfil relation = new UsuarioPerfil(); relation.setPerfil(perfil);
        when(usuarios.findByEmailLogin("ana@teste.com")).thenReturn(Optional.of(user));
        when(vinculos.findByUsuarioId(8L)).thenReturn(List.of(relation));
        when(jwt.generateToken(any())).thenReturn("access");
        when(jwt.generateRefreshToken(any())).thenReturn("refresh");

        assertEquals("access", service.login(new AuthLoginRequestDTO("ana@teste.com", "senha123")).token());
        verify(authenticationManager).authenticate(any());
        verify(perfilMapper).toResponse(perfil);
    }

    @Test
    void refreshExigeTokenRefreshEUsuarioAtivo() {
        Usuario user = usuario();
        when(jwt.extractUsername("refresh")).thenReturn("ana@teste.com");
        when(jwt.isRefreshToken("refresh")).thenReturn(true);
        when(usuarios.findByEmailLogin("ana@teste.com")).thenReturn(Optional.of(user));
        when(jwt.generateToken(any())).thenReturn("access");
        when(jwt.generateRefreshToken(any())).thenReturn("refresh-2");

        var response = service.refresh(new AuthRefreshRequestDTO("refresh"));
        assertEquals("access", response.token());
        assertNull(response.usuario());

        when(jwt.isRefreshToken("refresh")).thenReturn(false);
        assertThrows(RuntimeException.class, () -> service.refresh(new AuthRefreshRequestDTO("refresh")));
        user.setStatusAtivo(false);
        assertThrows(RuntimeException.class, () -> service.refresh(new AuthRefreshRequestDTO("refresh")));
    }

    @Test
    void meFiltraPerfisETelasInativasEDeduplicaCodigos() {
        Usuario user = usuario();
        PerfilAcesso active = new PerfilAcesso(); active.setStatusAtivo(true);
        Tela first = tela(1, "home", "Início", 2, true);
        Tela duplicate = tela(2, "home", "Outro nome", 1, true);
        Tela inactive = tela(3, "hidden", "Oculta", 0, false);
        active.setTelas(List.of(first, duplicate, inactive));
        PerfilAcesso disabled = new PerfilAcesso(); disabled.setStatusAtivo(false); disabled.setTelas(List.of(tela(4, "disabled", "Disabled", 0, true)));
        UsuarioPerfil a = new UsuarioPerfil(); a.setPerfil(active);
        UsuarioPerfil b = new UsuarioPerfil(); b.setPerfil(disabled);
        when(usuarios.findByEmailLogin("ana@teste.com")).thenReturn(Optional.of(user));
        when(vinculos.findByUsuarioId(8L)).thenReturn(List.of(a, b));

        AuthMeResponseDTO response = service.me("ana@teste.com");

        assertEquals(1, response.perfis().size());
        assertEquals(1, response.telasPermitidas().size());
        assertEquals("home", response.telasPermitidas().get(0).codigo_tela());
    }

    @Test
    void rejeitaCadastroDuplicadoEPerfilPadraoAusente() {
        when(usuarios.findByEmailLogin("ana@teste.com")).thenReturn(Optional.of(usuario()));
        assertThrows(RuntimeException.class, () -> service.register(
                new AuthRegisterRequestDTO(null, "ana@teste.com", "senha123")));
        when(usuarios.findByEmailLogin("novo@teste.com")).thenReturn(Optional.empty());
        when(usuarios.save(any())).thenReturn(usuario());
        when(perfis.findById(1L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> service.register(
                new AuthRegisterRequestDTO(null, "novo@teste.com", "senha123")));
    }

    private Usuario usuario() {
        Usuario user = new Usuario(); user.setIdUsuario(8); user.setEmailLogin("ana@teste.com"); user.setStatusAtivo(true); return user;
    }

    private Tela tela(Integer id, String code, String name, Integer order, boolean active) {
        Tela tela = new Tela(); tela.setIdTela(id); tela.setCodigoTela(code); tela.setNomeTela(name);
        tela.setOrdem(order); tela.setStatusAtivo(active); return tela;
    }
}
