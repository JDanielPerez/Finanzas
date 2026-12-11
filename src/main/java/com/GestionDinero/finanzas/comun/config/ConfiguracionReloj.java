package com.GestionDinero.finanzas.comun.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** Reloj de la aplicación en hora de Colombia; inyectarlo en vez de llamar a LocalDate.now(). */
@Configuration
public class ConfiguracionReloj {

    public static final ZoneId ZONA = ZoneId.of("America/Bogota");

    @Bean
    Clock reloj() {
        return Clock.system(ZONA);
    }
}
