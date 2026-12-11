package com.GestionDinero.finanzas.tasacambio;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Consulta la TRM oficial en el conjunto de datos abiertos de la Superfinanciera
 * (datos.gov.co, recurso 32sa-8pi3). Campos: valor, unidad, vigenciadesde, vigenciahasta.
 */
@Slf4j
@Component
public class ClienteTrm {

    private final boolean habilitada;
    private final String url;
    private final RestClient http;

    public ClienteTrm(@Value("${finanzas.trm.habilitada:true}") boolean habilitada,
                      @Value("${finanzas.trm.url}") String url) {
        this.habilitada = habilitada;
        this.url = url;
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(5));
        fabrica.setReadTimeout(Duration.ofSeconds(5));
        this.http = RestClient.builder().requestFactory(fabrica).build();
    }

    /** La TRM vigente en esa fecha, o vacío si está apagada o la consulta falla. */
    public Optional<Trm> consultar(LocalDate fecha) {
        if (!habilitada) {
            return Optional.empty();
        }
        try {
            var uri = UriComponentsBuilder.fromUriString(url)
                    .queryParam("$where", "vigenciadesde <= '" + fecha + "T00:00:00.000'")
                    .queryParam("$order", "vigenciadesde DESC")
                    .queryParam("$limit", 1)
                    .encode().build().toUri();
            FilaTrm[] filas = http.get().uri(uri).retrieve().body(FilaTrm[].class);
            if (filas == null || filas.length == 0 || filas[0].valor() == null) {
                return Optional.empty();
            }
            return Optional.of(new Trm(new BigDecimal(filas[0].valor()),
                    LocalDate.parse(filas[0].vigenciadesde().substring(0, 10))));
        } catch (RuntimeException e) {
            log.warn("No se pudo consultar la TRM en {}: {}", url, e.getMessage());
            return Optional.empty();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record FilaTrm(String valor, String vigenciadesde) {
    }
}
