package chronos.tech.ServiceTest;

import chronos.tech.application.dto.pessoa.PessoaBiometriaRequestDTO;
import chronos.tech.application.dto.pessoa.PessoaRegistroRequestDTO;
import chronos.tech.application.mapper.EnderecoPessoaMapper;
import chronos.tech.application.mapper.PessoaMapper;
import chronos.tech.application.port.out.CryptoPort;
import chronos.tech.application.port.out.FileStoragePort;
import chronos.tech.application.service.PessoaService;
import chronos.tech.domain.model.classes.Pessoa;
import chronos.tech.domain.model.classes.TipoVinculo;
import chronos.tech.domain.model.classes.Usuario;
import chronos.tech.domain.model.classes.MatriculaTurma;
import chronos.tech.domain.model.classes.Turma;
import chronos.tech.domain.model.classes.ChamadaAula;
import chronos.tech.domain.model.classes.EnderecoPessoa;
import chronos.tech.domain.model.classes.HistoricoAcademico;
import chronos.tech.domain.model.classes.Materia;
import chronos.tech.domain.model.classes.NivelFormacao;
import chronos.tech.domain.model.enums.StatusMateria;
import chronos.tech.domain.model.enums.StatusTurma;
import chronos.tech.domain.port.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PessoaServiceCoverageTest {
    @Mock private PessoaRepository pessoas;
    @Mock private MatriculaTurmaRepository matriculas;
    @Mock private TipoVinculoRepository tipos;
    @Mock private UsuarioRepository usuarios;
    @Mock private EnderecoPessoaRepository enderecos;
    @Mock private HistoricoAcademicoRepository historicos;
    @Mock private ChamadaAulaRepository chamadas;
    @Mock private PessoaMapper mapper;
    @Mock private EnderecoPessoaMapper enderecoMapper;
    @Mock private CryptoPort crypto;
    @Mock private FileStoragePort storage;
    @InjectMocks private PessoaService service;

    @Test
    void listaPublicoExternoComCpfMascaradoETrataCpfCurto() {
        Pessoa comCpf = pessoa(1, "Ana"); comCpf.setCpf("123.456.789-01");
        Pessoa cpfCurto = pessoa(2, "Bia"); cpfCurto.setCpf("12");
        when(pessoas.findByTipoVinculoId(eq(1), any())).thenReturn(new PageImpl<>(List.of(comCpf, cpfCurto)));

        var page = service.getAllPersons(PageRequest.of(0, 10));

        assertEquals("***.***.***-901", page.getContent().get(0).cpf());
        assertNull(page.getContent().get(1).cpf());
    }

    @Test
    void cadastraBiometriaComFotoEInativaUsuarioAssociado() {
        when(tipos.findById(2)).thenReturn(Optional.of(new TipoVinculo()));
        when(mapper.toModel(any(PessoaRegistroRequestDTO.class))).thenReturn(pessoa(7, "Ana"));
        when(storage.validateFile(any())).thenReturn(true);
        when(storage.uploadFile(any(), eq("perfil-imagens"))).thenReturn("https://img/foto.png");
        when(crypto.encrypt(anyString())).thenReturn("ciphertext");
        when(pessoas.save(any(Pessoa.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(mapper.toResponse(any())).thenReturn(null);
        var registro = new PessoaRegistroRequestDTO("Ana", "ana@example.com", "11999999999", null,
                null, false, 2, null, null, null, null, "data:image/png;base64,aGVsbG8=", null, List.of(0.1, 0.2));
        service.createPessoaComBiometria(registro);
        verify(pessoas).save(argThat(p -> "ciphertext".equals(p.getBiometriaFacial())
                && "https://img/foto.png".equals(p.getUrlFotoPerfil())));

        Pessoa pessoa = pessoa(7, "Ana");
        Usuario user = new Usuario(); user.setStatusAtivo(true);
        when(pessoas.findById(7L)).thenReturn(Optional.of(pessoa));
        when(usuarios.findByPessoaIdPessoa(7)).thenReturn(Optional.of(user));
        service.inativarPessoa(7L);
        assertNotNull(pessoa.getDataSaida());
        assertFalse(user.getStatusAtivo());
        verify(usuarios).save(user);
        service.reativarPessoa(7L);
        assertNull(pessoa.getDataSaida());
    }

    @Test
    void atualizaOuRemoveBiometriaEReativaPessoaAtivaSemSalvarDuasVezes() {
        Pessoa pessoa = pessoa(8, "Caio"); pessoa.setDataSaida(null); pessoa.setBiometriaFacial("old");
        when(pessoas.findById(8L)).thenReturn(Optional.of(pessoa));
        when(crypto.encrypt(anyString())).thenReturn("new");
        when(pessoas.save(any(Pessoa.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(mapper.toResponse(any())).thenReturn(null);
        service.atualizarBiometria(8L, new PessoaBiometriaRequestDTO(List.of(1.0), null));
        assertEquals("new", pessoa.getBiometriaFacial());
        service.removerBiometria(8L);
        assertNull(pessoa.getBiometriaFacial());
        service.reativarPessoa(8L);
        verify(pessoas, times(2)).save(pessoa);
    }

    @Test
    void listaAlunosComTurmasAtivasECalculaPercentualApenasDasChamadasAtuais() {
        Pessoa aluna = pessoa(20, "Lia");
        aluna.setBolsista(true);
        Turma atual = new Turma(); atual.setIdTurma(3); atual.setNomeTurma("Turma atual");
        atual.setStatusTurma(StatusTurma.EM_ANDAMENTO);
        Turma concluida = new Turma(); concluida.setIdTurma(4); concluida.setNomeTurma("Turma antiga");
        concluida.setStatusTurma(StatusTurma.CONCLUIDA);
        MatriculaTurma matriculaAtual = new MatriculaTurma(); matriculaAtual.setTurma(atual);
        MatriculaTurma matriculaAntiga = new MatriculaTurma(); matriculaAntiga.setTurma(concluida);
        MatriculaTurma semTurma = new MatriculaTurma();
        var pageable = PageRequest.of(0, 10);
        when(matriculas.findAlunos(eq("Lia"), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(aluna), pageable, 1));
        when(matriculas.findByPessoaIdPessoa(20)).thenReturn(List.of(matriculaAtual, matriculaAntiga, semTurma));
        ChamadaAula presente = new ChamadaAula(); presente.setCompareceu(true);
        ChamadaAula falta = new ChamadaAula(); falta.setCompareceu(false);
        when(chamadas.findByPessoaIdPessoaAndAulaTurmaIdTurma(20, 3)).thenReturn(List.of(presente, falta, presente));

        var result = service.getAllAlunos(" Lia ", pageable).getContent().getFirst();

        assertEquals("Lia", result.nome());
        assertEquals(1, result.turmas_atuais().size());
        assertEquals("Turma atual", result.turmas_atuais().getFirst().nome_turma());
        assertEquals(200.0 / 3.0, result.percentual_presenca(), 0.001);
        assertTrue(result.bolsista());
        verify(chamadas).findByPessoaIdPessoaAndAulaTurmaIdTurma(20, 3);
        verify(chamadas, never()).findByPessoaIdPessoaAndAulaTurmaIdTurma(20, 4);
    }

    @Test
    void alunoSemTurmasAtivasRetornaPercentualZeroEBuscaVazia() {
        Pessoa aluna = pessoa(21, "Bia");
        when(matriculas.findAlunos(eq(""), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(aluna)));
        when(matriculas.findByPessoaIdPessoa(21)).thenReturn(List.of());

        var result = service.getAllAlunos(null, PageRequest.of(0, 10)).getContent().getFirst();

        assertEquals(0.0, result.percentual_presenca());
        assertTrue(result.turmas_atuais().isEmpty());
        verifyNoInteractions(chamadas);
    }

    @Test
    void fichaDetalhadaCalculaPresencasEMapeiaHistoricoEEndereco() {
        Pessoa pessoa = pessoa(30, "Rui");
        var addressDto = new chronos.tech.application.dto.pessoa.EnderecoPessoaResponseDTO(
                4, "01000-000", "Rua A", "10", null, "Centro", "São Paulo", "SP", 30);
        EnderecoPessoa address = new EnderecoPessoa(); address.setIdEndereco(4);
        var matricula = new MatriculaTurma(); matricula.setPessoa(pessoa); matricula.setDataMatricula(LocalDate.of(2025, 1, 2));
        Turma turma = new Turma(); turma.setIdTurma(5); turma.setNomeTurma("Estudos");
        turma.setStatusTurma(StatusTurma.EM_ANDAMENTO); matricula.setTurma(turma);
        var matriculaSemChamada = new MatriculaTurma(); matriculaSemChamada.setPessoa(pessoa);
        Turma outraTurma = new Turma(); outraTurma.setIdTurma(6); outraTurma.setNomeTurma("Nova");
        outraTurma.setStatusTurma(StatusTurma.NAO_INICIADA); matriculaSemChamada.setTurma(outraTurma);
        var history = new HistoricoAcademico(); history.setIdHistorico(8); history.setStatusMateria(StatusMateria.APROVADO);
        history.setDataStatus(LocalDate.of(2025, 2, 3));
        var level = new NivelFormacao(); level.setIdNivel(2); level.setNomeNivel("Básico"); level.setOrdemHierarquia(1);
        var subject = new Materia(); subject.setIdMateria(9); subject.setNome("Leitura"); subject.setIdNivel(level);
        history.setIdMateria(subject);
        var historySemNivel = new HistoricoAcademico(); historySemNivel.setIdHistorico(10);
        Materia subjectSemNivel = new Materia(); subjectSemNivel.setIdMateria(11); subjectSemNivel.setNome("Livre");
        historySemNivel.setIdMateria(subjectSemNivel);
        when(pessoas.findById(30L)).thenReturn(Optional.of(pessoa));
        when(enderecos.findByPessoaIdPessoa(30)).thenReturn(Optional.of(address));
        when(enderecoMapper.toResponse(address)).thenReturn(addressDto);
        when(matriculas.findByPessoaIdPessoa(30)).thenReturn(List.of(matricula, matriculaSemChamada));
        ChamadaAula yes = new ChamadaAula(); yes.setCompareceu(true);
        ChamadaAula no = new ChamadaAula(); no.setCompareceu(false);
        when(chamadas.findByPessoaIdPessoaAndAulaTurmaIdTurma(30, 5)).thenReturn(List.of(yes, no));
        when(chamadas.findByPessoaIdPessoaAndAulaTurmaIdTurma(30, 6)).thenReturn(List.of());
        when(historicos.findByPessoaId(30)).thenReturn(List.of(history, historySemNivel,
                new HistoricoAcademico()));
        when(mapper.toFichaResponse(eq(pessoa), eq(addressDto), anyList(), anyList())).thenReturn(null);

        service.getPersonsDetailsId(30L);

        var turmasCapture = org.mockito.ArgumentCaptor.forClass(List.class);
        var historicoCapture = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(mapper).toFichaResponse(eq(pessoa), eq(addressDto), turmasCapture.capture(), historicoCapture.capture());
        var turmas = (List<chronos.tech.application.dto.pessoa.TurmaPessoaDetalheResponseDTO>) turmasCapture.getValue();
        assertEquals(50.0, turmas.getFirst().percentual_presenca());
        assertEquals(0.0, turmas.get(1).percentual_presenca());
        var historicos = (List<chronos.tech.application.dto.pessoa.HistoricoAcademicoDetalheResponseDTO>) historicoCapture.getValue();
        assertEquals("Leitura", historicos.getFirst().materia());
        assertEquals("Básico", historicos.getFirst().nivel());
        assertNull(historicos.get(1).nivel());
        assertNull(historicos.get(2).materia());
    }

    @Test
    void rejeitaImagemPerfilInvalidaETrataDataUrlSemMimeExplicito() {
        when(tipos.findById(1)).thenReturn(Optional.of(new TipoVinculo()));
        when(mapper.toModel(any(PessoaRegistroRequestDTO.class))).thenReturn(pessoa(40, "Eva"));
        when(storage.validateFile(any())).thenReturn(false);
        var invalid = new PessoaRegistroRequestDTO("Eva", "eva@example.com", null, null, null,
                false, 1, null, null, null, null, "data:image/png;base64,aGVsbG8=", null, null);
        var exception = assertThrows(chronos.tech.application.exception.DadosPessoaInvalidosException.class,
                () -> service.createPessoaComBiometria(invalid));
        assertTrue(exception.getMessage().contains("Imagem de perfil inválida"));

        when(pessoas.findById(41L)).thenReturn(Optional.of(pessoa(41, "Lia")));
        var badDataUrl = new PessoaBiometriaRequestDTO(List.of(0.4), "data:image/png");
        assertThrows(chronos.tech.application.exception.DadosPessoaInvalidosException.class,
                () -> service.atualizarBiometria(41L, badDataUrl));
        var unsupportedMime = new PessoaBiometriaRequestDTO(List.of(0.4), "data:image/gif;base64,aGVsbG8=");
        assertThrows(chronos.tech.application.exception.DadosPessoaInvalidosException.class,
                () -> service.atualizarBiometria(41L, unsupportedMime));
        var invalidBase64 = new PessoaBiometriaRequestDTO(List.of(0.4), "%%%not-base64%%%");
        assertThrows(chronos.tech.application.exception.DadosPessoaInvalidosException.class,
                () -> service.atualizarBiometria(41L, invalidBase64));
        verify(storage, never()).uploadFile(any(), anyString());
    }

    @Test
    void criaEnderecoQuandoAusenteEAtualizaEnderecoJaCadastrado() {
        var addressRequest = new chronos.tech.application.dto.pessoa.EnderecoPessoaCadastroRequestDTO(
                "01000-000", "Rua Nova", "25", "Ap 2", "Centro", "São Paulo", "SP");
        var dto = new chronos.tech.application.dto.pessoa.PessoaRequestDTO("Nina", "nina@example.com", "11999999999",
                null, null, false, null, 1, null, null, null, null, addressRequest);
        Pessoa person = pessoa(50, "Nina");
        EnderecoPessoa newAddress = new EnderecoPessoa();
        when(tipos.findById(1)).thenReturn(Optional.of(new TipoVinculo()));
        when(mapper.toModel(dto)).thenReturn(person);
        when(pessoas.save(person)).thenReturn(person);
        when(enderecos.findByPessoaIdPessoa(50)).thenReturn(Optional.empty());
        when(enderecoMapper.toModel(addressRequest)).thenReturn(newAddress);
        when(mapper.toResponse(person)).thenReturn(null);
        service.createPessoa(dto);
        assertSame(person, newAddress.getPessoa());
        verify(enderecos).save(newAddress);

        EnderecoPessoa existing = new EnderecoPessoa();
        when(pessoas.findById(50L)).thenReturn(Optional.of(person));
        when(enderecos.findByPessoaIdPessoa(50)).thenReturn(Optional.of(existing));
        service.updatePessoa(50L, dto);
        verify(enderecoMapper).updateFromCadastroDto(addressRequest, existing);
        assertSame(person, existing.getPessoa());
        verify(enderecos).save(existing);
    }

    @Test
    void retornaInstrutoresConvertidosEListaVaziaSemInstrutores() {
        Pessoa instructor = pessoa(60, "Ivo");
        var response = new chronos.tech.application.dto.pessoa.PessoaResumidoResponseDTO(60, "Ivo", null);
        when(pessoas.findInstrutoresAtivos()).thenReturn(List.of(instructor));
        when(mapper.toResumidoResponse(instructor)).thenReturn(response);
        assertEquals(List.of(response), service.getInstrutores());

        when(pessoas.findInstrutoresAtivos()).thenReturn(List.of());
        assertTrue(service.getInstrutores().isEmpty());
    }

    private Pessoa pessoa(Integer id, String nome) {
        Pessoa p = new Pessoa(); p.setIdPessoa(id); p.setNome(nome); p.setDataNascimento(LocalDate.of(2000, 1, 1));
        TipoVinculo tipo = new TipoVinculo(); tipo.setIdTipoVinculo(1); tipo.setNome_vinculo("Público Externo");
        p.setTipoVinculo(tipo); return p;
    }
}
