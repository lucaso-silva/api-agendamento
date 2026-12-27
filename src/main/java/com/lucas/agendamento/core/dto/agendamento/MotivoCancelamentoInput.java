package com.lucas.agendamento.core.dto.agendamento;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MotivoCancelamentoInput(@Schema(description = "Motivo informado para o cancelamento do agendamento", example = "Paciente solicitou cancelamento")
                                      @NotBlank
                                      @Size(max = 255, message = "Motivo cancelamento deve ter ate 255 caracteres")
                                      String motivo) {
}
