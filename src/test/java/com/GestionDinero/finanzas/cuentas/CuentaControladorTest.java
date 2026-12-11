package com.GestionDinero.finanzas.cuentas;

import com.GestionDinero.finanzas.PruebaDeIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CuentaControladorTest extends PruebaDeIntegracion {

    @Autowired
    private JdbcTemplate jdbc;

    private Integer crear(String token, String json) throws Exception {
        String creada = mvc.perform(post("/api/cuentas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(creada, "$.id");
    }

    @Test
    void crudDeCuentaDeAhorros() throws Exception {
        String token = registrarUsuario();
        Integer id = crear(token, """
                {"tipo":"AHORROS","nombre":"Nómina","entidad":"Bancolombia","ultimosDigitos":"1234","saldo":1500000.50}
                """);

        mvc.perform(get("/api/cuentas/" + id).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moneda").value("COP"))
                .andExpect(jsonPath("$.saldo").value(1500000.50))
                .andExpect(jsonPath("$.activa").value(true))
                .andExpect(jsonPath("$.cupo").doesNotExist());

        mvc.perform(post("/api/cuentas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"FIDUCUENTA","nombre":"nómina","saldo":0}
                                """))
                .andExpect(status().isConflict());

        mvc.perform(put("/api/cuentas/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"AHORROS","nombre":"Nómina Bancolombia","saldo":200000,"tasaEa":0.5,"activa":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Nómina Bancolombia"))
                .andExpect(jsonPath("$.tasaEa").value(0.5))
                .andExpect(jsonPath("$.activa").value(false));

        mvc.perform(put("/api/cuentas/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"BROKER","nombre":"Nómina Bancolombia","saldo":200000}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.tipo").exists());

        mvc.perform(delete("/api/cuentas/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/cuentas/" + id).header("Authorization", token))
                .andExpect(status().isNotFound());
    }

    @Test
    void tarjetaDeCreditoCalculaDisponibleYFechas() throws Exception {
        String token = registrarUsuario();
        Integer id = crear(token, """
                {"tipo":"TARJETA_CREDITO","nombre":"Visa","saldo":800000,"cupo":3000000,"diaCorte":15,"diaPago":31,"tasaEa":28.5}
                """);

        mvc.perform(get("/api/cuentas/" + id).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponible").value(2200000.00))
                .andExpect(jsonPath("$.proximoCorte").exists())
                .andExpect(jsonPath("$.proximoPago").exists());

        mvc.perform(post("/api/cuentas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"TARJETA_CREDITO","nombre":"Master","saldo":0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cupo").exists())
                .andExpect(jsonPath("$.campos.diaCorte").exists())
                .andExpect(jsonPath("$.campos.diaPago").exists());
    }

    @Test
    void cdtCalculaInteresesYValidaFechas() throws Exception {
        String token = registrarUsuario();
        Integer id = crear(token, """
                {"tipo":"CDT","nombre":"CDT 360","saldo":10000000,"tasaEa":10,
                 "fechaApertura":"2026-01-01","fechaVencimiento":"2027-01-01"}
                """);

        mvc.perform(get("/api/cuentas/" + id).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plazoDias").value(365))
                .andExpect(jsonPath("$.interesEstimado").value(1000000.00))
                .andExpect(jsonPath("$.valorAlVencimiento").value(11000000.00));

        mvc.perform(post("/api/cuentas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"CDT","nombre":"CDT malo","saldo":1000,"tasaEa":10,"cupo":5,
                                 "fechaApertura":"2026-05-01","fechaVencimiento":"2026-04-01"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cupo").exists())
                .andExpect(jsonPath("$.campos.fechaVencimiento").exists());
    }

    @Test
    void resumenSumaActivosYRestaDeudaDeTarjetas() throws Exception {
        String token = registrarUsuario();
        crear(token, """
                {"tipo":"AHORROS","nombre":"Ahorros","saldo":1000000}
                """);
        crear(token, """
                {"tipo":"BROKER","nombre":"Broker","saldo":500000}
                """);
        crear(token, """
                {"tipo":"TARJETA_CREDITO","nombre":"Visa","saldo":300000,"cupo":2000000,"diaCorte":10,"diaPago":25}
                """);
        crear(token, """
                {"tipo":"AHORROS","nombre":"Inactiva","saldo":999,"activa":false}
                """);
        crear(token, """
                {"tipo":"BROKER","nombre":"Broker USD","moneda":"USD","saldo":100}
                """);

        mvc.perform(get("/api/cuentas/resumen").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].moneda").value("COP"))
                .andExpect(jsonPath("$[0].activos").value(1500000.00))
                .andExpect(jsonPath("$[0].pasivos").value(300000.00))
                .andExpect(jsonPath("$[0].neto").value(1200000.00))
                .andExpect(jsonPath("$[1].moneda").value("USD"))
                .andExpect(jsonPath("$[1].neto").value(100.00));

        mvc.perform(get("/api/cuentas?tipo=BROKER").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void tarjetaConDeudaEnPesosYEnDolares() throws Exception {
        // En pruebas no se consulta datos.gov.co: se usa la última TRM guardada.
        jdbc.update("INSERT IGNORE INTO tasas_cambio (vigencia_desde, valor) VALUES ('2000-01-01', 4000.00)");
        String token = registrarUsuario();
        Integer id = crear(token, """
                {"tipo":"TARJETA_CREDITO","nombre":"Visa","saldo":800000,"deudaUsd":120.55,
                 "cupo":3000000,"diaCorte":15,"diaPago":30}
                """);
        crear(token, """
                {"tipo":"AHORROS","nombre":"Ahorros","saldo":1000000}
                """);

        mvc.perform(get("/api/cuentas/" + id).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(800000.00))
                .andExpect(jsonPath("$.deudaUsd").value(120.55))
                .andExpect(jsonPath("$.trm").value(4000.00))
                .andExpect(jsonPath("$.deudaUsdEnPesos").value(482200.00))
                .andExpect(jsonPath("$.disponible").value(1717800.00));

        mvc.perform(get("/api/cuentas/resumen").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].moneda").value("COP"))
                .andExpect(jsonPath("$[0].neto").value(200000.00))
                .andExpect(jsonPath("$[1].moneda").value("USD"))
                .andExpect(jsonPath("$[1].pasivos").value(120.55))
                .andExpect(jsonPath("$[1].neto").value(-120.55));

        mvc.perform(post("/api/cuentas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"AHORROS","nombre":"Con USD","saldo":10,"deudaUsd":5}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.deudaUsd").exists());
    }

    @Test
    void losMontosAdmitenMaximoDosDecimales() throws Exception {
        String token = registrarUsuario();
        mvc.perform(post("/api/cuentas").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"AHORROS","nombre":"Ahorros","saldo":10.123,"tasaEa":1.125}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.saldo").exists())
                .andExpect(jsonPath("$.campos.tasaEa").exists());

        Integer id = crear(token, """
                {"tipo":"AHORROS","nombre":"Ahorros","saldo":1000000,"tasaEa":9.25}
                """);
        mvc.perform(get("/api/cuentas/" + id).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(1000000.00))
                .andExpect(jsonPath("$.tasaEa").value(9.25));
    }

    @Test
    void unUsuarioNoVeNiTocaLasCuentasDeOtro() throws Exception {
        String ana = registrarUsuario();
        String beto = registrarUsuario();
        Integer id = crear(ana, """
                {"tipo":"AHORROS","nombre":"Ahorros Ana","saldo":5000}
                """);

        mvc.perform(get("/api/cuentas").header("Authorization", beto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/cuentas/resumen").header("Authorization", beto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/cuentas/" + id).header("Authorization", beto))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/cuentas/" + id).header("Authorization", beto)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"AHORROS","nombre":"Robada","saldo":0}
                                """))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/cuentas/" + id).header("Authorization", beto))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/cuentas/" + id).header("Authorization", ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Ahorros Ana"));
    }
}
