package com.GestionDinero.finanzas.gastosprogramados;

import com.GestionDinero.finanzas.PruebaDeIntegracion;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GastoProgramadoControladorTest extends PruebaDeIntegracion {

    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Bogota"));
    private static final String RUTA = "/api/gastos-programados";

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

    private Integer ahorros(String token, String saldo) throws Exception {
        return crear(token, "/api/cuentas", """
                {"tipo":"AHORROS","nombre":"Nómina","saldo":%s}""".formatted(saldo));
    }

    private String programado(String nombre, String monto, Integer categoriaId, Integer cuentaId,
                              String frecuencia, LocalDate proxima, String extra) {
        return """
                {"nombre":"%s","monto":%s,"categoriaId":%d,"cuentaId":%d,"frecuencia":"%s","proximaFecha":%s%s}
                """.formatted(nombre, monto, categoriaId, cuentaId, frecuencia,
                proxima == null ? "null" : "\"" + proxima + "\"", extra);
    }

    private ResultActions enviar(String token, String ruta, String json) throws Exception {
        return mvc.perform(post(ruta).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions pagar(String token, Integer id, String json) throws Exception {
        return enviar(token, RUTA + "/" + id + "/pagos", json);
    }

    private ResultActions obtener(String token, String ruta) throws Exception {
        return mvc.perform(get(ruta).header("Authorization", token));
    }

    @Test
    void crearConsultarEditarYEliminar() throws Exception {
        String token = registrarUsuario();
        Integer vivienda = categoria(token, "Vivienda", "GASTO");
        Integer cuenta = ahorros(token, "5000000");

        Integer id = crear(token, RUTA, programado(" Arriendo ", "1500000", vivienda, cuenta, "MENSUAL", HOY.plusDays(3), ""));

        obtener(token, RUTA + "/" + id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Arriendo"))
                .andExpect(jsonPath("$.moneda").value("COP"))
                .andExpect(jsonPath("$.montoEstimado").value(false))
                .andExpect(jsonPath("$.categoriaNombre").value("Vivienda"))
                .andExpect(jsonPath("$.cuentaNombre").value("Nómina"))
                .andExpect(jsonPath("$.cuentaTipo").value("AHORROS"))
                .andExpect(jsonPath("$.diaPago").value(HOY.plusDays(3).getDayOfMonth()))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.estado").value("PROXIMO"))
                .andExpect(jsonPath("$.diasParaPago").value(3))
                .andExpect(jsonPath("$.equivalenteMensual").value(1500000.00));
        // Crear no mueve dinero
        obtener(token, "/api/cuentas/" + cuenta).andExpect(jsonPath("$.saldo").value(5000000.00));

        mvc.perform(put(RUTA + "/" + id).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(programado("Arriendo", "1200000", vivienda, cuenta, "ANUAL", HOY.plusDays(30),
                                ",\"montoEstimado\":true")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("AL_DIA"))
                .andExpect(jsonPath("$.montoEstimado").value(true))
                .andExpect(jsonPath("$.equivalenteMensual").value(100000.00));

        mvc.perform(put(RUTA + "/" + id).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(programado("Arriendo", "1200000", vivienda, cuenta, "ANUAL", HOY.plusDays(30),
                                ",\"activo\":false")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("INACTIVO"));

        obtener(token, RUTA).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(delete(RUTA + "/" + id).header("Authorization", token)).andExpect(status().isNoContent());
        obtener(token, RUTA + "/" + id).andExpect(status().isNotFound());
    }

    @Test
    void registrarPagoCreaElGastoRestaDelSaldoYAvanzaLaFecha() throws Exception {
        String token = registrarUsuario();
        Integer vivienda = categoria(token, "Vivienda", "GASTO");
        Integer cuenta = ahorros(token, "5000000");
        // Día 31: el siguiente pago cae el 28 de febrero y luego vuelve al 31
        Integer id = crear(token, RUTA, programado("Arriendo", "1500000", vivienda, cuenta, "MENSUAL",
                LocalDate.of(2026, 1, 31), ""));
        obtener(token, RUTA + "/" + id)
                .andExpect(jsonPath("$.estado").value("VENCIDO"));

        pagar(token, id, """
                {"fecha":"%s"}""".formatted(HOY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gasto.monto").value(1500000.00))
                .andExpect(jsonPath("$.gasto.moneda").value("COP"))
                .andExpect(jsonPath("$.gasto.descripcion").value("Arriendo"))
                .andExpect(jsonPath("$.gasto.categoriaNombre").value("Vivienda"))
                .andExpect(jsonPath("$.gasto.gastoProgramadoId").value(id))
                .andExpect(jsonPath("$.programado.proximaFecha").value("2026-02-28"));
        obtener(token, "/api/cuentas/" + cuenta).andExpect(jsonPath("$.saldo").value(3500000.00));

        // Monto real distinto (p. ej. servicios) y descripción propia
        pagar(token, id, """
                {"fecha":"%s","monto":1600000.50,"descripcion":"Arriendo + administración"}""".formatted(HOY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gasto.descripcion").value("Arriendo + administración"))
                .andExpect(jsonPath("$.programado.proximaFecha").value("2026-03-31"));
        obtener(token, "/api/cuentas/" + cuenta).andExpect(jsonPath("$.saldo").value(1899999.50));

        // Omitir un periodo: avanza sin gasto
        mvc.perform(post(RUTA + "/" + id + "/omitir").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proximaFecha").value("2026-04-30"));
        obtener(token, "/api/cuentas/" + cuenta).andExpect(jsonPath("$.saldo").value(1899999.50));

        obtener(token, RUTA + "/" + id + "/pagos")
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].gastoProgramadoId").value(id));
        obtener(token, "/api/gastos").andExpect(jsonPath("$", hasSize(2)));

        // Editar sin cambiar la fecha conserva el día 31 de referencia
        mvc.perform(put(RUTA + "/" + id).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(programado("Arriendo", "1500000", vivienda, cuenta, "MENSUAL", LocalDate.of(2026, 4, 30), "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diaPago").value(31));
        mvc.perform(post(RUTA + "/" + id + "/omitir").header("Authorization", token))
                .andExpect(jsonPath("$.proximaFecha").value("2026-05-31"));

        // Al eliminar el programado, los gastos se conservan sin enlace
        mvc.perform(delete(RUTA + "/" + id).header("Authorization", token)).andExpect(status().isNoContent());
        obtener(token, "/api/gastos")
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].gastoProgramadoId").doesNotExist());
    }

    @Test
    void pagoEnDolaresConTarjetaEnPesos() throws Exception {
        String token = registrarUsuario();
        Integer suscripciones = categoria(token, "Suscripciones", "GASTO");
        Integer visa = crear(token, "/api/cuentas", """
                {"tipo":"TARJETA_CREDITO","nombre":"Visa","saldo":0,"cupo":5000000,"diaCorte":10,"diaPago":25}""");
        Integer id = crear(token, RUTA, programado("Streaming", "15.99", suscripciones, visa, "MENSUAL", HOY,
                ",\"moneda\":\"USD\""));

        pagar(token, id, """
                {"fecha":"%s"}""".formatted(HOY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gasto.moneda").value("USD"));
        obtener(token, "/api/cuentas/" + visa)
                .andExpect(jsonPath("$.saldo").value(0.0))
                .andExpect(jsonPath("$.deudaUsd").value(15.99));
    }

    @Test
    void conFechaFinTerminaYNoAceptaMasPagos() throws Exception {
        String token = registrarUsuario();
        Integer cuotas = categoria(token, "Cuotas", "GASTO");
        Integer cuenta = ahorros(token, "1000000");
        Integer id = crear(token, RUTA, programado("Celular", "100000", cuotas, cuenta, "MENSUAL",
                LocalDate.of(2026, 1, 15), ",\"fechaFin\":\"2026-02-15\""));

        pagar(token, id, "{\"fecha\":\"%s\"}".formatted(HOY))
                .andExpect(jsonPath("$.programado.proximaFecha").value("2026-02-15"));
        pagar(token, id, "{\"fecha\":\"%s\"}".formatted(HOY))
                .andExpect(jsonPath("$.programado.proximaFecha").doesNotExist())
                .andExpect(jsonPath("$.programado.estado").value("TERMINADO"));
        pagar(token, id, "{\"fecha\":\"%s\"}".formatted(HOY)).andExpect(status().isConflict());
        mvc.perform(post(RUTA + "/" + id + "/omitir").header("Authorization", token))
                .andExpect(status().isConflict());
        obtener(token, "/api/cuentas/" + cuenta).andExpect(jsonPath("$.saldo").value(800000.00));
    }

    @Test
    void inactivoNoAceptaPagosYElPagoValidaComoUnGasto() throws Exception {
        String token = registrarUsuario();
        Integer hogar = categoria(token, "Hogar", "GASTO");
        Integer cuenta = ahorros(token, "1000000");
        Integer id = crear(token, RUTA, programado("Gimnasio", "90000", hogar, cuenta, "MENSUAL", HOY,
                ",\"activo\":false"));
        pagar(token, id, "{\"fecha\":\"%s\"}".formatted(HOY)).andExpect(status().isConflict());

        Integer otro = crear(token, RUTA, programado("Internet", "120000", hogar, cuenta, "MENSUAL", HOY, ""));
        pagar(token, otro, "{\"fecha\":\"%s\"}".formatted(HOY.plusDays(1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.fecha").exists());
        pagar(token, otro, "{\"fecha\":\"%s\",\"monto\":0}".formatted(HOY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.monto").exists());
        // Nada cambió
        obtener(token, RUTA + "/" + otro).andExpect(jsonPath("$.proximaFecha").value(HOY.toString()));
        obtener(token, "/api/cuentas/" + cuenta).andExpect(jsonPath("$.saldo").value(1000000.00));
    }

    @Test
    void validaciones() throws Exception {
        String token = registrarUsuario();
        Integer hogar = categoria(token, "Hogar", "GASTO");
        Integer salario = categoria(token, "Salario", "INGRESO");
        Integer cuenta = ahorros(token, "1000000");
        Integer cdt = crear(token, "/api/cuentas", """
                {"tipo":"CDT","nombre":"CDT","saldo":1000000,"tasaEa":10,"fechaApertura":"%s","fechaVencimiento":"%s"}"""
                .formatted(HOY.minusMonths(1), HOY.plusMonths(5)));

        enviar(token, RUTA, programado("X", "100", hogar, cdt, "MENSUAL", HOY, ""))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.cuentaId").exists());
        enviar(token, RUTA, programado("X", "100", salario, cuenta, "MENSUAL", HOY, ""))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.categoriaId").exists());
        enviar(token, RUTA, programado("X", "100", hogar, cuenta, "MENSUAL", null, ""))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.proximaFecha").exists());
        enviar(token, RUTA, programado("X", "100", hogar, cuenta, "MENSUAL", HOY, ",\"fechaFin\":\"" + HOY.minusDays(1) + "\""))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.fechaFin").exists());
        enviar(token, RUTA, programado("X", "100", hogar, cuenta, "MENSUAL", HOY, ",\"moneda\":\"USD\""))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.moneda").value("debe ser la moneda de la cuenta (COP)"));
        enviar(token, RUTA, programado("X", "10.123", hogar, cuenta, "MENSUAL", HOY, ""))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.monto").value("máximo 2 decimales"));
        enviar(token, RUTA, programado("", "100", hogar, cuenta, "DIARIO", HOY, ""))
                .andExpect(status().isBadRequest());
        obtener(token, RUTA + "/proximos?dias=400").andExpect(status().isBadRequest());
    }

    @Test
    void proximosIncluyeVencidosYExcluyeInactivosYLejanos() throws Exception {
        String token = registrarUsuario();
        Integer hogar = categoria(token, "Hogar", "GASTO");
        Integer cuenta = ahorros(token, "1000000");
        crear(token, RUTA, programado("Lejano", "100", hogar, cuenta, "ANUAL", HOY.plusDays(60), ""));
        crear(token, RUTA, programado("En diez días", "100", hogar, cuenta, "MENSUAL", HOY.plusDays(10), ""));
        crear(token, RUTA, programado("Pausado", "100", hogar, cuenta, "MENSUAL", HOY.plusDays(5), ",\"activo\":false"));
        crear(token, RUTA, programado("Vencido", "100", hogar, cuenta, "MENSUAL", HOY.minusDays(2), ""));

        obtener(token, RUTA + "/proximos")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nombre").value("Vencido"))
                .andExpect(jsonPath("$[0].diasParaPago").value(-2))
                .andExpect(jsonPath("$[1].nombre").value("En diez días"));
        obtener(token, RUTA + "/proximos?dias=90").andExpect(jsonPath("$", hasSize(3)));
        // Listado: activos por fecha y los inactivos al final
        obtener(token, RUTA)
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].nombre").value("Vencido"))
                .andExpect(jsonPath("$[3].nombre").value("Pausado"));
    }

    @Test
    void cuentaConGastosProgramadosNoSePuedeEliminar() throws Exception {
        String token = registrarUsuario();
        Integer hogar = categoria(token, "Hogar", "GASTO");
        Integer cuenta = ahorros(token, "1000000");
        crear(token, RUTA, programado("Internet", "100", hogar, cuenta, "MENSUAL", HOY, ""));
        mvc.perform(delete("/api/cuentas/" + cuenta).header("Authorization", token))
                .andExpect(status().isConflict());
    }

    @Test
    void unUsuarioNoVeNiTocaLosDeOtro() throws Exception {
        String dueno = registrarUsuario();
        Integer hogar = categoria(dueno, "Hogar", "GASTO");
        Integer cuenta = ahorros(dueno, "1000000");
        Integer id = crear(dueno, RUTA, programado("Internet", "100", hogar, cuenta, "MENSUAL", HOY, ""));

        String intruso = registrarUsuario();
        Integer suHogar = categoria(intruso, "Hogar", "GASTO");
        Integer suCuenta = ahorros(intruso, "1000");
        obtener(intruso, RUTA + "/" + id).andExpect(status().isNotFound());
        obtener(intruso, RUTA + "/" + id + "/pagos").andExpect(status().isNotFound());
        obtener(intruso, RUTA).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(put(RUTA + "/" + id).header("Authorization", intruso).contentType(MediaType.APPLICATION_JSON)
                        .content(programado("Mío", "100", suHogar, suCuenta, "MENSUAL", HOY, "")))
                .andExpect(status().isNotFound());
        pagar(intruso, id, "{\"fecha\":\"%s\"}".formatted(HOY)).andExpect(status().isNotFound());
        mvc.perform(post(RUTA + "/" + id + "/omitir").header("Authorization", intruso)).andExpect(status().isNotFound());
        mvc.perform(delete(RUTA + "/" + id).header("Authorization", intruso)).andExpect(status().isNotFound());
        // Con la cuenta o categoría de otro usuario: campo inválido
        enviar(intruso, RUTA, programado("X", "100", hogar, suCuenta, "MENSUAL", HOY, ""))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.categoriaId").exists());
        // Pagar con una cuenta ajena tampoco
        pagar(dueno, id, "{\"fecha\":\"%s\",\"cuentaId\":%d}".formatted(HOY, suCuenta))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.cuentaId").exists());

        obtener(dueno, RUTA + "/" + id).andExpect(status().isOk());
    }
}
