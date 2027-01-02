package com.lucas.agendamento.infra.adapter.inbound.rest;

import com.lucas.agendamento.core.dto.paciente.NovoPacienteInput;
import com.lucas.agendamento.core.dto.paciente.PacienteOutput;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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

import java.util.Arrays;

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
class PacienteControllerTest {
    @Container
    private static final PostgreSQLContainer postgresqlContainer =  new PostgreSQLContainer("postgres:16")
            .withDatabaseName("agendamento")
            .withUsername("user")
            .withPassword("pass1234");

    @DynamicPropertySource
    private static void registerPostgresqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgresqlContainer::getJdbcUrl);
        registry.add("spring.datasource.username", postgresqlContainer::getUsername);
        registry.add("spring.datasource.password", postgresqlContainer::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper mapper;

    private final String BASE_URL = "/api/pacientes";

    @Test
    @Transactional
    void deveCriarPacienteQuandoDadosValidos() throws Exception{
        var pacienteNome = "x".repeat(255);
        var telefone = "1".repeat(15);
        var novoPacienteInput = new NovoPacienteInput(pacienteNome,
                telefone,
                null);

        var res = mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(novoPacienteInput)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.nome").value(pacienteNome))
                .andReturn();

        var responseBody = res.getResponse().getContentAsString();
        PacienteOutput output = mapper.readValue(responseBody, PacienteOutput.class);
        var pacienteId = output.id();

        var listaPacientes = mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andReturn();
        var responseBodyList = listaPacientes.getResponse().getContentAsString();
        PacienteOutput[] pacientes = mapper.readValue(responseBodyList, PacienteOutput[].class);

        var pacienteCriado = Arrays.stream(pacientes)
                .filter(paciente -> paciente.id().equals(pacienteId))
                .findFirst()
                .orElseThrow(()-> new AssertionError("Paciente criado nao encontrado"));

        assertAll(
                ()-> assertEquals(output.id(), pacienteCriado.id()),
                ()-> assertEquals(output.nome(), pacienteCriado.nome())
        );
    }
}
