package com.GestionDinero.finanzas.transferencias;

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

class TransferenciaControladorTest extends PruebaDeIntegracion {

    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Bogota"));
    private static final String RUTA = "/api/transferencias";

    private Integer crear(String token, String ruta, String json) throws Exception {
        String r = enviar(token, ruta, json).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(r, "$.id");
    }

    private ResultActions enviar(String token, String ruta, String json) throws Exception {
        return mvc.perform(post(ruta).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions actualizar(String token, Integer id, String json) throws Exception {
        return mvc.perform(put(RUTA + "/" + id).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions obtener(String token, String ruta) throws Exception {
        return mvc.perform(get(ruta).header("Authorization", token));
    }

    private Integer cuenta(String token, String tipo, String nombre, String saldo) throws Exception {
        return crear(token, "/api/cuentas", """
                {"tipo":"%s","nombre":"%s","saldo":%s}""".formatted(tipo, nombre, saldo));
    }

    private Integer tarjeta(String token, String deudaCop, String deudaUsd) throws Exception {
        return crear(token, "/api/cuentas", """
                {"tipo":"TARJETA_CREDITO","nombre":"Visa","saldo":%s,"deudaUsd":%s,"cupo":10000000,"diaCorte":15,"diaPago":30}
                """.formatted(deudaCop, deudaUsd));
    }

    private static String transferencia(Integer origen, String monto, String destino) {
        return """
                {"fecha":"%s","cuentaOrigenId":%d,"monto":%s%s}""".formatted(HOY, origen, monto, destino);
    }

    private void saldo(String token, Integer cuenta, double saldo) throws Exception {
        obtener(token, "/api/cuentas/" + cuenta).andExpect(jsonPath("$.saldo").value(saldo));
    }

    @Test
    void entreCuentasMueveSaldosSinCrearIngresosNiGastos() throws Exception {
        String token = registrarUsuario();
        Integer ahorros = cuenta(token, "AHORROS", "Nómina", "3000000");
        Integer fidu = cuenta(token, "FIDUCUENTA", "Fiducuenta", "100000");
        Integer otra = cuenta(token, "BROKER", "Broker", "0");

        Integer id = crear(token, RUTA, transferencia(ahorros, "1000000",
                ",\"cuentaDestinoId\":%d,\"descripcion\":\" Ahorro del mes \"".formatted(fidu)));
        saldo(token, ahorros, 2000000.00);
        saldo(token, fidu, 1100000.00);

        obtener(token, RUTA + "/" + id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cuentaOrigenNombre").value("Nómina"))
                .andExpect(jsonPath("$.cuentaDestinoNombre").value("Fiducuenta"))
                .andExpect(jsonPath("$.cuentaDestinoTipo").value("FIDUCUENTA"))
                .andExpect(jsonPath("$.moneda").value("COP"))
                .andExpect(jsonPath("$.monedaDestino").value("COP"))
                .andExpect(jsonPath("$.montoDestino").value(1000000.00))
                .andExpect(jsonPath("$.trm").doesNotExist())
                .andExpect(jsonPath("$.descripcion").value("Ahorro del mes"));

        // Aparece en el historial de las dos cuentas, no en el de otra, y no crea ingresos ni gastos
        obtener(token, RUTA + "?cuentaId=" + ahorros).andExpect(jsonPath("$", hasSize(1)));
        obtener(token, RUTA + "?cuentaId=" + fidu).andExpect(jsonPath("$", hasSize(1)));
        obtener(token, RUTA + "?cuentaId=" + otra).andExpect(jsonPath("$", hasSize(0)));
        obtener(token, RUTA + "?mes=" + HOY.toString().substring(0, 7)).andExpect(jsonPath("$", hasSize(1)));
        obtener(token, RUTA + "?mes=" + HOY.minusMonths(1).toString().substring(0, 7)).andExpect(jsonPath("$", hasSize(0)));
        obtener(token, "/api/gastos?cuentaId=" + ahorros).andExpect(jsonPath("$", hasSize(0)));
        obtener(token, "/api/ingresos?cuentaId=" + fidu).andExpect(jsonPath("$", hasSize(0)));

        // Editar: revierte lo anterior y aplica lo nuevo (otro destino y otro monto)
        actualizar(token, id, transferencia(ahorros, "500000", ",\"cuentaDestinoId\":" + otra))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cuentaDestinoNombre").value("Broker"));
        saldo(token, ahorros, 2500000.00);
        saldo(token, fidu, 100000.00);
        saldo(token, otra, 500000.00);

        // Otro usuario no la ve ni la toca
        String ajeno = registrarUsuario();
        obtener(ajeno, RUTA + "/" + id).andExpect(status().isNotFound());
        obtener(ajeno, RUTA).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(delete(RUTA + "/" + id).header("Authorization", ajeno)).andExpect(status().isNotFound());

        // No se puede borrar una cuenta con transferencias
        mvc.perform(delete("/api/cuentas/" + otra).header("Authorization", token)).andExpect(status().isConflict());

        // Eliminar revierte el efecto
        mvc.perform(delete(RUTA + "/" + id).header("Authorization", token)).andExpect(status().isNoContent());
        saldo(token, ahorros, 3000000.00);
        saldo(token, otra, 0.0);
        obtener(token, RUTA).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void pagoDeTarjetaEnPesosYEnDolares() throws Exception {
        String token = registrarUsuario();
        Integer ahorros = cuenta(token, "AHORROS", "Nómina", "2000000");
        Integer visa = tarjeta(token, "1000000", "200");

        // En pesos: baja la deuda en pesos
        crear(token, RUTA, transferencia(ahorros, "500000", ",\"cuentaDestinoId\":" + visa));
        obtener(token, "/api/cuentas/" + visa)
                .andExpect(jsonPath("$.saldo").value(500000.00))
                .andExpect(jsonPath("$.deudaUsd").value(200.00));
        saldo(token, ahorros, 1500000.00);

        // En dólares sin decir cuánto llega en USD
        enviar(token, RUTA, transferencia(ahorros, "400000", ",\"cuentaDestinoId\":%d,\"monedaDestino\":\"USD\"".formatted(visa)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.montoDestino").value("indica cuánto llega en USD"));
        // Moneda que la tarjeta no maneja
        enviar(token, RUTA, transferencia(ahorros, "400000", ",\"cuentaDestinoId\":%d,\"monedaDestino\":\"EUR\"".formatted(visa)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.monedaDestino").value("la tarjeta tiene deuda en COP o USD"));

        // 100 USD pagados con 400.000 COP: TRM 4.000
        Integer usd = crear(token, RUTA, transferencia(ahorros, "400000",
                ",\"cuentaDestinoId\":%d,\"monedaDestino\":\"USD\",\"montoDestino\":100".formatted(visa)));
        obtener(token, RUTA + "/" + usd)
                .andExpect(jsonPath("$.monedaDestino").value("USD"))
                .andExpect(jsonPath("$.montoDestino").value(100.00))
                .andExpect(jsonPath("$.trm").value(4000.00));
        obtener(token, "/api/cuentas/" + visa)
                .andExpect(jsonPath("$.saldo").value(500000.00))
                .andExpect(jsonPath("$.deudaUsd").value(100.00));
        saldo(token, ahorros, 1100000.00);

        // Pagar el resto de los dólares deja la deuda en USD en cero (sin deuda en dólares)
        Integer resto = crear(token, RUTA, transferencia(ahorros, "410000",
                ",\"cuentaDestinoId\":%d,\"monedaDestino\":\"USD\",\"montoDestino\":100".formatted(visa)));
        obtener(token, "/api/cuentas/" + visa).andExpect(jsonPath("$.deudaUsd").doesNotExist());
        mvc.perform(delete(RUTA + "/" + resto).header("Authorization", token)).andExpect(status().isNoContent());
        obtener(token, "/api/cuentas/" + visa).andExpect(jsonPath("$.deudaUsd").value(100.00));

        // Mismas monedas: el monto destino debe coincidir
        enviar(token, RUTA, transferencia(ahorros, "1000", ",\"cuentaDestinoId\":%d,\"montoDestino\":999".formatted(visa)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.montoDestino").value("en la misma moneda debe ser igual al monto"));

        // Nada de esto es un gasto
        obtener(token, "/api/gastos").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void pagoDeCuotaDeUnPrestamo() throws Exception {
        String token = registrarUsuario();
        Integer ahorros = cuenta(token, "AHORROS", "Nómina", "1000000");
        Integer deuda = crear(token, "/api/deudas", """
                {"tipo":"PERSONAL","nombre":"Préstamo","saldo":1000000,"tasaEa":0,"cuota":100000,"proximaCuota":"%s"}
                """.formatted(HOY));

        Integer id = crear(token, RUTA, transferencia(ahorros, "100000", ",\"deudaId\":" + deuda));
        obtener(token, RUTA + "/" + id)
                .andExpect(jsonPath("$.deudaNombre").value("Préstamo"))
                .andExpect(jsonPath("$.tipoAbono").value("CUOTA"))
                .andExpect(jsonPath("$.cuentaDestinoId").doesNotExist());
        saldo(token, ahorros, 900000.00);
        obtener(token, "/api/deudas/" + deuda)
                .andExpect(jsonPath("$.saldo").value(900000.00))
                .andExpect(jsonPath("$.proximaCuota").value(HOY.plusMonths(1).toString()))
                .andExpect(jsonPath("$.totalPagado").value(100000.00));
        String abonos = obtener(token, "/api/deudas/" + deuda + "/abonos")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].transferenciaId").value(id))
                .andExpect(jsonPath("$[0].gastoId").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        Integer abono = JsonPath.read(abonos, "$[0].id");
        // No crea gasto, y el pago no se deshace desde Deudas
        obtener(token, "/api/gastos").andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(delete("/api/deudas/" + deuda + "/abonos/" + abono).header("Authorization", token))
                .andExpect(status().isConflict());

        // Editar a abono a capital por más plata
        actualizar(token, id, transferencia(ahorros, "300000", ",\"deudaId\":%d,\"tipoAbono\":\"ABONO_CAPITAL\"".formatted(deuda)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoAbono").value("ABONO_CAPITAL"));
        saldo(token, ahorros, 700000.00);
        obtener(token, "/api/deudas/" + deuda)
                .andExpect(jsonPath("$.saldo").value(700000.00))
                .andExpect(jsonPath("$.proximaCuota").value(HOY.toString()));
        obtener(token, "/api/deudas/" + deuda + "/abonos").andExpect(jsonPath("$", hasSize(1)));

        // Si después hay otro pago, la transferencia ya no se puede cambiar
        enviar(token, "/api/deudas/" + deuda + "/abonos", """
                {"fecha":"%s","tipo":"ABONO_CAPITAL","monto":1000}""".formatted(HOY)).andExpect(status().isCreated());
        mvc.perform(delete(RUTA + "/" + id).header("Authorization", token)).andExpect(status().isConflict());
        saldo(token, ahorros, 700000.00);
        String ultimo = obtener(token, "/api/deudas/" + deuda + "/abonos").andReturn().getResponse().getContentAsString();
        mvc.perform(delete("/api/deudas/" + deuda + "/abonos/" + JsonPath.read(ultimo, "$[0].id")).header("Authorization", token))
                .andExpect(status().isOk());

        // Eliminar la transferencia devuelve la plata y deshace el pago
        mvc.perform(delete(RUTA + "/" + id).header("Authorization", token)).andExpect(status().isNoContent());
        saldo(token, ahorros, 1000000.00);
        obtener(token, "/api/deudas/" + deuda)
                .andExpect(jsonPath("$.saldo").value(1000000.00))
                .andExpect(jsonPath("$.totalPagado").value(0.0));

        // Si se borra la deuda, la transferencia se conserva sin destino
        Integer otra = crear(token, RUTA, transferencia(ahorros, "100000", ",\"deudaId\":" + deuda));
        mvc.perform(delete("/api/deudas/" + deuda).header("Authorization", token)).andExpect(status().isNoContent());
        obtener(token, RUTA + "/" + otra)
                .andExpect(jsonPath("$.deudaId").doesNotExist())
                .andExpect(jsonPath("$.cuentaOrigenNombre").value("Nómina"));
        mvc.perform(delete(RUTA + "/" + otra).header("Authorization", token)).andExpect(status().isNoContent());
        saldo(token, ahorros, 1000000.00);
    }

    @Test
    void validaciones() throws Exception {
        String token = registrarUsuario();
        Integer ahorros = cuenta(token, "AHORROS", "Nómina", "1000000");
        Integer fidu = cuenta(token, "FIDUCUENTA", "Fiducuenta", "0");
        Integer deuda = crear(token, "/api/deudas", """
                {"tipo":"PERSONAL","nombre":"Préstamo","saldo":1000,"tasaEa":0,"cuota":null}""");

        enviar(token, RUTA, transferencia(ahorros, "1000", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cuentaDestinoId").value("elige la cuenta o la deuda a la que va el dinero"));
        enviar(token, RUTA, transferencia(ahorros, "1000", ",\"cuentaDestinoId\":" + ahorros))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cuentaDestinoId").value("debe ser distinta de la cuenta origen"));
        enviar(token, RUTA, transferencia(ahorros, "1000", ",\"cuentaDestinoId\":%d,\"deudaId\":%d".formatted(fidu, deuda)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.deudaId").value("elige una cuenta o una deuda, no las dos"));
        enviar(token, RUTA, transferencia(ahorros, "1000", ",\"cuentaDestinoId\":%d,\"tipoAbono\":\"CUOTA\"".formatted(fidu)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.tipoAbono").exists());
        enviar(token, RUTA, transferencia(ahorros, "10.123", ",\"cuentaDestinoId\":" + fidu))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.monto").value("máximo 2 decimales"));
        enviar(token, RUTA, """
                {"fecha":"%s","cuentaOrigenId":%d,"monto":1000,"cuentaDestinoId":%d}""".formatted(HOY.plusDays(1), ahorros, fidu))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.fecha").value("no puede ser una fecha futura"));
        // Más de lo que se debe
        enviar(token, RUTA, transferencia(ahorros, "2000", ",\"deudaId\":" + deuda))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.monto").exists());
        // Cuenta ajena
        String otro = registrarUsuario();
        Integer ajena = cuenta(otro, "AHORROS", "Ajena", "0");
        enviar(token, RUTA, transferencia(ahorros, "1000", ",\"cuentaDestinoId\":" + ajena))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cuentaDestinoId").value("cuenta no encontrada"));
        enviar(token, RUTA, transferencia(ajena, "1000", ",\"cuentaDestinoId\":" + fidu))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cuentaOrigenId").value("cuenta no encontrada"));
        // Nada cambió
        saldo(token, ahorros, 1000000.00);
        saldo(token, fidu, 0.0);
    }
}
