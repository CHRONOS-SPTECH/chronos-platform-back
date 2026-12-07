package chronos.tech.application.service;

import chronos.tech.application.dto.auth.AuthLoginRequestDTO;
import chronos.tech.application.dto.auth.AuthRefreshRequestDTO;
import chronos.tech.application.dto.auth.AuthRegisterRequestDTO;
import chronos.tech.application.dto.auth.AuthResponseDTO;
import chronos.tech.application.dto.auth.AuthMeResponseDTO;
import chronos.tech.application.dto.cadastro.PerfilAcessoResponseDTO;
import chronos.tech.application.dto.cadastro.TelaResponseDTO;
import chronos.tech.application.mapper.PerfilAcessoMapper;
import chronos.tech.application.mapper.PessoaMapper;
import chronos.tech.application.mapper.UsuarioMapper;
import chronos.tech.application.port.in.AuthUseCase;
import chronos.tech.domain.model.classes.PerfilAcesso;
import chronos.tech.domain.model.classes.Pessoa;
import chronos.tech.domain.model.classes.Usuario;
import chronos.tech.domain.model.classes.UsuarioPerfil;
import chronos.tech.domain.model.classes.compostas.UsuarioPerfilId;
import chronos.tech.domain.model.classes.Tela;
import chronos.tech.domain.port.PerfilAcessoRepository;
import chronos.tech.domain.port.UsuarioRepository;
import chronos.tech.domain.port.UsuarioPerfilRepository;
import chronos.tech.infrastructure.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuthService implements AuthUseCase {
    private final UsuarioRepository usuarioRepository;
    private final PerfilAcessoRepository perfilAcessoRepository;
    private final PessoaMapper pessoaMapper;
    private final UsuarioMapper usuarioMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final UsuarioPerfilRepository usuarioPerfilRepository;
    private final PerfilAcessoMapper perfilAcessoMapper;

    @Override
    @Transactional
    public AuthResponseDTO register(AuthRegisterRequestDTO dto) {
        // 1. Verificação de existência
        usuarioRepository.findByEmailLogin(dto.email_login()).ifPresent(u -> {
            throw new RuntimeException("E-mail já cadastrado");
        });

        // 2. Mapeamento e persistência do Usuário
        Pessoa pessoa = pessoaMapper.toModel(dto.pessoa());
        Usuario usuario = new Usuario();
        usuario.setPessoa(pessoa);
        usuario.setEmailLogin(dto.email_login());
        usuario.setSenhaHash(passwordEncoder.encode(dto.senha()));
        usuario.setStatusAtivo(Boolean.TRUE);
        usuario.setDataCriacao(LocalDateTime.now());

        Usuario salvo = usuarioRepository.save(usuario);

        // Lista para armazenar as respostas dos perfis criados e retornar no DTO
        List<PerfilAcessoResponseDTO> perfisResponse = new ArrayList<>();

        // 3. Persistência da relação N:N (UsuarioPerfil)
        PerfilAcesso perfil = perfilAcessoRepository.findById(1L)
                .orElseThrow(() ->
                        new RuntimeException("Perfil padrão não encontrado"));

        UsuarioPerfilId idComposta = new UsuarioPerfilId();
        idComposta.setIdUsuario(salvo.getIdUsuario());
        idComposta.setIdPerfil(perfil.getIdPerfil().intValue());

        UsuarioPerfil vinculo = new UsuarioPerfil();
        vinculo.setId(idComposta);
        vinculo.setUsuario(salvo);
        vinculo.setPerfil(perfil);

        usuarioPerfilRepository.save(vinculo);
        perfisResponse.add(perfilAcessoMapper.toResponse(perfil));

        String token = jwtService.generateToken(salvo.getEmailLogin());
        String refreshToken = jwtService.generateRefreshToken(salvo.getEmailLogin());

        return new AuthResponseDTO(token, "Bearer", refreshToken, usuarioMapper.toResponse(salvo), perfisResponse);
    }

    @Override
    @Transactional(readOnly = true) // Boa prática para buscas
    public AuthResponseDTO login(AuthLoginRequestDTO dto) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(dto.email_login(), dto.senha())
        );

        Usuario usuario = usuarioRepository.findByEmailLogin(dto.email_login())
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));

        List<PerfilAcessoResponseDTO> perfis = usuarioPerfilRepository.findByUsuarioId(Long.valueOf(usuario.getIdUsuario()))
                .stream()
                .map(UsuarioPerfil::getPerfil)
                .map(perfilAcessoMapper::toResponse)
                .collect(Collectors.toList());

        String token = jwtService.generateToken(usuario.getEmailLogin());
        String refreshToken = jwtService.generateRefreshToken(usuario.getEmailLogin());

        return new AuthResponseDTO(token, "Bearer", refreshToken, usuarioMapper.toResponse(usuario), perfis);
    }

    @Override
    public AuthResponseDTO refresh(AuthRefreshRequestDTO dto) {
        String username = jwtService.extractUsername(dto.refreshToken());

        if (username == null || !jwtService.isRefreshToken(dto.refreshToken())) {
            throw new RuntimeException("Refresh token inválido ou expirado");
        }

        Usuario usuario = usuarioRepository.findByEmailLogin(username)
                .filter(candidato -> Boolean.TRUE.equals(candidato.getStatusAtivo()))
                .orElseThrow(() -> new RuntimeException("Usuário inativo ou não encontrado"));

        return new AuthResponseDTO(
                jwtService.generateToken(usuario.getEmailLogin()),
                "Bearer",
                jwtService.generateRefreshToken(usuario.getEmailLogin()),
                null,
                null // Adicionado nulo ou carregue os perfis se o DTO exigir
        );
    }

    @Override
    @Transactional(readOnly = true)
    public AuthMeResponseDTO me(String email) {
        Usuario usuario = usuarioRepository.findByEmailLogin(email)
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));

        List<UsuarioPerfil> vinculos = usuarioPerfilRepository.findByUsuarioId(Long.valueOf(usuario.getIdUsuario()));

        List<PerfilAcessoResponseDTO> perfis = vinculos.stream()
                .map(UsuarioPerfil::getPerfil)
                .filter(perfil -> Boolean.TRUE.equals(perfil.getStatusAtivo()))
                .map(perfilAcessoMapper::toResponse)
                .collect(Collectors.toList());

        Map<String, TelaResponseDTO> telasPorCodigo = new LinkedHashMap<>();
        for (UsuarioPerfil vinculo : vinculos) {
            PerfilAcesso perfil = vinculo.getPerfil();
            if (!Boolean.TRUE.equals(perfil.getStatusAtivo()) || perfil.getTelas() == null) {
                continue;
            }

            for (Tela tela : perfil.getTelas()) {
                if (!Boolean.TRUE.equals(tela.getStatusAtivo()) || tela.getCodigoTela() == null) {
                    continue;
                }
                telasPorCodigo.putIfAbsent(tela.getCodigoTela(), new TelaResponseDTO(
                        tela.getIdTela(), tela.getCodigoTela(), tela.getNomeTela(),
                        tela.getGrupo(), tela.getOrdem(), tela.getStatusAtivo()));
            }
        }

        List<TelaResponseDTO> telasPermitidas = telasPorCodigo.values().stream()
                .sorted(Comparator.comparing(TelaResponseDTO::ordem,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(TelaResponseDTO::nome_tela,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        return new AuthMeResponseDTO(usuarioMapper.toResponse(usuario), perfis, telasPermitidas);
    }

}
