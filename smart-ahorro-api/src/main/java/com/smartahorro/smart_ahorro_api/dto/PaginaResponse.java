package com.smartahorro.smart_ahorro_api.dto;
import java.util.List;
import org.springframework.data.domain.Page;
public record PaginaResponse<T>(long usuarioId, List<T> contenido, int pagina, int tamano,
        long totalElementos, int totalPaginas) {
    public static <T> PaginaResponse<T> desde(long usuarioId, Page<T> p) {
        return new PaginaResponse<>(usuarioId, p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
    }
}
