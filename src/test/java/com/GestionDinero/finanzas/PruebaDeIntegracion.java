package com.GestionDinero.finanzas;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Base para pruebas de API contra un MariaDB real (Testcontainers). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class PruebaDeIntegracion {

    @Autowired
    protected MockMvc mvc;

    /** Registra un usuario nuevo con correo único y devuelve el valor "Bearer ...". */
    protected String registrarUsuario() throws Exception {
        String email = "u-" + UUID.randomUUID() + "@prueba.co";
        String cuerpo = """
                {"email":"%s","nombre":"Prueba","clave":"clave-segura-123"}
                """.formatted(email);
        String respuesta = mvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + com.jayway.jsonpath.JsonPath.read(respuesta, "$.token");
    }
}
