package chronos.tech.ServiceTest;

import chronos.tech.application.dto.cadastro.*;
import chronos.tech.application.mapper.*;
import chronos.tech.application.service.*;
import chronos.tech.domain.model.classes.*;
import chronos.tech.domain.model.enums.TipoHoraGerada;
import chronos.tech.domain.port.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CadastroCrudServicesTest {
    @Test
    void materiaConsultaCriaAtualizaRemoveEImpedeNomeDuplicado() {
        var repository = mock(MateriaRepository.class);
        var mapper = org.mapstruct.factory.Mappers.getMapper(MateriaMapper.class);
        var service = new MateriaService(repository, mapper);
        var request = new MateriaRequestDTO("Álgebra", 2L);
        var saved = new Materia(); saved.setIdMateria(4); saved.setNome("Álgebra");
        var level = new NivelFormacao(); level.setIdNivel(2); saved.setIdNivel(level);
        when(repository.existsByNomeIgnoreCase("Álgebra")).thenReturn(false);
        when(repository.save(any(Materia.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repository.findAll()).thenReturn(List.of(saved));
        when(repository.findById(4L)).thenReturn(Optional.of(saved));
        when(repository.existsByNomeIgnoreCaseAndIdMateriaNot("Geometria", 4)).thenReturn(false);
        var created = service.saveMateria(request);
        assertEquals("Álgebra", created.nome());
        assertEquals(2L, created.id_nivel());
        assertEquals(1, service.getAllMaterias().size());
        assertEquals("Álgebra", service.getMateria(4L).nome());
        var updated = service.updateMateria(4L, new MateriaRequestDTO("Geometria", 2L));
        assertEquals("Geometria", updated.nome());
        service.deleteMateria(4L);
        verify(repository).deleteById(4L);

        when(repository.existsByNomeIgnoreCase("Álgebra")).thenReturn(true);
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> service.saveMateria(request))
                .getStatusCode().value());
    }

    @Test
    void secretariaMapeiaOperacoesDeLeituraEscritaEAtualizacao() {
        var repository = mock(SecretariaRepository.class);
        var mapper = org.mapstruct.factory.Mappers.getMapper(SecretariaMapper.class);
        var service = new SecretariaService(repository, mapper);
        var request = new SecretariaRequestDTO("Cultura", "Ações locais");
        var row = new Secretaria(); row.setIdSecretaria(3); row.setNomeSecretaria("Cultura");
        row.setDescricaoSecretaria("Ações locais");
        when(repository.save(any(Secretaria.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repository.findById(3L)).thenReturn(Optional.of(row));
        when(repository.findAll()).thenReturn(List.of(row));
        assertEquals("Cultura", service.saveSecretaria(request).nome_secretaria());
        assertEquals("Cultura", service.getSecretaria(3L).nome_secretaria());
        assertEquals(1, service.getAllSecretaria().size());
        assertEquals("Ações locais", service.updateSecretaria(3L, request).descricao_secretaria());
        service.deletSecretaria(3L);
        verify(repository).deleteById(3L);
    }

    @Test
    void categoriaDeAtividadeMapeiaOperacoesEEstadoPersistido() {
        var repository = mock(CategoriaAtividadeRepository.class);
        var mapper = org.mapstruct.factory.Mappers.getMapper(CategoriaAtividadeMapper.class);
        var service = new CategoriaAtividadeService(repository, mapper);
        var request = new CategoriaAtividadeRequestDTO("Oficina", "Prática");
        var row = new CategoriaAtividade(); row.setIdCategoria(8); row.setNome("Oficina"); row.setDescricao("Prática");
        when(repository.save(any(CategoriaAtividade.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repository.findById(8L)).thenReturn(Optional.of(row));
        when(repository.findAll()).thenReturn(List.of(row));
        assertEquals("Oficina", service.saveCategoriaAtividade(request).nome());
        assertEquals("Oficina", service.getCategoriaAtividade(8L).nome());
        assertEquals(1, service.getAllCategoriaAtividade().size());
        assertEquals("Prática", service.updateCategoriaAtividade(8L, request).descricao());
        service.deletCategoriaAtividade(8L);
        verify(repository).deleteById(8L);
    }

    @Test
    void nivelFormacaoMapeiaConsultaCriacaoAtualizacaoERemocao() {
        var repository = mock(NivelFormacaoRepository.class);
        var mapper = org.mapstruct.factory.Mappers.getMapper(NivelFormacaoMapper.class);
        var service = new NivelFormacaoService(repository, mapper);
        var request = new NivelFormacaoRequestDTO("Inicial", 1);
        var row = new NivelFormacao(); row.setIdNivel(2); row.setNomeNivel("Inicial"); row.setOrdemHierarquia(1);
        when(repository.save(any(NivelFormacao.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repository.findById(2L)).thenReturn(Optional.of(row));
        when(repository.findAll()).thenReturn(List.of(row));
        assertEquals("Inicial", service.saveNivelFormacao(request).nome_nivel());
        assertEquals(1, service.getNivelFormacao(2L).ordem_hierarquia());
        assertEquals(1, service.getAllNivelFormacao().size());
        assertEquals("Inicial", service.updateNivelFormacao(2L, request).nome_nivel());
        service.deletNivelFormacao(2L);
        verify(repository).deleteById(2L);
    }

    @Test
    void tipoParticipacaoMapeiaTipoDeHoraEOperacoesBasicas() {
        var repository = mock(TipoParticipacaoRepository.class);
        var mapper = org.mapstruct.factory.Mappers.getMapper(TipoParticipacaoMapper.class);
        var service = new TipoParticipacaoService(repository, mapper);
        var request = new TipoParticipacaoRequestDTO("Apoio", TipoHoraGerada.VOLUNTARIADO);
        var row = new TipoParticipacao(); row.setDescricao("Apoio"); row.setTipoHoraGerada(TipoHoraGerada.VOLUNTARIADO);
        when(repository.save(any(TipoParticipacao.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repository.findById(9L)).thenReturn(Optional.of(row));
        when(repository.findAll()).thenReturn(List.of(row));
        assertEquals(TipoHoraGerada.VOLUNTARIADO, service.saveTipoParticipacao(request).tipo_hora_gerada());
        assertEquals("Apoio", service.getTipoParticipacao(9L).descricao());
        assertEquals(1, service.getAllTipoParticipacao().size());
        assertEquals(TipoHoraGerada.VOLUNTARIADO, service.updateTipoParticipacao(9L, request).tipo_hora_gerada());
        service.deleteTipoParticipacao(9L);
        verify(repository).deleteById(9L);
    }
}
