package com.GestionDinero.finanzas.gastos;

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

class GastoControladorTest extends PruebaDeIntegracion {

    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Bogota"));
    private static final String VISA = """
            {"tipo":"TARJETA_CREDITO","nombre":"Visa","saldo":0,"cupo":5000000,"diaCorte":10,"diaPago":25}""";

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

    private String gasto(LocalDate fecha, String monto, Integer categoriaId, Integer cuentaId, String extra) {
        return """
                {"fecha":"%s","monto":%s,"categoriaId":%d,"cuentaId":%d%s}
                """.formatted(fecha, monto, categoriaId, cuentaId, extra);
    }

    private void actualizar(String token, Integer id, String json) throws Exception {
        mvc.perform(put("/api/gastos/" + id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk());
    }

    private void saldoEs(String token, Integer cuentaId, double saldo) throws Exception {
        mvc.perform(get("/api/cuentas/" + cuentaId).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(saldo));
    }

    /** Deuda en dólares de la tarjeta; null = sin deuda en dólares (el campo no viene). */
    private void deudaUsdEs(String token, Integer cuentaId, Double deuda) throws Exception {
        mvc.perform(get("/api/cuentas/" + cuentaId).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(deuda == null ? jsonPath("$.deudaUsd").doesNotExist() : jsonPath("$.deudaUsd").value(deuda));
    }

    @Test
    void crearEditarYEliminarRestaDelSaldoDeLaCuenta() throws Exception {
        String token = registrarUsuario();
        Integer mercado = categoria(token, "Mercado", "GASTO");
        Integer ahorros = cuenta(token, """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":1000000}""");
        Integer fidu = cuenta(token, """
                {"tipo":"FIDUCUENTA","nombre":"Fidu","saldo":500000}""");

        Integer id = crear(token, "/api/gastos", gasto(HOY, "200000", mercado, ahorros, ",\"descripcion\":\" Éxito \""));
        saldoEs(token, ahorros, 800000.00);

        mvc.perform(get("/api/gastos/" + id).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descripcion").value("Éxito"))
                .andExpect(jsonPath("$.categoriaNombre").value("Mercado"))
                .andExpect(jsonPath("$.cuentaNombre").value("Nómina"))
                .andExpect(jsonPath("$.cuentaTipo").value("AHORROS"))
                .andExpect(jsonPath("$.moneda").value("COP"))
                .andExpect(jsonPath("$.afectaSaldo").value(true));

        // Cambiar monto: se ajusta por la diferencia
        actualizar(token, id, gasto(HOY, "250000", mercado, ahorros, ""));
        saldoEs(token, ahorros, 750000.00);

        // Cambiar de cuenta: se devuelve a la anterior y sale de la nueva
        actualizar(token, id, gasto(HOY, "250000", mercado, fidu, ""));
        saldoEs(token, ahorros, 1000000.00);
        saldoEs(token, fidu, 250000.00);

        // Dejar de afectar el saldo y volver a afectarlo
        actualizar(token, id, gasto(HOY, "250000", mercado, fidu, ",\"afectaSaldo\":false"));
        saldoEs(token, fidu, 500000.00);
        actualizar(token, id, gasto(HOY, "250000", mercado, fidu, ",\"afectaSaldo\":true"));
        saldoEs(token, fidu, 250000.00);

        mvc.perform(delete("/api/gastos/" + id).header("Authorization", token))
                .andExpect(status().isNoContent());
        saldoEs(token, fidu, 500000.00);
        mvc.perform(get("/api/gastos/" + id).header("Authorization", token))
                .andExpect(status().isNotFound());
    }

    @Test
    void gastoHistoricoSinAfectarSaldo() throws Exception {
        String token = registrarUsuario();
        Integer mercado = categoria(token, "Mercado", "GASTO");
        Integer ahorros = cuenta(token, """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":1000000}""");

        crear(token, "/api/gastos", gasto(HOY.minusMonths(2), "300000", mercado, ahorros, ",\"afectaSaldo\":false"));
        saldoEs(token, ahorros, 1000000.00);
    }

    @Test
    void permiteDejarElSaldoEnNegativo() throws Exception {
        String token = registrarUsuario();
        Integer mercado = categoria(token, "Mercado", "GASTO");
        Integer ahorros = cuenta(token, """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":100}""");

        crear(token, "/api/gastos", gasto(HOY, "150.50", mercado, ahorros, ""));
        saldoEs(token, ahorros, -50.50);
    }

    @Test
    void conTarjetaAumentaLaDeudaEnLaMonedaDelGasto() throws Exception {
        String token = registrarUsuario();
        Integer viajes = categoria(token, "Viajes", "GASTO");
        Integer visa = cuenta(token, VISA);

        // En pesos: sube la deuda en pesos (saldo)
        Integer cop = crear(token, "/api/gastos", gasto(HOY, "300000", viajes, visa, ""));
        saldoEs(token, visa, 300000.00);
        deudaUsdEs(token, visa, null);

        // En dólares: sube la deuda en dólares, la deuda en pesos no cambia
        Integer usd = crear(token, "/api/gastos", gasto(HOY, "120.50", viajes, visa, ",\"moneda\":\"USD\""));
        saldoEs(token, visa, 300000.00);
        deudaUsdEs(token, visa, 120.50);
        mvc.perform(get("/api/gastos/" + usd).header("Authorization", token))
                .andExpect(jsonPath("$.moneda").value("USD"))
                .andExpect(jsonPath("$.cuentaTipo").value("TARJETA_CREDITO"));

        // Pasar el gasto en dólares a pesos: sale de la deuda USD y entra a la deuda COP
        actualizar(token, usd, gasto(HOY, "500000", viajes, visa, ",\"moneda\":\"COP\""));
        saldoEs(token, visa, 800000.00);
        deudaUsdEs(token, visa, null);

        // Y de vuelta a dólares
        actualizar(token, usd, gasto(HOY, "80", viajes, visa, ",\"moneda\":\"USD\""));
        saldoEs(token, visa, 300000.00);
        deudaUsdEs(token, visa, 80.00);

        // Eliminar revierte cada uno en su moneda
        mvc.perform(delete("/api/gastos/" + usd).header("Authorization", token))
                .andExpect(status().isNoContent());
        deudaUsdEs(token, visa, null);
        mvc.perform(delete("/api/gastos/" + cop).header("Authorization", token))
                .andExpect(status().isNoContent());
        saldoEs(token, visa, 0.00);

        // Los totales separan las monedas del gasto
        crear(token, "/api/gastos", gasto(HOY, "50", viajes, visa, ",\"moneda\":\"USD\""));
        crear(token, "/api/gastos", gasto(HOY, "10000", viajes, visa, ""));
        mvc.perform(get("/api/gastos/totales").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].moneda").value("COP"))
                .andExpect(jsonPath("$[0].total").value(10000.00))
                .andExpect(jsonPath("$[1].moneda").value("USD"))
                .andExpect(jsonPath("$[1].total").value(50.00));
    }

    @Test
    void tarjetaEnDolaresUsaSuSaldo() throws Exception {
        String token = registrarUsuario();
        Integer viajes = categoria(token, "Viajes", "GASTO");
        Integer amex = cuenta(token, """
                {"tipo":"TARJETA_CREDITO","nombre":"Amex USD","moneda":"USD","saldo":0,"cupo":3000,"diaCorte":10,"diaPago":25}""");

        crear(token, "/api/gastos", gasto(HOY, "99.99", viajes, amex, ""));
        saldoEs(token, amex, 99.99);
        deudaUsdEs(token, amex, null);

        mvc.perform(post("/api/gastos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gasto(HOY, "1000", viajes, amex, ",\"moneda\":\"COP\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.moneda").value("debe ser la moneda de la cuenta (USD)"));
    }

    @Test
    void validaCategoriaCuentaMonedaYFecha() throws Exception {
        String token = registrarUsuario();
        Integer mercado = categoria(token, "Mercado", "GASTO");
        Integer salario = categoria(token, "Salario", "INGRESO");
        Integer ahorros = cuenta(token, """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":0}""");
        Integer broker = cuenta(token, """
                {"tipo":"BROKER","nombre":"Broker","saldo":0}""");
        Integer cdt = cuenta(token, """
                {"tipo":"CDT","nombre":"CDT","saldo":1000000,"tasaEa":10,"fechaApertura":"%s","fechaVencimiento":"%s"}"""
                .formatted(HOY, HOY.plusMonths(6)));
        Integer inactiva = cuenta(token, """
                {"tipo":"AHORROS","nombre":"Vieja","saldo":0,"activa":false}""");

        mvc.perform(post("/api/gastos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gasto(HOY.plusDays(1), "1000", salario, broker, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.categoriaId").value("debe ser una categoría de gastos"))
                .andExpect(jsonPath("$.campos.cuentaId").exists())
                .andExpect(jsonPath("$.campos.fecha").value("no puede ser una fecha futura"));

        mvc.perform(post("/api/gastos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gasto(HOY, "1000", mercado, cdt, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cuentaId").exists());

        mvc.perform(post("/api/gastos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gasto(HOY, "1000", mercado, inactiva, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cuentaId").value("la cuenta está inactiva"));

        // Una cuenta de ahorros solo gasta en su moneda
        mvc.perform(post("/api/gastos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gasto(HOY, "10", mercado, ahorros, ",\"moneda\":\"USD\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.moneda").value("debe ser la moneda de la cuenta (COP)"));

        mvc.perform(post("/api/gastos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gasto(HOY, "10", mercado, ahorros, ",\"moneda\":\"usd\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.moneda").exists());

        mvc.perform(post("/api/gastos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gasto(HOY, "10.123", mercado, ahorros, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.monto").value("máximo 2 decimales"));

        mvc.perform(post("/api/gastos").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"monto\":1000}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.fecha").exists())
                .andExpect(jsonPath("$.campos.categoriaId").exists())
                .andExpect(jsonPath("$.campos.cuentaId").exists());
    }

    @Test
    void alEditarSePuedeConservarUnaCuentaOCategoriaDesactivada() throws Exception {
        String token = registrarUsuario();
        Integer mercado = categoria(token, "Mercado", "GASTO");
        Integer ahorros = cuenta(token, """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":1000}""");
        Integer id = crear(token, "/api/gastos", gasto(HOY, "100", mercado, ahorros, ""));

        mvc.perform(put("/api/cuentas/" + ahorros).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"AHORROS","nombre":"Nómina","saldo":900,"activa":false}"""))
                .andExpect(status().isOk());
        mvc.perform(put("/api/categorias/" + mercado).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Mercado","tipo":"GASTO","activa":false}"""))
                .andExpect(status().isOk());

        actualizar(token, id, gasto(HOY, "200", mercado, ahorros, ""));
        saldoEs(token, ahorros, 800.00);
    }

    @Test
    void filtraPorMesCategoriaYCuentaYCalculaTotales() throws Exception {
        String token = registrarUsuario();
        Integer mercado = categoria(token, "Mercado", "GASTO");
        Integer transporte = categoria(token, "Transporte", "GASTO");
        Integer ahorros = cuenta(token, """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":0}""");
        Integer visa = cuenta(token, VISA);

        LocalDate esteMes = HOY.withDayOfMonth(1);
        LocalDate mesPasado = esteMes.minusMonths(1);
        crear(token, "/api/gastos", gasto(esteMes, "400000", mercado, ahorros, ""));
        crear(token, "/api/gastos", gasto(esteMes, "50000", transporte, ahorros, ""));
        crear(token, "/api/gastos", gasto(esteMes, "30000", transporte, visa, ""));
        crear(token, "/api/gastos", gasto(esteMes, "25.50", transporte, visa, ",\"moneda\":\"USD\""));
        crear(token, "/api/gastos", gasto(mesPasado, "380000", mercado, ahorros, ""));

        String mes = YearMonth.from(HOY).toString();
        mvc.perform(get("/api/gastos?mes=" + mes).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));
        mvc.perform(get("/api/gastos?categoriaId=" + mercado).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].fecha").value(esteMes.toString()));
        mvc.perform(get("/api/gastos?mes=" + mes + "&cuentaId=" + visa).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mvc.perform(get("/api/gastos/totales?mes=" + mes).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].moneda").value("COP"))
                .andExpect(jsonPath("$[0].total").value(480000.00))
                .andExpect(jsonPath("$[0].cantidad").value(3))
                .andExpect(jsonPath("$[0].porCategoria[0].categoriaNombre").value("Mercado"))
                .andExpect(jsonPath("$[0].porCategoria[1].total").value(80000.00))
                .andExpect(jsonPath("$[0].porCategoria[1].cantidad").value(2))
                .andExpect(jsonPath("$[1].moneda").value("USD"))
                .andExpect(jsonPath("$[1].total").value(25.50));
    }

    @Test
    void noSePuedeBorrarUnaCuentaOCategoriaConGastos() throws Exception {
        String token = registrarUsuario();
        Integer mercado = categoria(token, "Mercado", "GASTO");
        Integer ahorros = cuenta(token, """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":1000}""");
        crear(token, "/api/gastos", gasto(HOY, "100", mercado, ahorros, ""));

        mvc.perform(delete("/api/cuentas/" + ahorros).header("Authorization", token))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/categorias/" + mercado).header("Authorization", token))
                .andExpect(status().isConflict());
        saldoEs(token, ahorros, 900.00);
    }

    @Test
    void unUsuarioNoVeNiTocaLosGastosDeOtro() throws Exception {
        String ana = registrarUsuario();
        String beto = registrarUsuario();
        Integer mercadoAna = categoria(ana, "Mercado", "GASTO");
        Integer cuentaAna = cuenta(ana, """
                {"tipo":"AHORROS","nombre":"Ahorros Ana","saldo":10000}""");
        Integer id = crear(ana, "/api/gastos", gasto(HOY, "5000", mercadoAna, cuentaAna, ""));

        Integer mercadoBeto = categoria(beto, "Mercado", "GASTO");
        Integer cuentaBeto = cuenta(beto, """
                {"tipo":"AHORROS","nombre":"Ahorros Beto","saldo":0}""");

        mvc.perform(get("/api/gastos").header("Authorization", beto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/gastos/totales").header("Authorization", beto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/gastos/" + id).header("Authorization", beto))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/gastos/" + id).header("Authorization", beto)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gasto(HOY, "1", mercadoBeto, cuentaBeto, "")))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/gastos/" + id).header("Authorization", beto))
                .andExpect(status().isNotFound());

        // Beto tampoco puede usar la categoría ni la cuenta de Ana
        mvc.perform(post("/api/gastos").header("Authorization", beto)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gasto(HOY, "1", mercadoAna, cuentaAna, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.categoriaId").value("categoría no encontrada"));
        mvc.perform(post("/api/gastos").header("Authorization", beto)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gasto(HOY, "1", mercadoBeto, cuentaAna, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cuentaId").value("cuenta no encontrada"));

        saldoEs(ana, cuentaAna, 5000.00);
        mvc.perform(get("/api/gastos/" + id).header("Authorization", ana))
                .andExpect(status().isOk());
    }
}
