package com.GestionDinero.finanzas.categorias;

import com.GestionDinero.finanzas.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CategoriaControladorTest extends PruebaDeIntegracion {

    @Test
    void crudDeCategorias() throws Exception {
        String token = registrarUsuario();
        String creada = mvc.perform(post("/api/categorias").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Mercado","tipo":"GASTO"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.activa").value(true))
                .andReturn().getResponse().getContentAsString();
        Integer id = com.jayway.jsonpath.JsonPath.read(creada, "$.id");

        mvc.perform(post("/api/categorias").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"mercado","tipo":"GASTO"}
                                """))
                .andExpect(status().isConflict());

        mvc.perform(put("/api/categorias/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Mercado y aseo","tipo":"GASTO","activa":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Mercado y aseo"))
                .andExpect(jsonPath("$.activa").value(false));

        mvc.perform(get("/api/categorias?tipo=GASTO").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mvc.perform(delete("/api/categorias/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/categorias/" + id).header("Authorization", token))
                .andExpect(status().isNotFound());
    }

    @Test
    void unUsuarioNoVeNiTocaLasCategoriasDeOtro() throws Exception {
        String ana = registrarUsuario();
        String beto = registrarUsuario();

        String creada = mvc.perform(post("/api/categorias").header("Authorization", ana)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Salario","tipo":"INGRESO"}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer id = com.jayway.jsonpath.JsonPath.read(creada, "$.id");

        mvc.perform(get("/api/categorias").header("Authorization", beto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/categorias/" + id).header("Authorization", beto))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/categorias/" + id).header("Authorization", beto)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Robada","tipo":"INGRESO"}
                                """))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/categorias/" + id).header("Authorization", beto))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/categorias/" + id).header("Authorization", ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Salario"));
    }
}
