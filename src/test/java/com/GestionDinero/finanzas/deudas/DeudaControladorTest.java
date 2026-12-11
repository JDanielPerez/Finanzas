package com.GestionDinero.finanzas.deudas;

import com.GestionDinero.finanzas.PruebaDeIntegracion;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThan;
import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DeudaControladorTest extends PruebaDeIntegracion {

    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Bogota"));
    private static final String RUTA = "/api/deudas";

    private Integer crear(String token, String ruta, String json) throws Exception {
        String r = enviar(token, ruta, json).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(r, "$.id");
    }

    private ResultActions enviar(String token, String ruta, String json) throws Exception {
        return mvc.perform(post(ruta).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions obtener(String token, String ruta) throws Exception {
        return mvc.perform(get(ruta).header("Authorization", token));
    }

    private Integer categoria(String token, String nombre) throws Exception {
        return crear(token, "/api/categorias", """
                {"nombre":"%s","tipo":"GASTO"}""".formatted(nombre));
    }

    private Integer ahorros(String token, String saldo) throws Exception {
        return crear(token, "/api/cuentas", """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":%s}""".formatted(saldo));
    }

    private static String deuda(String nombre, String saldo, String tasa, String cuota, String extra) {
        return """
                {"tipo":"LIBRE_INVERSION","nombre":"%s","acreedor":"Banco","saldo":%s,"tasaEa":%s,"cuota":%s%s}
                """.formatted(nombre, saldo, tasa, cuota, extra);
    }

    private static BigDecimal interes(String saldo, double tasaEa) {
        double tm = Math.pow(1 + tasaEa / 100, 1.0 / 12) - 1;
        return BigDecimal.valueOf(new BigDecimal(saldo).doubleValue() * tm).setScale(2, RoundingMode.HALF_UP);
    }

    @Test
    void crearConsultarEditarYEliminarConValoresCalculados() throws Exception {
        String token = registrarUsuario();
        Integer id = crear(token, RUTA, deuda(" Carro ", "12000000", "0", "1000000",
                ",\"tipo\":\"VEHICULO\",\"montoInicial\":20000000,\"proximaCuota\":\"%s\"".formatted(HOY.plusDays(3))));

        obtener(token, RUTA + "/" + id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Carro"))
                .andExpect(jsonPath("$.tipo").value("VEHICULO"))
                .andExpect(jsonPath("$.moneda").value("COP"))
                .andExpect(jsonPath("$.estado").value("PROXIMA"))
                .andExpect(jsonPath("$.diasParaPago").value(3))
                .andExpect(jsonPath("$.diaPago").value(HOY.plusDays(3).getDayOfMonth()))
                .andExpect(jsonPath("$.interesMes").value(0.0))
                .andExpect(jsonPath("$.capitalMes").value(1000000.00))
                .andExpect(jsonPath("$.cuotasRestantes").value(12))
                .andExpect(jsonPath("$.fechaFinEstimada").value(HOY.plusDays(3).plusMonths(11).toString()))
                .andExpect(jsonPath("$.interesesRestantes").value(0.0))
                .andExpect(jsonPath("$.progreso").value(40.00))
                .andExpect(jsonPath("$.totalPagado").value(0.0));

        // Con intereses: cuotas restantes con cuota fija y aviso si la cuota no cubre los intereses
        mvc.perform(put(RUTA + "/" + id).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(deuda("Carro", "12000000", "24", "100000", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("SIN_FECHA"))
                .andExpect(jsonPath("$.cuotaInsuficiente").value(true))
                .andExpect(jsonPath("$.cuotasRestantes").doesNotExist())
                .andExpect(jsonPath("$.tasaMensual").value(1.81));

        obtener(token, RUTA).andExpect(jsonPath("$", hasSize(1)));
        // Otro usuario no la ve
        String otro = registrarUsuario();
        obtener(otro, RUTA + "/" + id).andExpect(status().isNotFound());
        obtener(otro, RUTA).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(delete(RUTA + "/" + id).header("Authorization", otro)).andExpect(status().isNotFound());

        mvc.perform(delete(RUTA + "/" + id).header("Authorization", token)).andExpect(status().isNoContent());
        obtener(token, RUTA + "/" + id).andExpect(status().isNotFound());
    }

    @Test
    void validaciones() throws Exception {
        String token = registrarUsuario();
        Integer ingreso = crear(token, "/api/categorias", "{\"nombre\":\"Salario\",\"tipo\":\"INGRESO\"}");
        enviar(token, RUTA, deuda("X", "1000", "10", "100", ",\"cargosMensuales\":100"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cargosMensuales").exists());
        enviar(token, RUTA, deuda("X", "1000", "10", "null", ",\"proximaCuota\":\"%s\"".formatted(HOY)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cuota").exists());
        enviar(token, RUTA, deuda("X", "1000.123", "10", "100", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.saldo").value("máximo 2 decimales"));
        enviar(token, RUTA, deuda("X", "1000", "10", "100", ",\"categoriaId\":" + ingreso))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.categoriaId").value("debe ser una categoría de gastos"));
        // Cuenta ajena
        String otro = registrarUsuario();
        Integer ajena = ahorros(otro, "0");
        enviar(token, RUTA, deuda("X", "1000", "10", "100", ",\"cuentaId\":" + ajena))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cuentaId").value("cuenta no encontrada"));
    }

    @Test
    void pagarCuotaBajaElCapitalCreaElGastoYSePuedeDeshacer() throws Exception {
        String token = registrarUsuario();
        Integer cuotas = categoria(token, "Créditos");
        Integer cuenta = ahorros(token, "5000000");
        // Día 31: la siguiente cuota cae el 28/29 de febrero y vuelve al 31
        Integer id = crear(token, RUTA, deuda("Libre inversión", "10000000", "12.68", "500000",
                ",\"cargosMensuales\":20000,\"proximaCuota\":\"2026-01-31\",\"cuentaId\":%d,\"categoriaId\":%d"
                        .formatted(cuenta, cuotas)));
        obtener(token, RUTA + "/" + id).andExpect(jsonPath("$.estado").value("VENCIDA"));

        BigDecimal intereses = interes("10000000", 12.68);
        BigDecimal capital = new BigDecimal("480000").subtract(intereses);
        BigDecimal saldo = new BigDecimal("10000000").subtract(capital);

        String r = enviar(token, RUTA + "/" + id + "/abonos", """
                {"fecha":"%s","tipo":"CUOTA","monto":500000,"cuentaId":%d}""".formatted(HOY, cuenta))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.abono.cargos").value(20000.00))
                .andExpect(jsonPath("$.abono.intereses").value(intereses.doubleValue()))
                .andExpect(jsonPath("$.abono.capital").value(capital.doubleValue()))
                .andExpect(jsonPath("$.abono.saldoDespues").value(saldo.doubleValue()))
                .andExpect(jsonPath("$.deuda.saldo").value(saldo.doubleValue()))
                .andExpect(jsonPath("$.deuda.proximaCuota").value("2026-02-28"))
                .andExpect(jsonPath("$.deuda.totalPagado").value(500000.00))
                .andReturn().getResponse().getContentAsString();
        Integer gastoId = JsonPath.read(r, "$.abono.gastoId");
        Integer abono1 = JsonPath.read(r, "$.abono.id");

        // El gasto quedó en Gastos, marcado con la deuda, y restó de la cuenta
        obtener(token, "/api/gastos/" + gastoId)
                .andExpect(jsonPath("$.monto").value(500000.00))
                .andExpect(jsonPath("$.descripcion").value("Cuota Libre inversión"))
                .andExpect(jsonPath("$.categoriaNombre").value("Créditos"))
                .andExpect(jsonPath("$.deudaId").value(id));
        obtener(token, "/api/cuentas/" + cuenta).andExpect(jsonPath("$.saldo").value(4500000.00));
        // ...y no se puede editar ni borrar desde Gastos
        mvc.perform(delete("/api/gastos/" + gastoId).header("Authorization", token)).andExpect(status().isConflict());
        mvc.perform(put("/api/gastos/" + gastoId).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fecha":"%s","monto":1,"categoriaId":%d,"cuentaId":%d}""".formatted(HOY, cuotas, cuenta)))
                .andExpect(status().isConflict());

        // Segunda cuota con el reparto del extracto y sin descontar de ninguna cuenta
        String r2 = enviar(token, RUTA + "/" + id + "/abonos", """
                {"fecha":"%s","tipo":"CUOTA","monto":500000,"capital":390000,"intereses":90000,"cargos":20000}""".formatted(HOY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.abono.gastoId").doesNotExist())
                .andExpect(jsonPath("$.deuda.proximaCuota").value("2026-03-31"))
                .andReturn().getResponse().getContentAsString();
        Integer abono2 = JsonPath.read(r2, "$.abono.id");
        obtener(token, "/api/cuentas/" + cuenta).andExpect(jsonPath("$.saldo").value(4500000.00));
        obtener(token, RUTA + "/" + id + "/abonos").andExpect(jsonPath("$", hasSize(2)));

        // Solo se deshace el último
        mvc.perform(delete(RUTA + "/" + id + "/abonos/" + abono1).header("Authorization", token))
                .andExpect(status().isConflict());
        mvc.perform(delete(RUTA + "/" + id + "/abonos/" + abono2).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(saldo.doubleValue()))
                .andExpect(jsonPath("$.proximaCuota").value("2026-02-28"));
        mvc.perform(delete(RUTA + "/" + id + "/abonos/" + abono1).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(10000000.00))
                .andExpect(jsonPath("$.proximaCuota").value("2026-01-31"))
                .andExpect(jsonPath("$.totalPagado").value(0.0));
        // El gasto se eliminó y la cuenta recuperó su saldo
        obtener(token, "/api/gastos/" + gastoId).andExpect(status().isNotFound());
        obtener(token, "/api/cuentas/" + cuenta).andExpect(jsonPath("$.saldo").value(5000000.00));
    }

    @Test
    void abonoACapitalReduciendoCuotaYSaldarLaDeuda() throws Exception {
        String token = registrarUsuario();
        Integer id = crear(token, RUTA, deuda("Préstamo", "1200000", "0", "100000",
                ",\"proximaCuota\":\"%s\"".formatted(HOY.plusDays(10))));
        obtener(token, RUTA + "/" + id).andExpect(jsonPath("$.cuotasRestantes").value(12));

        // Abono de 600.000 reduciendo cuota: mismas 12 cuotas, cuota 50.000; la fecha no cambia
        enviar(token, RUTA + "/" + id + "/abonos", """
                {"fecha":"%s","tipo":"ABONO_CAPITAL","monto":600000,"reducir":"CUOTA"}""".formatted(HOY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.abono.capital").value(600000.00))
                .andExpect(jsonPath("$.deuda.cuota").value(50000.00))
                .andExpect(jsonPath("$.deuda.cuotasRestantes").value(12))
                .andExpect(jsonPath("$.deuda.proximaCuota").value(HOY.plusDays(10).toString()));

        // Más de lo que se debe: error
        enviar(token, RUTA + "/" + id + "/abonos", """
                {"fecha":"%s","tipo":"ABONO_CAPITAL","monto":600000.01}""".formatted(HOY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.monto").exists());
        // Reparto que no suma el monto: error
        enviar(token, RUTA + "/" + id + "/abonos", """
                {"fecha":"%s","tipo":"CUOTA","monto":100,"capital":10,"intereses":10,"cargos":10}""".formatted(HOY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.capital").exists());
        // Fecha futura
        enviar(token, RUTA + "/" + id + "/abonos", """
                {"fecha":"%s","tipo":"CUOTA","monto":100}""".formatted(HOY.plusDays(1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.fecha").exists());

        // Pagar el total la deja saldada y sin próxima cuota
        enviar(token, RUTA + "/" + id + "/abonos", """
                {"fecha":"%s","tipo":"ABONO_CAPITAL","monto":600000}""".formatted(HOY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.deuda.estado").value("SALDADA"))
                .andExpect(jsonPath("$.deuda.proximaCuota").doesNotExist());
        enviar(token, RUTA + "/" + id + "/abonos", """
                {"fecha":"%s","tipo":"CUOTA","monto":1}""".formatted(HOY))
                .andExpect(status().isConflict());
    }

    @Test
    void eliminarLaDeudaConservaLosGastosDeSusPagos() throws Exception {
        String token = registrarUsuario();
        Integer cat = categoria(token, "Créditos");
        Integer cuenta = ahorros(token, "1000000");
        Integer id = crear(token, RUTA, deuda("Celular", "300000", "0", "100000", ",\"categoriaId\":" + cat));
        enviar(token, RUTA + "/" + id + "/abonos", """
                {"fecha":"%s","tipo":"CUOTA","monto":100000,"cuentaId":%d}""".formatted(HOY, cuenta))
                .andExpect(status().isCreated());
        mvc.perform(delete(RUTA + "/" + id).header("Authorization", token)).andExpect(status().isNoContent());
        obtener(token, "/api/gastos")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].deudaId").doesNotExist());
        obtener(token, "/api/cuentas/" + cuenta).andExpect(jsonPath("$.saldo").value(900000.00));
    }

    @Test
    void pagoSinCategoriaPideCategoria() throws Exception {
        String token = registrarUsuario();
        Integer cuenta = ahorros(token, "1000000");
        Integer id = crear(token, RUTA, deuda("Celular", "300000", "0", "100000", ""));
        enviar(token, RUTA + "/" + id + "/abonos", """
                {"fecha":"%s","tipo":"CUOTA","monto":100000,"cuentaId":%d}""".formatted(HOY, cuenta))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.categoriaId").exists());
        // Nada cambió
        obtener(token, RUTA + "/" + id).andExpect(jsonPath("$.saldo").value(300000.00));
        obtener(token, "/api/cuentas/" + cuenta).andExpect(jsonPath("$.saldo").value(1000000.00));
    }

    @Test
    void planDePagoComparaEstrategiasEIncluyeTarjetas() throws Exception {
        String token = registrarUsuario();
        crear(token, RUTA, deuda("Cara", "2000000", "30", "200000", ""));
        crear(token, RUTA, deuda("Pequeña", "500000", "10", "50000", ""));
        crear(token, "/api/cuentas", """
                {"tipo":"TARJETA_CREDITO","nombre":"Visa","saldo":1000000,"tasaEa":25,"cupo":5000000,"diaCorte":10,"diaPago":25}""");
        // Una saldada no entra
        crear(token, RUTA, deuda("Vieja", "0", "10", "50000", ""));

        obtener(token, RUTA + "/plan?pagoMensual=600000")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deudas", hasSize(3)))
                .andExpect(jsonPath("$.saldoTotal").value(3500000.00))
                .andExpect(jsonPath("$.deudas[2].origen").value("TARJETA"))
                .andExpect(jsonPath("$.deudas[2].minimoEstimado").value(true))
                .andExpect(jsonPath("$.estrategias", hasSize(3)))
                .andExpect(jsonPath("$.estrategias[0].estrategia").value("AVALANCHA"))
                .andExpect(jsonPath("$.estrategias[0].cronograma[0].enfoque").value("Cara"))
                .andExpect(jsonPath("$.estrategias[0].cronograma[0].pago").value(600000.00))
                .andExpect(jsonPath("$.estrategias[1].estrategia").value("BOLA_DE_NIEVE"))
                .andExpect(jsonPath("$.estrategias[1].cronograma[0].enfoque").value("Pequeña"))
                .andExpect(jsonPath("$.estrategias[1].orden[0].nombre").value("Pequeña"))
                .andExpect(jsonPath("$.estrategias[2].estrategia").value("SOLO_MINIMOS"))
                .andExpect(jsonPath("$.estrategias[0].meses", lessThan(20)))
                .andExpect(jsonPath("$.avisos", hasSize(1)));

        String r = obtener(token, RUTA + "/plan?pagoMensual=600000").andReturn().getResponse().getContentAsString();
        double avalancha = ((Number) JsonPath.read(r, "$.estrategias[0].totalIntereses")).doubleValue();
        double bola = ((Number) JsonPath.read(r, "$.estrategias[1].totalIntereses")).doubleValue();
        double minimos = ((Number) JsonPath.read(r, "$.estrategias[2].totalIntereses")).doubleValue();
        org.assertj.core.api.Assertions.assertThat(avalancha).isLessThanOrEqualTo(bola).isLessThan(minimos);

        // Sin tarjetas y sin pago: usa la suma de las cuotas
        obtener(token, RUTA + "/plan?incluirTarjetas=false")
                .andExpect(jsonPath("$.deudas", hasSize(2)))
                .andExpect(jsonPath("$.pagoMinimo").value(250000.00))
                .andExpect(jsonPath("$.pagoMensual").value(250000.00))
                .andExpect(jsonPath("$.estrategias[0].meses", greaterThan(5)));

        // Menos que los mínimos: error
        obtener(token, RUTA + "/plan?pagoMensual=1000")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.pagoMensual").exists());
    }

    @Test
    void planSinDeudas() throws Exception {
        String token = registrarUsuario();
        obtener(token, RUTA + "/plan")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deudas", hasSize(0)))
                .andExpect(jsonPath("$.estrategias", hasSize(0)));
    }
}
