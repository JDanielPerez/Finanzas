package com.GestionDinero.finanzas.presupuestos;

import com.GestionDinero.finanzas.PruebaDeIntegracion;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PresupuestoControladorTest extends PruebaDeIntegracion {

    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Bogota"));
    private static final YearMonth MES = YearMonth.from(HOY);

    @Autowired
    private JdbcTemplate jdbc;

    private Integer crear(String token, String ruta, String json) throws Exception {
        String r = mvc.perform(post(ruta).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(r, "$.id");
    }

    private Integer categoria(String token, String nombre, String tipo) throws Exception {
        return crear(token, "/api/categorias", """
                {"nombre":"%s","tipo":"%s"}""".formatted(nombre, tipo));
    }

    private void gasto(String token, String monto, String moneda, Integer categoriaId, Integer cuentaId) throws Exception {
        crear(token, "/api/gastos", """
                {"fecha":"%s","monto":%s,"moneda":"%s","categoriaId":%d,"cuentaId":%d}
                """.formatted(HOY, monto, moneda, categoriaId, cuentaId));
    }

    private String presupuesto(Integer categoriaId, YearMonth mes, String monto) {
        return """
                {"categoriaId":%d,"mes":"%s","monto":%s}""".formatted(categoriaId, mes, monto);
    }

    @Test
    void seguimientoConGastosEstadosYSinPresupuesto() throws Exception {
        jdbc.update("INSERT IGNORE INTO tasas_cambio (vigencia_desde, valor) VALUES ('2000-01-01', 4000.00)");
        String token = registrarUsuario();
        Integer mercado = categoria(token, "Mercado", "GASTO");
        Integer ocio = categoria(token, "Ocio", "GASTO");
        Integer salud = categoria(token, "Salud", "GASTO");
        Integer visa = crear(token, "/api/cuentas", """
                {"tipo":"TARJETA_CREDITO","nombre":"Visa","saldo":0,"cupo":5000000,"diaCorte":10,"diaPago":25}""");
        Integer ahorros = crear(token, "/api/cuentas", """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":5000000}""");
        Integer fidu = crear(token, "/api/cuentas", """
                {"tipo":"FIDUCUENTA","nombre":"Fidu","saldo":0}""");

        crear(token, "/api/presupuestos", presupuesto(mercado, MES, "1000000"));
        crear(token, "/api/presupuestos", presupuesto(ocio, MES, "100000"));

        gasto(token, "700000", "COP", mercado, ahorros);
        gasto(token, "25", "USD", mercado, visa);       // 25 × 4.000 = 100.000 COP
        gasto(token, "150000", "COP", ocio, ahorros);
        gasto(token, "80000", "COP", salud, ahorros);   // sin presupuesto

        // Una transferencia no es un gasto: no cambia nada.
        crear(token, "/api/transferencias", """
                {"fecha":"%s","cuentaOrigenId":%d,"monto":300000,"cuentaDestinoId":%d}""".formatted(HOY, ahorros, fidu));

        mvc.perform(get("/api/presupuestos?mes=" + MES).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mes").value(MES.toString()))
                .andExpect(jsonPath("$.trm").value(4000.00))
                .andExpect(jsonPath("$.presupuestos", hasSize(2)))
                .andExpect(jsonPath("$.presupuestos[0].categoriaNombre").value("Mercado"))
                .andExpect(jsonPath("$.presupuestos[0].gastado").value(800000.00))
                .andExpect(jsonPath("$.presupuestos[0].restante").value(200000.00))
                .andExpect(jsonPath("$.presupuestos[0].porcentaje").value(80.0))
                .andExpect(jsonPath("$.presupuestos[0].estado").value("CERCA"))
                .andExpect(jsonPath("$.presupuestos[0].cantidadGastos").value(2))
                .andExpect(jsonPath("$.presupuestos[0].incluyeConversion").value(true))
                .andExpect(jsonPath("$.presupuestos[1].categoriaNombre").value("Ocio"))
                .andExpect(jsonPath("$.presupuestos[1].restante").value(-50000.00))
                .andExpect(jsonPath("$.presupuestos[1].estado").value("EXCEDIDO"))
                .andExpect(jsonPath("$.totales", hasSize(1)))
                .andExpect(jsonPath("$.totales[0].presupuestado").value(1100000.00))
                .andExpect(jsonPath("$.totales[0].gastado").value(950000.00))
                .andExpect(jsonPath("$.sinPresupuesto", hasSize(1)))
                .andExpect(jsonPath("$.sinPresupuesto[0].categoriaNombre").value("Salud"))
                .andExpect(jsonPath("$.sinPresupuesto[0].gastado").value(80000.00));
    }

    @Test
    void validacionesYDuplicados() throws Exception {
        String token = registrarUsuario();
        Integer mercado = categoria(token, "Mercado", "GASTO");
        Integer sueldo = categoria(token, "Sueldo", "INGRESO");

        crear(token, "/api/presupuestos", presupuesto(mercado, MES, "500000"));

        mvc.perform(post("/api/presupuestos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(presupuesto(mercado, MES, "600000")))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/presupuestos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(presupuesto(sueldo, MES, "600000")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.categoriaId").value("debe ser una categoría de gastos"));

        mvc.perform(post("/api/presupuestos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(presupuesto(mercado, MES.plusMonths(1), "0")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.monto").exists());

        // Otro usuario no ve ni usa lo ajeno.
        String otro = registrarUsuario();
        mvc.perform(post("/api/presupuestos").header("Authorization", otro)
                        .contentType(MediaType.APPLICATION_JSON).content(presupuesto(mercado, MES, "1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.categoriaId").value("categoría no encontrada"));
        mvc.perform(get("/api/presupuestos?mes=" + MES).header("Authorization", otro))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.presupuestos", hasSize(0)));
    }

    @Test
    void editarCopiarYEliminar() throws Exception {
        String token = registrarUsuario();
        Integer mercado = categoria(token, "Mercado", "GASTO");
        Integer ocio = categoria(token, "Ocio", "GASTO");
        YearMonth siguiente = MES.plusMonths(1);

        Integer id = crear(token, "/api/presupuestos", presupuesto(mercado, MES, "500000"));
        crear(token, "/api/presupuestos", presupuesto(ocio, MES, "100000"));
        crear(token, "/api/presupuestos", presupuesto(ocio, siguiente, "120000"));

        mvc.perform(put("/api/presupuestos/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"categoriaId":%d,"mes":"%s","monto":650000,"moneda":"COP"}""".formatted(mercado, MES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monto").value(650000.00))
                .andExpect(jsonPath("$.estado").value("BIEN"));

        // Ocio ya tiene presupuesto el mes siguiente: solo se copia Mercado.
        mvc.perform(post("/api/presupuestos/copiar").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"desde":"%s","hacia":"%s"}""".formatted(MES, siguiente)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.copiados").value(1))
                .andExpect(jsonPath("$.omitidos").value(1));

        mvc.perform(get("/api/presupuestos?mes=" + siguiente).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avanceMes").value(0))
                .andExpect(jsonPath("$.presupuestos", hasSize(2)))
                .andExpect(jsonPath("$.presupuestos[0].monto").value(650000.00))
                .andExpect(jsonPath("$.presupuestos[1].monto").value(120000.00));

        mvc.perform(delete("/api/presupuestos/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/presupuestos/" + id).header("Authorization", token))
                .andExpect(status().isNotFound());
    }
}
