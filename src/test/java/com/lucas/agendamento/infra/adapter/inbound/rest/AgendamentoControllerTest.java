package com.lucas.agendamento.infra.adapter.inbound.rest;

import com.lucas.agendamento.core.dto.agendamento.AgendamentoOutput;
import com.lucas.agendamento.factory.AgendamentoFactory;
import com.lucas.agendamento.infra.config.ClockTestConfig;
import org.junit.jupiter.api.Test;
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
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
                ()-> assertEquals(dataAgendamento, agendamentoCriado.dataConsulta()),
                ()-> assertEquals(output.status(), agendamentoCriado.status())
        );
    }
}
