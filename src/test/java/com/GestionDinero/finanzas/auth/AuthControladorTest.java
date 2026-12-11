package com.GestionDinero.finanzas.auth;

import com.GestionDinero.finanzas.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControladorTest extends PruebaDeIntegracion {

    private static final String REGISTRO = """
            {"email":"Daniel.Prueba@Correo.co","nombre":"Daniel","clave":"clave-segura-123"}
            """;

    @Test
    void registroLoginYAccesoProtegido() throws Exception {
        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON).content(REGISTRO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tipo").value("Bearer"));

        // El correo se normaliza: el mismo correo con otras mayúsculas ya existe.
        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON).content(REGISTRO))
                .andExpect(status().isConflict());

        String login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"daniel.prueba@correo.co","clave":"clave-segura-123"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = com.jayway.jsonpath.JsonPath.read(login, "$.token");

        mvc.perform(get("/api/usuarios/yo").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("daniel.prueba@correo.co"))
                .andExpect(jsonPath("$.rol").value("USUARIO"));
    }

    @Test
    void claveIncorrectaDevuelve401() throws Exception {
        registrarUsuario();
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"nadie@correo.co","clave":"otra-clave-123"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sinTokenNoHayAcceso() throws Exception {
        mvc.perform(get("/api/usuarios/yo")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/usuarios/yo").header("Authorization", "Bearer token-falso"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validaLosDatosDeRegistro() throws Exception {
        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"no-es-correo","nombre":"","clave":"corta"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.email").exists())
                .andExpect(jsonPath("$.campos.clave").exists());
    }

    @Test
    void healthYSwaggerSonPublicos() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }
}
