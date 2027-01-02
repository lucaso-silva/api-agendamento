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

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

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

    @Test
    @Transactional
    void deveRetornarErroComNomePacienteMaiorQue255Caracteres() throws Exception{
        var pacienteNome = "x".repeat(256);
        var telefone = "1".repeat(15);
        var novoPacienteInput = new NovoPacienteInput(pacienteNome,
                telefone,
                null);

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(novoPacienteInput)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Requisição invalida"))
                .andExpect(jsonPath("$.instance").value("/api/pacientes"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Requisição invalida"))
                .andExpect(jsonPath("$.['invalid-params'][0]['reason']").value("length must be between 3 and 255"))
                .andExpect(jsonPath("$.['invalid-params'][0]['name']").value("nome"))
                .andExpect(jsonPath("$.['invalid-params']").value(hasSize(1)))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @Transactional
    void deveRetornarErroComTelefoneMaiorQue15Caracteres() throws Exception{
        var pacienteNome = "x".repeat(255);
        var telefone = "1".repeat(16);
        var novoPacienteInput = new NovoPacienteInput(pacienteNome,
                telefone,
                null);

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(novoPacienteInput)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Requisição invalida"))
                .andExpect(jsonPath("$.instance").value("/api/pacientes"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Requisição invalida"))
                .andExpect(jsonPath("$.['invalid-params'][0]['reason']").value("length must be between 8 and 15"))
                .andExpect(jsonPath("$.['invalid-params'][0]['name']").value("telefone"))
                .andExpect(jsonPath("$.['invalid-params']").value(hasSize(1)))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @Transactional
    void deveCriarPacienteComCarteirinhaNaoCadastradaDe50Caracteres() throws Exception{
        var carteirinhaId = "12345".repeat(10);
        var nomePaciente = "Maria Santos";
        var novoPacienteInput = new NovoPacienteInput(nomePaciente,
                "(11)1111-1111",
                carteirinhaId);

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(novoPacienteInput)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.nome").value(novoPacienteInput.nome()));

    }

    @Test
    @Transactional
    void deveRetornarErroComIdCarteirinhaMaiorQue50Caracteres() throws Exception{
        var carteirinhaId = "0" + "12345".repeat(10);
        var nomePaciente = "Maria Santos";
        var novoPacienteInput = new NovoPacienteInput(nomePaciente,
                "(11)1111-1111",
                carteirinhaId);

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(novoPacienteInput)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Requisição invalida"))
                .andExpect(jsonPath("$.instance").value("/api/pacientes"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Requisição invalida"))
                .andExpect(jsonPath("$.['invalid-params'][0]['reason']").value("length must be between 0 and 50"))
                .andExpect(jsonPath("$.['invalid-params'][0]['name']").value("carteirinhaId"))
                .andExpect(jsonPath("$.['invalid-params']").value(hasSize(1)))
                .andExpect(jsonPath("$.timestamp").exists());

    }
}
