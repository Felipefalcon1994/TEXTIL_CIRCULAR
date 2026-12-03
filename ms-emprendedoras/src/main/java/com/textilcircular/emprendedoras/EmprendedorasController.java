package com.textilcircular.emprendedoras;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/emprendedoras")
@CrossOrigin(origins = "*")
public class EmprendedorasController {

    private final EmprendedorasRepository repository;

    public EmprendedorasController(EmprendedorasRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<EmprendedorasModel> listar() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<EmprendedorasModel> obtenerPorId(@PathVariable Long id) {
        return repository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public EmprendedorasModel crear(@RequestBody EmprendedorasModel emprendedora) {
        return repository.save(emprendedora);
    }

    @PutMapping("/{id}")
    public ResponseEntity<EmprendedorasModel> actualizar(@PathVariable Long id, @RequestBody EmprendedorasModel datos) {
        return repository.findById(id).map(existente -> {
            existente.setNombre(datos.getNombre());
            existente.setNombreComercial(datos.getNombreComercial());
            existente.setCategoria(datos.getCategoria());
            existente.setRegion(datos.getRegion());
            existente.setComuna(datos.getComuna());
            existente.setTelefono(datos.getTelefono());
            existente.setEmail(datos.getEmail());
            existente.setDescripcion(datos.getDescripcion());
            if (datos.getFotoBase64() != null) {
                existente.setFotoBase64(datos.getFotoBase64());
            }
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