package com.lucas.agendamento.infra.adapter.inbound.rest;

import com.lucas.agendamento.core.dto.agendamento.AgendamentoOutput;
import com.lucas.agendamento.core.dto.agendamento.MotivoCancelamentoInput;
import com.lucas.agendamento.core.dto.agendamento.NovoAgendamentoInput;
import com.lucas.agendamento.factory.AgendamentoFactory;
import com.lucas.agendamento.infra.config.ClockTestConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;

import static com.lucas.agendamento.core.domain.StatusAgendamento.AGENDADO;
import static com.lucas.agendamento.core.domain.StatusAgendamento.CANCELADO;
import static com.lucas.agendamento.core.domain.TipoAtendimento.INICIAL;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Testcontainers
@Import(ClockTestConfig.class)
class AgendamentoControllerTest {
    @Container
    private static final PostgreSQLContainer postgresqlContainer = new PostgreSQLContainer("postgres:16")
            .withDatabaseName("agendamento")
            .withUsername("user")
            .withPassword("pass1234");

    @DynamicPropertySource
    private static void registerPostgresqlProperties(DynamicPropertyRegistry registry){
        registry.add("spring.datasource.url", postgresqlContainer::getJdbcUrl);
        registry.add("spring.datasource.username", postgresqlContainer::getUsername);
        registry.add("spring.datasource.password", postgresqlContainer::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper mapper;

    @Autowired
    private Clock clock;

    private final String BASE_URL = "/api/agendamentos";

    @Test
    @Transactional
    void deveCriarUmNovoAgendamentoQuandoDadosValidos() throws Exception {
        var dataAgendamento = LocalDateTime.now(clock).plusDays(15);
        var novoAgendamentoInput = AgendamentoFactory.agendamentoInput(dataAgendamento);

        var res = mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(novoAgendamentoInput)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idAgendamento").isNotEmpty())
                .andExpect(jsonPath("$.pacienteNome").value("João da Silva"))
                .andExpect(jsonPath("$.profissionalNome").value("Dra. Ana Souza"))
                .andExpect(jsonPath("$.status").value(AGENDADO.name()))
                .andReturn();

        var responseBody = res.getResponse().getContentAsString();
        AgendamentoOutput output = mapper.readValue(responseBody, AgendamentoOutput.class);
        var agendamentoId = output.idAgendamento();

        var listaAgendamentos = mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andReturn();
        var responseBodyList = listaAgendamentos.getResponse().getContentAsString();
        AgendamentoOutput[] agendamentos = mapper.readValue(responseBodyList, AgendamentoOutput[].class);

        var agendamentoCriado = Arrays.stream(agendamentos)
                .filter(agendamento -> agendamentoId.equals(agendamento.idAgendamento()))
                .findFirst()
                .orElseThrow(()-> new AssertionError("Agendamento criado nao encontrado"));

        assertAll(
                ()-> assertEquals(output.pacienteNome(), agendamentoCriado.pacienteNome()),
                ()-> assertEquals(output.profissionalNome(), agendamentoCriado.profissionalNome()),
                ()-> assertEquals(output.dataConsulta(), agendamentoCriado.dataConsulta()),
                ()-> assertEquals(dataAgendamento, output.dataConsulta()),
                ()-> assertEquals(dataAgendamento, agendamentoCriado.dataConsulta()),
                ()-> assertEquals(output.status(), agendamentoCriado.status())
        );
    }

    @Test
    @Transactional
    void deveRetornarErroAoCriarAgendamentoComPacienteIdNulo() throws Exception{
        var dataConsulta = LocalDateTime.now(clock).plusDays(15);
        var novoAgendamentoInput = new NovoAgendamentoInput(null,
                1L,
                dataConsulta,
                INICIAL);

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(novoAgendamentoInput)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Requisição invalida"))
                .andExpect(jsonPath("$.instance").value("/api/agendamentos"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Requisição invalida"))
                .andExpect(jsonPath("$['invalid-params'][0]['reason']").value("must not be null"))
                .andExpect(jsonPath("$['invalid-params'][0]['name']").value("pacienteId"))
                .andExpect(jsonPath("$['invalid-params']").value(hasSize(1)))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @Transactional
    void deveRetornarErroAoCriarAgendamentoComProfissionalIdNulo() throws Exception{
        var dataConsulta = LocalDateTime.now(clock).plusDays(15);
        var novoAgendamentoInput = new NovoAgendamentoInput(1L,
                null,
                dataConsulta,
                INICIAL);

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(novoAgendamentoInput)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Requisição invalida"))
                .andExpect(jsonPath("$.instance").value("/api/agendamentos"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Requisição invalida"))
                .andExpect(jsonPath("$['invalid-params'][0]['reason']").value("must not be null"))
                .andExpect(jsonPath("$['invalid-params'][0]['name']").value("profissionalId"))
                .andExpect(jsonPath("$['invalid-params']").value(hasSize(1)))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    @Transactional
    void deveRetornarErroAoCriarAgendamentoComPacienteIdZeroOuNegativo(long pacienteId) throws Exception{
        var dataConsulta = LocalDateTime.now(clock).plusDays(15);
        var novoAgendamentoInput = new NovoAgendamentoInput(pacienteId,
                1L,
                dataConsulta,
                INICIAL);

    mockMvc.perform(post(BASE_URL)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(mapper.writeValueAsString(novoAgendamentoInput)))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.detail").value("Requisição invalida"))
            .andExpect(jsonPath("$.instance").value("/api/agendamentos"))
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.title").value("Requisição invalida"))
            .andExpect(jsonPath("$['invalid-params'][0]['reason']").value("must be greater than 0"))
            .andExpect(jsonPath("$['invalid-params'][0]['name']").value("pacienteId"))
            .andExpect(jsonPath("$['invalid-params']").value(hasSize(1)))
            .andExpect(jsonPath("$.timestamp").exists());
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    @Transactional
    void deveRetornarErroAoCriarAgendamentoComProfissionalIdZeroOuNegativo(long profissionalId) throws Exception{
        var dataConsulta = LocalDateTime.now(clock).plusDays(15);
        var novoAgendamentoInput = new NovoAgendamentoInput(1L,
                profissionalId,
                dataConsulta,
                INICIAL);

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(novoAgendamentoInput)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Requisição invalida"))
                .andExpect(jsonPath("$.instance").value("/api/agendamentos"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Requisição invalida"))
                .andExpect(jsonPath("$['invalid-params'][0]['reason']").value("must be greater than 0"))
                .andExpect(jsonPath("$['invalid-params'][0]['name']").value("profissionalId"))
                .andExpect(jsonPath("$['invalid-params']").value(hasSize(1)))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @Transactional
    void deveCancelarAgendamentoComMotivoDe255Caracteres() throws Exception{
        var motivoAte255Chars = "x".repeat(255);
        var motivoCancelamento = new MotivoCancelamentoInput(motivoAte255Chars);
        var agendamentoId = 1L;

        mockMvc.perform(patch(BASE_URL+"/{agendamentoId}/cancelamento", agendamentoId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(motivoCancelamento)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idAgendamento").value(agendamentoId))
                .andExpect(jsonPath("$.pacienteNome").exists())
                .andExpect(jsonPath("$.profissionalNome").exists())
                .andExpect(jsonPath("$.dataConsulta").exists())
                .andExpect(jsonPath("$.status").value(CANCELADO.name()));

        var listaAgendamentos = mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andReturn();
        var responseBodyList = listaAgendamentos.getResponse().getContentAsString();
        AgendamentoOutput[] agendamentos = mapper.readValue(responseBodyList, AgendamentoOutput[].class);

        var agendamentoCancelado = Arrays.stream(agendamentos)
                .filter(agendamento -> agendamento.idAgendamento().equals(agendamentoId))
                .findFirst()
                .orElseThrow(()-> new AssertionError("Agendamento nao encontrado"));

        assertEquals(CANCELADO, agendamentoCancelado.status());

    }

    @Test
    @Transactional
    void deveRetornarErroAoCancelarAgendamentoComMotivoMaiorQue255Caracteres() throws Exception{
        var motivo256Chars = "x".repeat(256);
        var motivoCancelamento = new MotivoCancelamentoInput(motivo256Chars);
        var agendamentoId = 1L;

        mockMvc.perform(patch(BASE_URL+"/{agendamentoId}/cancelamento", agendamentoId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(motivoCancelamento)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Requisição invalida"))
                .andExpect(jsonPath("$.instance").value("/api/agendamentos/"+agendamentoId+"/cancelamento"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Requisição invalida"))
                .andExpect(jsonPath("$.['invalid-params'][0]['reason']").value("Motivo cancelamento deve ter ate 255 caracteres"))
                .andExpect(jsonPath("$.['invalid-params'][0]['name']").value("motivo"))
                .andExpect(jsonPath("$.['invalid-params']").value(hasSize(1)))
                .andExpect(jsonPath("$.timestamp").exists());

        var listaAgendamentos = mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andReturn();
        var responseBodyList = listaAgendamentos.getResponse().getContentAsString();
        AgendamentoOutput[] agendamentos = mapper.readValue(responseBodyList, AgendamentoOutput[].class);

        var agendamentoRetornado = Arrays.stream(agendamentos)
                .filter(agendamento -> agendamento.idAgendamento().equals(agendamentoId))
                .findFirst()
                .orElseThrow(()-> new AssertionError("Agendamento nao encontrado"));

        assertEquals(AGENDADO, agendamentoRetornado.status());

    }

    @Test
    @Transactional
    void deveRetornarErroAoCancelarAgendamentoComMotivoVazio() throws Exception {
        var agendamentoId = 1L;
        var motivoCancelamento = new MotivoCancelamentoInput("");

        mockMvc.perform(patch(BASE_URL+"/"+"{agendamentoId}"+"/cancelamento", agendamentoId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(mapper.writeValueAsString(motivoCancelamento)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Requisição invalida"))
                .andExpect(jsonPath("$.instance").value("/api/agendamentos/1/cancelamento"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Requisição invalida"))
                .andExpect(jsonPath("$['invalid-params'][0]['name']").value("motivo"))
                .andExpect(jsonPath("$['invalid-params'][0]['reason']").exists())
                .andExpect(jsonPath("$.timestamp").exists());

        var listaAgendamentos = mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andReturn();
        var agendamentosBodyList = listaAgendamentos.getResponse().getContentAsString();
        AgendamentoOutput[] agendamentos = mapper.readValue(agendamentosBodyList, AgendamentoOutput[].class);

        var agendamentoRetornado = Arrays.stream(agendamentos)
                .filter(agendamento -> agendamento.idAgendamento().equals(agendamentoId))
                .findFirst()
                .orElseThrow(()-> new AssertionError("Agendamento nao encontrado"));

        assertEquals(AGENDADO, agendamentoRetornado.status());
    }

    @Test
    @Transactional
    void deveRetornarErroAoCancelarAgendamentoInexistente() throws Exception{
        var motivoCancelamento = new MotivoCancelamentoInput("Paciente solicitou cancelamento");
        var idAgendamentoInexistente = 999L;

        mockMvc.perform(patch(BASE_URL+"/"+"{agendamentoId}"+"/cancelamento", idAgendamentoInexistente)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(mapper.writeValueAsString(motivoCancelamento)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Agendamento id '"+idAgendamentoInexistente+"' nao encontrado"))
                .andExpect(jsonPath("$.instance").value("/api/agendamentos/"+idAgendamentoInexistente+"/cancelamento"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Regra de negócio violada"))
                .andExpect(jsonPath("$.code").value("agendamento.agendamento-nao-encontrado"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$['invalid-params']").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    @Transactional
    void deveLancarErroAoCancelarAgendamentoComAgendamentoIdZeroOuNegativo(long agendamentoId) throws Exception{
        var motivoCancelamento = new MotivoCancelamentoInput("Paciente solicitou cancelamento");

        mockMvc.perform(patch(BASE_URL+"/{agendamentoId}"+"/cancelamento", agendamentoId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(motivoCancelamento)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Requisição invalida"))
                .andExpect(jsonPath("$.instance").value("/api/agendamentos/"+agendamentoId+"/cancelamento"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Requisição invalida"))
                .andExpect(jsonPath("$.['invalid-params'][0]['reason']").value("Agendamento Id deve ser maior que zero"))
                .andExpect(jsonPath("$.['invalid-params'][0]['name']").value("agendamentoId"))
                .andExpect(jsonPath("$.['invalid-params']").value(hasSize(1)))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @Transactional
    void deveRetornarErroAoCancelarAgendamentoJaCancelado() throws Exception{
        var agendamentoCanceladoId = 2L; //conforme dados V2
        var motivoCancelamento = new MotivoCancelamentoInput("Imprevisto medico");

        mockMvc.perform(patch(BASE_URL+"/"+"{agendamentoCanceladoId}"+"/cancelamento", agendamentoCanceladoId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(motivoCancelamento)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Agendamento encontra-se cancelado"))
                .andExpect(jsonPath("$.instance").value("/api/agendamentos/"+agendamentoCanceladoId+"/cancelamento"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Operação inválida"))
                .andExpect(jsonPath("$.code").value("agendamento.agendamento-cancelado"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$['invalid-params']").doesNotExist());

        var listaAgendamentos = mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andReturn();

        var agendamentosBodyList = listaAgendamentos.getResponse().getContentAsString();
        AgendamentoOutput[] agendamentos = mapper.readValue(agendamentosBodyList, AgendamentoOutput[].class);

        var agendamentoRetornado = Arrays.stream(agendamentos)
                .filter(agendamento -> agendamento.idAgendamento().equals(agendamentoCanceladoId))
                .findFirst()
                .orElseThrow(()-> new AssertionError("Agendamento nao encontrado"));

        assertEquals(CANCELADO, agendamentoRetornado.status());
    }
}
