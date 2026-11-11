package br.com.controlemedicamentos.compartilhado;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.time.ZoneId;

/** Grava ZoneId como texto ("America/Sao_Paulo"). Aplicado a todo atributo ZoneId. */
@Converter(autoApply = true)
public class ZoneIdConverter implements AttributeConverter<ZoneId, String> {

    @Override
    public String convertToDatabaseColumn(ZoneId zona) {
        return zona == null ? null : zona.getId();
    }

    @Override
    public ZoneId convertToEntityAttribute(String valor) {
        return valor == null ? null : ZoneId.of(valor);
    }
}
