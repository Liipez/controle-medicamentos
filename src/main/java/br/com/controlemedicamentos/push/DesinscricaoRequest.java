package br.com.controlemedicamentos.push;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DesinscricaoRequest(@NotBlank @Size(max = 1000) String endpoint) {
}
