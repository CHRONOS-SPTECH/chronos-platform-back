package chronos.tech.ServiceTest;

import chronos.tech.application.dto.cadastro.*;
import chronos.tech.application.mapper.PerfilAcessoMapper;
import chronos.tech.application.mapper.TemaAulaMapper;
import chronos.tech.application.service.PerfilAcessoService;
import chronos.tech.application.service.TemaAulaService;
import chronos.tech.domain.model.classes.*;
import chronos.tech.domain.port.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CadastroApoioServiceTest {
    @Mock private PerfilAcessoRepository perfis;
    @Mock private PerfilAcessoMapper perfilMapper;
    @Mock private TelaRepository telas;
    @Mock private TemaAulaRepository temas;
    @Mock private TemaAulaMapper temaMapper;
    @Mock private MateriaRepository materias;

    @Test
    void perfilPadraoFicaAtivoResolveTelasEDeletarInativa() {
        PerfilAcesso model = new PerfilAcesso(); model.setIdPerfil(2);
        Tela tela = new Tela(); tela.setIdTela(3);
        PerfilAcessoService service = new PerfilAcessoService(perfis, perfilMapper, telas);
        PerfilAcessoRequestDTO request = new PerfilAcessoRequestDTO("Professor", null, null, null, List.of(3));
        when(perfilMapper.toModel(request)).thenReturn(model);
        when(telas.findById(3)).thenReturn(Optional.of(tela));
        when(perfis.save(model)).thenReturn(model);
        when(perfilMapper.withTelas(model)).thenReturn(null);

        service.savePerfilAcesso(request);

        assertTrue(model.getStatusAtivo());
        assertEquals(List.of(tela), model.getTelas());
        when(perfis.findById(2L)).thenReturn(Optional.of(model));
        service.deletPerfilAcesso(2L);
        assertFalse(model.getStatusAtivo());
        verify(perfis, times(2)).save(model);
    }

    @Test
    void perfilAtualizaStatusTelasEReportaTelaAusente() {
        PerfilAcesso model = new PerfilAcesso(); model.setIdPerfil(2);
        Tela tela = new Tela(); tela.setIdTela(4);
        PerfilAcessoRequestDTO request = new PerfilAcessoRequestDTO("Diretor", null, false, null, List.of(4));
        when(perfis.findById(2L)).thenReturn(Optional.of(model));
        when(telas.findById(4)).thenReturn(Optional.of(tela));
        when(perfis.save(model)).thenReturn(model);
        when(perfilMapper.withTelas(model)).thenReturn(null);
        new PerfilAcessoService(perfis, perfilMapper, telas).updatePerfilAcesso(2L, request);
        assertFalse(model.getStatusAtivo());
        assertEquals(List.of(tela), model.getTelas());

        when(perfis.findById(3L)).thenReturn(Optional.of(new PerfilAcesso()));
        when(telas.findById(99)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> new PerfilAcessoService(perfis, perfilMapper, telas)
                .updatePerfilAcesso(3L, new PerfilAcessoRequestDTO("X", null, null, null, List.of(99))));
    }

    @Test
    void criaTemaComProximaOrdemEImpedeDuplicidades() {
        TemaAulaService service = new TemaAulaService(temas, temaMapper, materias);
        TemaAulaRequestDTO request = new TemaAulaRequestDTO("  Frações  ", null, 5L);
        Materia materia = new Materia(); materia.setIdMateria(5);
        TemaAula model = new TemaAula();
        when(temas.findByTituloTema("Frações")).thenReturn(Optional.empty());
        when(materias.findAll()).thenReturn(List.of(materia));
        when(materias.findById(5L)).thenReturn(Optional.of(materia));
        when(temas.findAll()).thenReturn(List.of());
        when(temaMapper.toModel(any(TemaAulaRequestDTO.class))).thenAnswer(invocation -> {
            model.setOrdemPrevista(invocation.<TemaAulaRequestDTO>getArgument(0).ordem_prevista());
            return model;
        });
        when(temas.save(model)).thenReturn(model);

        service.saveTema(request);

        assertEquals(1, model.getOrdemPrevista());
        assertSame(materia, model.getIdMateria());
        when(temas.findByTituloTema("Frações")).thenReturn(Optional.of(new TemaAula()));
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.saveTema(request));
    }

    @Test
    void temaExigeMateriaEDeleteDelegado() {
        TemaAulaService service = new TemaAulaService(temas, temaMapper, materias);
        when(temas.findByTituloTema("Tema")).thenReturn(Optional.empty());
        when(materias.findAll()).thenReturn(List.of());
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.saveTema(new TemaAulaRequestDTO("Tema", null, null)));
        service.deleteTema(9L);
        verify(temas).deleteById(9L);
    }
}
