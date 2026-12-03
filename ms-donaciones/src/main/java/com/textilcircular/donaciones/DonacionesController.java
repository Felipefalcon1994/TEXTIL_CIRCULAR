package com.textilcircular.donaciones;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/donaciones")
@CrossOrigin(origins = "*")
public class DonacionesController {

    private final DonacionesRepository repository;

    public DonacionesController(DonacionesRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<DonacionesModel> listar() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<DonacionesModel> obtenerPorId(@PathVariable Long id) {
        return repository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public DonacionesModel crear(@RequestBody DonacionesModel donacion) {
        return repository.save(donacion);
    }

    @PutMapping("/{id}")
    public ResponseEntity<DonacionesModel> actualizar(@PathVariable Long id, @RequestBody DonacionesModel datos) {
        return repository.findById(id).map(existente -> {
            existente.setNombreContacto(datos.getNombreContacto());
            existente.setTelefono(datos.getTelefono());
            existente.setComuna(datos.getComuna());
            existente.setTipoPrenda(datos.getTipoPrenda());
            existente.setCantidad(datos.getCantidad());
            existente.setEstado(datos.getEstado());
            return ResponseEntity.ok(repository.save(existente));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        if (!repository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        repository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}