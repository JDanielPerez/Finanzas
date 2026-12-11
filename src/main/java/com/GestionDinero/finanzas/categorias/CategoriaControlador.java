package com.GestionDinero.finanzas.categorias;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Categorías")
@RestController
@RequestMapping("/api/categorias")
@RequiredArgsConstructor
public class CategoriaControlador {

    private final ServicioCategorias servicio;

    @Operation(summary = "Listar mis categorías (opcionalmente por tipo)")
    @GetMapping
    public List<CategoriaRespuesta> listar(@RequestParam(required = false) TipoCategoria tipo) {
        return servicio.listar(tipo);
    }

    @GetMapping("/{id}")
    public CategoriaRespuesta obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoriaRespuesta crear(@Valid @RequestBody SolicitudCategoria solicitud) {
        return servicio.crear(solicitud);
    }

    @PutMapping("/{id}")
    public CategoriaRespuesta actualizar(@PathVariable Long id, @Valid @RequestBody SolicitudCategoria solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        servicio.eliminar(id);
    }
}
