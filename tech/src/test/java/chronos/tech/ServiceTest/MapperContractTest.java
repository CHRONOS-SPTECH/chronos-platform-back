package chronos.tech.ServiceTest;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.Collection;

import static org.junit.jupiter.api.Assertions.*;

class MapperContractTest {
    private static final List<String> MAPPERS = List.of(
            "AulaMapper", "CategoriaAtividadeMapper", "ChamadaAulaMapper", "EnderecoPessoaMapper",
            "EventoMapper", "GestaoSecretariaMapper", "HistoricoAcademicoMapper", "MateriaMapper",
            "MatriculaTurmaMapper", "NivelFormacaoMapper", "ParticipacaoMapper", "PerfilAcessoMapper",
            "PessoaMapper", "SecretariaMapper", "TemaAulaMapper", "TipoParticipacaoMapper",
            "TipoVinculoMapper", "TurmaMapper", "UsuarioMapper", "UsuarioPerfilMapper");

    @Test
    void mapeadoresGeradosAceitamDtosEModelosValidosEProduzemSaida() throws Exception {
        List<String> invoked = new ArrayList<>();
        for (String name : MAPPERS) {
            Class<?> mapperType = Class.forName("chronos.tech.application.mapper." + name);
            Object mapper = createMapper(mapperType);
            for (Method method : mapperType.getMethods()) {
                if (method.isSynthetic() || method.getDeclaringClass() == Object.class) continue;
                Object[] arguments = new Object[method.getParameterCount()];
                Class<?>[] parameters = method.getParameterTypes();
                for (int index = 0; index < parameters.length; index++) {
                    arguments[index] = createValue(parameters[index], method.getParameters()[index].getName());
                    if (arguments[index] != null && isDomainModel(parameters[index])) populateModel(arguments[index]);
                }

                Object result = method.invoke(mapper, arguments);
                if (method.getReturnType() != void.class) {
                    assertNotNull(result, name + "." + method.getName());
                }
                invoked.add(name + "." + method.getName());
            }
        }

        assertTrue(invoked.size() >= 55, "Todos os contratos de mapeamento devem ser exercitados");
    }

    @Test
    void matriculaMapeiaRelacoesComIdsEAtualizacaoNulaPreservaEstadoExistente() {
        var mapper = org.mapstruct.factory.Mappers.getMapper(
                chronos.tech.application.mapper.MatriculaTurmaMapper.class);
        var date = java.time.LocalDate.of(2026, 12, 7);
        var dto = new chronos.tech.application.dto.turma.MatriculaTurmaRequestDTO(12L, 34L, date);

        var model = mapper.toModel(dto);

        assertEquals(new chronos.tech.domain.model.classes.compostas.MatriculaTurmaId(12, 34), model.getId());
        assertEquals(12, model.getTurma().getIdTurma());
        assertEquals(34, model.getPessoa().getIdPessoa());
        assertEquals(date, model.getDataMatricula());
        var response = mapper.toResponse(model);
        assertEquals(12L, response.id_turma());
        assertEquals(34L, response.id_pessoa());
        assertEquals(date, response.data_matricula());

        var existing = new chronos.tech.domain.model.classes.MatriculaTurma();
        existing.setId(new chronos.tech.domain.model.classes.compostas.MatriculaTurmaId(1, 2));
        existing.setTurma(new chronos.tech.domain.model.classes.Turma());
        existing.setPessoa(new chronos.tech.domain.model.classes.Pessoa());
        existing.setDataMatricula(date.minusDays(1));
        mapper.updateFromDto(new chronos.tech.application.dto.turma.MatriculaTurmaRequestDTO(99L, 98L, null), existing);
        assertEquals(new chronos.tech.domain.model.classes.compostas.MatriculaTurmaId(1, 2), existing.getId());
        assertEquals(date.minusDays(1), existing.getDataMatricula());
        assertNotNull(existing.getTurma());
        assertNotNull(existing.getPessoa());

        mapper.updateFromDto(new chronos.tech.application.dto.turma.MatriculaTurmaRequestDTO(99L, 98L, date), existing);
        assertEquals(date, existing.getDataMatricula());
    }

    @Test
    void aulaMapperConverteIdsDeRelacionamentoEAtualizaSomenteValoresInformados() {
        var mapper = org.mapstruct.factory.Mappers.getMapper(chronos.tech.application.mapper.AulaMapper.class);
        var date = java.sql.Date.valueOf("2026-12-07");
        var start = java.sql.Time.valueOf("09:00:00");
        var end = java.sql.Time.valueOf("10:30:00");
        var dto = new chronos.tech.application.dto.aula.AulaRequestDTO(date, start, end,
                "AGENDADA", null, 4L, 7L, 9L);
        var aula = mapper.toModel(dto);
        assertEquals(4, aula.getTurma().getIdTurma());
        assertEquals(7, aula.getTema().getIdTema());
        assertEquals(9, aula.getInstrutor().getIdPessoa());
        assertEquals(date, aula.getDataAula());
        assertNull(aula.getStatusAula());

        aula.setIdAula(11);
        aula.setStatusAula(chronos.tech.domain.model.enums.StatusAula.AGENDADA);
        var response = mapper.toResponse(aula);
        assertEquals(11, response.id_aula());
        assertEquals(4L, response.id_turma());
        assertEquals(7L, response.id_tema());
        assertEquals(9L, response.id_instrutor());
        var patch = new chronos.tech.application.dto.aula.AulaRequestDTO(null, null, null,
                null, null, null, null, null);
        mapper.updateFromDto(patch, aula);
        assertEquals(start, aula.getHoraInicio());
        assertEquals(end, aula.getHoraFim());
        assertEquals(4, aula.getTurma().getIdTurma());
        assertEquals(chronos.tech.domain.model.enums.StatusAula.AGENDADA, aula.getStatusAula());
    }

    @Test
    void pessoaMapperPreservaCamposSensivelEAplicaAtualizacaoParcial() {
        var mapper = org.mapstruct.factory.Mappers.getMapper(chronos.tech.application.mapper.PessoaMapper.class);
        var born = java.time.LocalDate.of(2000, 1, 2);
        var dto = new chronos.tech.application.dto.pessoa.PessoaRequestDTO("Lia", "lia@example.com", "11999999999",
                "Feminino", "12345678901", true, "foto.png", 3, born, null, null, null, null);
        var person = mapper.toModel(dto);
        assertEquals("Lia", person.getNome());
        assertEquals(3, person.getTipoVinculo().getIdTipoVinculo());
        assertNull(person.getBiometriaFacial());
        person.setIdPessoa(55);
        person.setBiometriaFacial("encrypted-vector");
        var response = mapper.toResponse(person);
        assertEquals(55, response.id_pessoa());
        assertEquals("12345678901", response.cpf());
        assertEquals(born, response.data_nascimento());

        var partial = new chronos.tech.application.dto.pessoa.PessoaRequestDTO(null, null, null, null,
                null, null, null, null, null, null, null, null, null);
        mapper.updateFromDto(partial, person);
        assertEquals("Lia", person.getNome());
        assertEquals("encrypted-vector", person.getBiometriaFacial());
        assertEquals(3, person.getTipoVinculo().getIdTipoVinculo());
    }

    @Test
    void participacaoMapperConverteRelacoesEProtegeEstadoDePresencaEmAtualizacao() {
        var mapper = org.mapstruct.factory.Mappers.getMapper(chronos.tech.application.mapper.ParticipacaoMapper.class);
        var dto = new chronos.tech.application.dto.cadastro.ParticipacaoRequestDTO(8L, 9L, 3L, false);
        var model = mapper.toModel(dto);
        assertEquals(8, model.getEvento().getIdEvento());
        assertEquals(9, model.getPessoa().getIdPessoa());
        assertEquals(3, model.getIdTipoParticipacao().getIdTipoParticipacao());
        assertNull(model.getCompareceu());
        model.setCompareceu(true); model.setJustificativa("presença confirmada");
        var response = mapper.toResponse(model);
        assertEquals(8L, response.id_evento());
        assertEquals(9L, response.id_pessoa());
        assertEquals(3L, response.id_tipo_participacao());
        assertTrue(response.compareceu());
        assertNull(mapper.mapEvento(null));
        assertNull(mapper.mapPessoa(null));
        assertNull(mapper.mapTipoParticipacao(null));

        mapper.updateFromDto(new chronos.tech.application.dto.cadastro.ParticipacaoRequestDTO(null, null, null, false), model);
        assertTrue(model.getCompareceu());
        assertEquals("presença confirmada", model.getJustificativa());
        assertEquals(8, model.getEvento().getIdEvento());
    }

    @Test
    void chamadaAulaMapperAtualizaPresencaEMapeiaIdsCompostos() {
        var mapper = org.mapstruct.factory.Mappers.getMapper(chronos.tech.application.mapper.ChamadaAulaMapper.class);
        var dto = new chronos.tech.application.dto.chamada.ChamadaAulaRequestDTO(7L, 9L, true, "presente");
        var model = mapper.toModel(dto);
        assertEquals(7, model.getId().getIdAula());
        assertEquals(9, model.getId().getIdPessoa());
        assertEquals(7, model.getAula().getIdAula());
        assertEquals(9, model.getPessoa().getIdPessoa());
        var response = mapper.toResponse(model);
        assertEquals(7L, response.id_aula());
        assertEquals(9L, response.id_pessoa());
        assertTrue(response.compareceu());
        assertNull(mapper.mapAula(null));
        assertNull(mapper.mapPessoa(null));

        mapper.updateFromDto(new chronos.tech.application.dto.chamada.ChamadaAulaRequestDTO(null, null, false), model);
        assertFalse(model.getCompareceu());
        assertEquals("presente", model.getJustificativa());
        assertEquals(7, model.getAula().getIdAula());
    }

    @Test
    void eventoMapperOrdenaIdsDeTurmaEMapeiaParticipantesNulosEPreenchidos() {
        var mapper = org.mapstruct.factory.Mappers.getMapper(chronos.tech.application.mapper.EventoMapper.class);
        var turmaB = new chronos.tech.domain.model.classes.Turma(); turmaB.setIdTurma(9);
        var turmaA = new chronos.tech.domain.model.classes.Turma(); turmaA.setIdTurma(2);
        assertEquals(List.of(2, 9), mapper.mapTurmasToIds(Set.of(turmaB, turmaA)));
        assertEquals(List.of(), mapper.mapTurmasToIds(null));
        assertNull(mapper.toParticipante(null));
        var withoutPerson = new chronos.tech.domain.model.classes.ParticipacaoEvento();
        assertNull(mapper.toParticipante(withoutPerson));
        var person = new chronos.tech.domain.model.classes.Pessoa();
        person.setIdPessoa(12); person.setNome("Nina"); person.setEmail("nina@test");
        var participation = new chronos.tech.domain.model.classes.ParticipacaoEvento();
        participation.setPessoa(person); participation.setCompareceu(true);
        var participant = mapper.toParticipante(participation);
        assertEquals(12, participant.id_pessoa());
        assertEquals("Nina", participant.nome());
        assertTrue(participant.compareceu());

        var event = new chronos.tech.domain.model.classes.Evento();
        event.setIdEvento(4); event.setTitulo("Feira"); event.setTurmas(Set.of(turmaB, turmaA));
        event.setParticipacaoEventoLong(List.of(participation));
        var response = mapper.toResponse(event);
        assertEquals(List.of(2, 9), response.id_turmas());
        assertEquals("Nina", response.participantes().getFirst().nome());
        var patch = new chronos.tech.application.dto.evento.EventoRequestDTO("Novo título", null, null, null,
                null, null, null, "Novo local", null, null, null);
        mapper.updateFromDto(patch, event);
        assertEquals(4, event.getIdEvento());
        assertEquals("Novo título", event.getTitulo());
        assertEquals("Novo local", event.getLocalEvento());
        assertEquals(Set.of(turmaA, turmaB), event.getTurmas());
    }

    @Test
    void gestaoSecretariaMapperAtualizaCargoSemPerderRelacoesQuandoIdsSaoNulos() {
        var mapper = org.mapstruct.factory.Mappers.getMapper(chronos.tech.application.mapper.GestaoSecretariaMapper.class);
        var dto = new chronos.tech.application.dto.cadastro.GestaoSecretariaRequestDTO(
                4L, 8L, chronos.tech.domain.model.enums.CargoAcesso.DIRETOR);
        var model = mapper.toModel(dto);
        assertEquals(4, model.getPessoa().getIdPessoa());
        assertEquals(8, model.getSecretaria().getIdSecretaria());
        var response = mapper.toResponse(model);
        assertEquals(4L, response.id_pessoa());
        assertEquals(8L, response.id_secretaria());
        assertNull(mapper.mapPessoa(null));
        assertNull(mapper.mapSecretaria(null));
        mapper.updateFromDto(new chronos.tech.application.dto.cadastro.GestaoSecretariaRequestDTO(
                null, null, chronos.tech.domain.model.enums.CargoAcesso.ASSISTENTE), model);
        assertEquals(chronos.tech.domain.model.enums.CargoAcesso.ASSISTENTE, model.getCargoAcesso());
        assertEquals(4, model.getPessoa().getIdPessoa());
        assertEquals(8, model.getSecretaria().getIdSecretaria());
    }

    @Test
    void usuarioPerfilMapperConverteIdsEPreservaAssociacoesEmAtualizacaoParcial() {
        var mapper = org.mapstruct.factory.Mappers.getMapper(chronos.tech.application.mapper.UsuarioPerfilMapper.class);
        var dto = new chronos.tech.application.dto.usuario.UsuarioPerfilRequestDTO(7L, 3L);
        var model = mapper.toModel(dto);
        assertEquals(7, model.getUsuario().getIdUsuario());
        assertEquals(3, model.getPerfil().getIdPerfil());
        var response = mapper.toResponse(model);
        assertEquals(7L, response.id_usuario());
        assertEquals(3L, response.id_perfil());
        assertNull(mapper.mapUsuario(null));
        assertNull(mapper.mapPerfil(null));
        mapper.updateFromDto(new chronos.tech.application.dto.usuario.UsuarioPerfilRequestDTO(null, 5L), model);
        assertEquals(7, model.getUsuario().getIdUsuario());
        assertEquals(5, model.getPerfil().getIdPerfil());
    }

    private Object createMapper(Class<?> mapperType) throws Exception {
        Class<?> implementation = Class.forName(mapperType.getName() + "Impl");
        Constructor<?> constructor = implementation.getDeclaredConstructor();
        constructor.setAccessible(true);
        Object mapper = constructor.newInstance();
        for (Field field : implementation.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || !field.getType().isInterface()
                    || !field.getType().getPackageName().equals("chronos.tech.application.mapper")) continue;
            field.setAccessible(true);
            field.set(mapper, createMapper(field.getType()));
        }
        return mapper;
    }

    private Object createValue(Class<?> type) throws Exception {
        return createValue(type, "");
    }

    private Object createValue(Class<?> type, String name) throws Exception {
        if (type == String.class) {
            if (name.equalsIgnoreCase("statusAula")) return "AGENDADA";
            if (name.toLowerCase().contains("data")) return "2026-01-02";
            if (name.toLowerCase().contains("hora")) return "10:30";
            return "valor de teste";
        }
        if (type == Integer.class) return 1;
        if (type == Long.class) return 1L;
        if (type == Short.class) return (short) 1;
        if (type == Double.class) return 1D;
        if (type == Float.class) return 1F;
        if (type == Boolean.class) return true;
        if (type == java.time.LocalDate.class) return java.time.LocalDate.of(2026, 1, 2);
        if (type == java.time.LocalDateTime.class) return java.time.LocalDateTime.of(2026, 1, 2, 10, 30);
        if (type == java.time.LocalTime.class) return java.time.LocalTime.of(10, 30);
        if (type == java.sql.Date.class) return java.sql.Date.valueOf("2026-01-02");
        if (type == java.sql.Time.class) return java.sql.Time.valueOf("10:30:00");
        if (type == java.util.Date.class) return java.util.Date.from(java.time.Instant.parse("2026-01-02T10:30:00Z"));
        if (type.isPrimitive()) {
            if (type == boolean.class) return false;
            if (type == char.class) return '\0';
            if (type == byte.class) return (byte) 0;
            if (type == short.class) return (short) 0;
            if (type == int.class) return 0;
            if (type == long.class) return 0L;
            if (type == float.class) return 0F;
            return 0D;
        }
        if (type.isEnum()) return type.getEnumConstants()[0];
        if (List.class.isAssignableFrom(type)) return List.of();
        if (Set.class.isAssignableFrom(type)) return Set.of();
        if (Map.class.isAssignableFrom(type)) return Map.of();
        if (Collection.class.isAssignableFrom(type)) return List.of();
        if (type.isRecord()) {
            RecordComponent[] components = type.getRecordComponents();
            Class<?>[] parameterTypes = new Class<?>[components.length];
            Object[] values = new Object[components.length];
            for (int i = 0; i < components.length; i++) {
                parameterTypes[i] = components[i].getType();
                values[i] = createValue(parameterTypes[i], components[i].getName());
            }
            Constructor<?> constructor = type.getDeclaredConstructor(parameterTypes);
            constructor.setAccessible(true);
            return constructor.newInstance(values);
        }
        if (type.getPackageName().startsWith("java.")) return null;
        Constructor<?> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }

    private boolean isDomainModel(Class<?> type) {
        return type.getPackageName().equals("chronos.tech.domain.model.classes");
    }

    private void populateModel(Object model) throws Exception {
        for (Field field : model.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers())) continue;
            field.setAccessible(true);
            Class<?> type = field.getType();
            Object value;
            if (isDomainModel(type)) {
                Constructor<?> constructor = type.getDeclaredConstructor();
                constructor.setAccessible(true);
                value = constructor.newInstance();
            } else {
                value = createValue(type, field.getName());
            }
            field.set(model, value);
        }
    }
}
