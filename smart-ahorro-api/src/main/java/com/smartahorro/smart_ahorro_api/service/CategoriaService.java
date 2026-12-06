package com.smartahorro.smart_ahorro_api.service;
import com.smartahorro.smart_ahorro_api.dto.CategoriaResponse;
import com.smartahorro.smart_ahorro_api.entity.Categoria;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.CategoriaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Set;
@Service
public class CategoriaService {
    private static final Set<String> AUTORIZADAS=Set.of("Arriendo","Servicios públicos","Alimentación","Transporte","Entretenimiento","Salud","Educación","Otros");
    private final CategoriaRepository repo;
    public CategoriaService(CategoriaRepository repo) { this.repo=repo; }
    @Transactional(readOnly=true)
    public List<CategoriaResponse> listar() {
        return repo.findAllByOrderByNombreCategoriaAscIdAsc().stream().filter(c->AUTORIZADAS.contains(c.getNombreCategoria()))
            .map(c->new CategoriaResponse(c.getId(),c.getNombreCategoria(),c.getDescripcion())).toList();
    }
    public void validar(Long id) {
        if(id==null || repo.findById(id).filter(c->AUTORIZADAS.contains(c.getNombreCategoria())).isEmpty())
            throw MovimientoException.invalido("Selecciona una categoría del catálogo.");
    }
    public String nombre(Long id) { return id==null?"Sin clasificar":repo.findById(id).map(Categoria::getNombreCategoria).orElse("Sin clasificar"); }
}
