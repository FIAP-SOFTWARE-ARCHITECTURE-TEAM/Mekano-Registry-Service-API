package com.fiap.mekano.registry.domain.valueobject;

import com.fiap.mekano.registry.domain.exception.AppException;
import com.fiap.mekano.registry.domain.exception.Messages;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.util.Set;

/**
 * Value Object de telefone brasileiro (RN-061, CR-004).
 *
 * <p>Aceita somente digitos, 10 (fixo) ou 11 (celular), com DDD valido (lista
 * da ANATEL) e sem DDI. Valor com DDI, mascara, espacos, letras ou outro
 * tamanho e recusado (ERR-017); nao ha normalizacao silenciosa. O Billing
 * acrescenta o {@code 55} ao enviar o aviso por WhatsApp.
 */
@Getter
@EqualsAndHashCode
@ToString
public final class Telefone {

    private static final Set<String> VALID_DDDS = Set.of(
            "11", "12", "13", "14", "15", "16", "17", "18", "19",
            "21", "22", "24", "27", "28",
            "31", "32", "33", "34", "35", "37", "38",
            "41", "42", "43", "44", "45", "46", "47", "48", "49",
            "51", "53", "54", "55",
            "61", "62", "63", "64", "65", "66", "67", "68", "69",
            "71", "73", "74", "75", "77", "79",
            "81", "82", "83", "84", "85", "86", "87", "88", "89",
            "91", "92", "93", "94", "95", "96", "97", "98", "99"
    );

    private final String value;

    public Telefone(String value) {
        if (value == null || !value.matches("^[0-9]{10,11}$") || !VALID_DDDS.contains(value.substring(0, 2))) {
            throw new AppException(400, Messages.get("telefone.invalid"));
        }
        this.value = value;
    }
}
