package com.smartahorro.smart_ahorro_api.service;
import com.smartahorro.smart_ahorro_api.dto.CategoriaResponse;
import com.smartahorro.smart_ahorro_api.entity.Categoria;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.CategoriaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
@Service
public class CategoriaService {
    private final CategoriaRepository repo;
    public CategoriaService(CategoriaRepository repo) { this.repo=repo; }
    @Transactional(readOnly=true)
    public List<CategoriaResponse> listar() {
        return repo.findAllByActivaTrueOrderByNombreCategoriaAscIdAsc().stream()
            .map(c->new CategoriaResponse(c.getId(),c.getNombreCategoria(),c.getDescripcion())).toList();
    }
    // Mantener el bloqueo compartido hasta confirmar la escritura del gasto.
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void validar(Long id) {
        if(id==null || repo.findByIdForShare(id).filter(Categoria::isActiva).isEmpty())
            throw MovimientoException.invalido("Selecciona una categoría activa del catálogo.");
    }
    public String nombre(Long id) { return id==null?"Sin clasificar":repo.findById(id).map(Categoria::getNombreCategoria).orElse("Sin clasificar"); }
}
