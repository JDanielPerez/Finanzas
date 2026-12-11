package com.GestionDinero.finanzas.ingresos;

import com.GestionDinero.finanzas.PruebaDeIntegracion;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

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

class IngresoControladorTest extends PruebaDeIntegracion {

    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Bogota"));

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

    private Integer cuenta(String token, String json) throws Exception {
        return crear(token, "/api/cuentas", json);
    }

    private String ingreso(LocalDate fecha, String monto, Integer categoriaId, Integer cuentaId, String extra) {
        return """
                {"fecha":"%s","monto":%s,"categoriaId":%d,"cuentaId":%d%s}
                """.formatted(fecha, monto, categoriaId, cuentaId, extra);
    }

    private void saldoEs(String token, Integer cuentaId, double saldo) throws Exception {
        mvc.perform(get("/api/cuentas/" + cuentaId).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(saldo));
    }

    @Test
    void crearEditarYEliminarAjustaElSaldoDeLaCuenta() throws Exception {
        String token = registrarUsuario();
        Integer salario = categoria(token, "Salario", "INGRESO");
        Integer ahorros = cuenta(token, """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":1000000}""");
        Integer fidu = cuenta(token, """
                {"tipo":"FIDUCUENTA","nombre":"Fidu","saldo":0}""");

        Integer id = crear(token, "/api/ingresos", ingreso(HOY, "500000", salario, ahorros, ",\"descripcion\":\" Quincena \""));
        saldoEs(token, ahorros, 1500000.00);

        mvc.perform(get("/api/ingresos/" + id).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descripcion").value("Quincena"))
                .andExpect(jsonPath("$.categoriaNombre").value("Salario"))
                .andExpect(jsonPath("$.cuentaNombre").value("Nómina"))
                .andExpect(jsonPath("$.moneda").value("COP"))
                .andExpect(jsonPath("$.afectaSaldo").value(true));

        // Cambiar monto: se ajusta por la diferencia
        mvc.perform(put("/api/ingresos/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(HOY, "600000", salario, ahorros, "")))
                .andExpect(status().isOk());
        saldoEs(token, ahorros, 1600000.00);

        // Cambiar de cuenta: sale de la anterior y entra a la nueva
        mvc.perform(put("/api/ingresos/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(HOY, "600000", salario, fidu, "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cuentaNombre").value("Fidu"));
        saldoEs(token, ahorros, 1000000.00);
        saldoEs(token, fidu, 600000.00);

        // Dejar de afectar el saldo
        mvc.perform(put("/api/ingresos/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(HOY, "600000", salario, fidu, ",\"afectaSaldo\":false")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.afectaSaldo").value(false));
        saldoEs(token, fidu, 0.00);

        mvc.perform(put("/api/ingresos/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(HOY, "600000", salario, fidu, ",\"afectaSaldo\":true")))
                .andExpect(status().isOk());
        saldoEs(token, fidu, 600000.00);

        mvc.perform(delete("/api/ingresos/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());
        saldoEs(token, fidu, 0.00);
        mvc.perform(get("/api/ingresos/" + id).header("Authorization", token))
                .andExpect(status().isNotFound());
    }

    @Test
    void ingresoHistoricoSinAfectarSaldo() throws Exception {
        String token = registrarUsuario();
        Integer salario = categoria(token, "Salario", "INGRESO");
        Integer ahorros = cuenta(token, """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":1000000}""");

        crear(token, "/api/ingresos", ingreso(HOY.minusMonths(2), "300000", salario, ahorros, ",\"afectaSaldo\":false"));
        saldoEs(token, ahorros, 1000000.00);
    }

    @Test
    void validaCategoriaCuentaYFecha() throws Exception {
        String token = registrarUsuario();
        Integer salario = categoria(token, "Salario", "INGRESO");
        Integer mercado = categoria(token, "Mercado", "GASTO");
        Integer ahorros = cuenta(token, """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":0}""");
        Integer visa = cuenta(token, """
                {"tipo":"TARJETA_CREDITO","nombre":"Visa","saldo":0,"cupo":1000000,"diaCorte":10,"diaPago":25}""");
        Integer inactiva = cuenta(token, """
                {"tipo":"AHORROS","nombre":"Vieja","saldo":0,"activa":false}""");

        mvc.perform(post("/api/ingresos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(HOY.plusDays(1), "1000", mercado, visa, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.categoriaId").value("debe ser una categoría de ingresos"))
                .andExpect(jsonPath("$.campos.cuentaId").exists())
                .andExpect(jsonPath("$.campos.fecha").exists());

        mvc.perform(post("/api/ingresos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(HOY, "1000", salario, inactiva, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cuentaId").value("la cuenta está inactiva"));

        mvc.perform(post("/api/ingresos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(HOY, "0", salario, ahorros, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.monto").exists());

        mvc.perform(post("/api/ingresos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"monto\":1000}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.fecha").exists())
                .andExpect(jsonPath("$.campos.categoriaId").exists())
                .andExpect(jsonPath("$.campos.cuentaId").exists());
    }

    @Test
    void filtraPorMesCategoriaYCuentaYCalculaTotales() throws Exception {
        String token = registrarUsuario();
        Integer salario = categoria(token, "Salario", "INGRESO");
        Integer extras = categoria(token, "Extras", "INGRESO");
        Integer ahorros = cuenta(token, """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":0}""");
        Integer broker = cuenta(token, """
                {"tipo":"BROKER","nombre":"Broker USD","moneda":"USD","saldo":0}""");

        LocalDate esteMes = HOY.withDayOfMonth(1);
        LocalDate mesPasado = esteMes.minusMonths(1);
        crear(token, "/api/ingresos", ingreso(esteMes, "4000000", salario, ahorros, ""));
        crear(token, "/api/ingresos", ingreso(esteMes, "250000", extras, ahorros, ""));
        crear(token, "/api/ingresos", ingreso(esteMes, "150000", extras, ahorros, ""));
        crear(token, "/api/ingresos", ingreso(esteMes, "100.50", extras, broker, ""));
        crear(token, "/api/ingresos", ingreso(mesPasado, "3900000", salario, ahorros, ""));

        String mes = YearMonth.from(HOY).toString();
        mvc.perform(get("/api/ingresos?mes=" + mes).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));
        mvc.perform(get("/api/ingresos?categoriaId=" + salario).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].fecha").value(esteMes.toString()));
        mvc.perform(get("/api/ingresos?mes=" + mes + "&cuentaId=" + broker).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].moneda").value("USD"));

        mvc.perform(get("/api/ingresos/totales?mes=" + mes).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].moneda").value("COP"))
                .andExpect(jsonPath("$[0].total").value(4400000.00))
                .andExpect(jsonPath("$[0].cantidad").value(3))
                .andExpect(jsonPath("$[0].porCategoria[0].categoriaNombre").value("Salario"))
                .andExpect(jsonPath("$[0].porCategoria[1].total").value(400000.00))
                .andExpect(jsonPath("$[0].porCategoria[1].cantidad").value(2))
                .andExpect(jsonPath("$[1].moneda").value("USD"))
                .andExpect(jsonPath("$[1].total").value(100.50));

        saldoEs(token, ahorros, 8300000.00);
    }

    @Test
    void noSePuedeEliminarCuentaNiCategoriaConIngresos() throws Exception {
        String token = registrarUsuario();
        Integer salario = categoria(token, "Salario", "INGRESO");
        Integer ahorros = cuenta(token, """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":0}""");
        crear(token, "/api/ingresos", ingreso(HOY, "1000", salario, ahorros, ""));

        mvc.perform(delete("/api/cuentas/" + ahorros).header("Authorization", token))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/categorias/" + salario).header("Authorization", token))
                .andExpect(status().isConflict());
        saldoEs(token, ahorros, 1000.00);
    }

    @Test
    void unUsuarioNoVeNiTocaLosIngresosDeOtro() throws Exception {
        String ana = registrarUsuario();
        String beto = registrarUsuario();
        Integer salarioAna = categoria(ana, "Salario", "INGRESO");
        Integer cuentaAna = cuenta(ana, """
                {"tipo":"AHORROS","nombre":"Ahorros Ana","saldo":0}""");
        Integer id = crear(ana, "/api/ingresos", ingreso(HOY, "5000", salarioAna, cuentaAna, ""));

        Integer salarioBeto = categoria(beto, "Salario", "INGRESO");
        Integer cuentaBeto = cuenta(beto, """
                {"tipo":"AHORROS","nombre":"Ahorros Beto","saldo":0}""");

        mvc.perform(get("/api/ingresos").header("Authorization", beto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/ingresos/totales").header("Authorization", beto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/ingresos/" + id).header("Authorization", beto))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/ingresos/" + id).header("Authorization", beto)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(HOY, "1", salarioBeto, cuentaBeto, "")))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/ingresos/" + id).header("Authorization", beto))
                .andExpect(status().isNotFound());

        // Beto tampoco puede usar la categoría ni la cuenta de Ana
        mvc.perform(post("/api/ingresos").header("Authorization", beto)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(HOY, "1", salarioAna, cuentaAna, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.categoriaId").value("categoría no encontrada"))
                .andExpect(jsonPath("$.campos.cuentaId").doesNotExist());
        mvc.perform(post("/api/ingresos").header("Authorization", beto)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(HOY, "1", salarioBeto, cuentaAna, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cuentaId").value("cuenta no encontrada"));

        saldoEs(ana, cuentaAna, 5000.00);
        mvc.perform(get("/api/ingresos/" + id).header("Authorization", ana))
                .andExpect(status().isOk());
    }
}
