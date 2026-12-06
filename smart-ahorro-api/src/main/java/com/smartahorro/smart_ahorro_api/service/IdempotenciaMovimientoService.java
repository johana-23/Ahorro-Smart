package com.smartahorro.smart_ahorro_api.service;
import com.smartahorro.smart_ahorro_api.dto.MovimientoConfirmacionResponse;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.SolicitudMovimientoRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;
@Service
public class IdempotenciaMovimientoService {
    private final SolicitudMovimientoRepository repo;
    public IdempotenciaMovimientoService(SolicitudMovimientoRepository repo) { this.repo=repo; }
    public String clave(String clave) {
        if(clave==null || !clave.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) throw MovimientoException.invalido("Clave de solicitud inválida.");
        return clave.toLowerCase(Locale.ROOT);
    }
    public String hash(Object... campos) {
        // Codificación inequívoca de campos ya normalizados, sin almacenar el cuerpo.
        StringBuilder s=new StringBuilder();
        for(Object campo:campos) { String v=campo.toString(); s.append(v.length()).append(':').append(v); }
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.toString().getBytes(StandardCharsets.UTF_8))); }
        catch(NoSuchAlgorithmException ex) { throw new IllegalStateException("SHA-256 no disponible",ex); }
    }
    public Optional<MovimientoConfirmacionResponse> repetida(long usuario,String clave,String tipo,String hash) {
        return repo.buscar(usuario,clave).map(s -> {
            if(!s.tipo().equals(tipo) || !s.hash().equals(hash)) throw MovimientoException.conflicto("IDEMPOTENCIA_CONFLICTO","La clave ya corresponde a otra solicitud.");
            return new MovimientoConfirmacionResponse(usuario,s.movimientoId(),tipo,true,true);
        });
    }
    public MovimientoConfirmacionResponse confirmar(long usuario,String clave,String tipo,String hash,long id,LocalDateTime ahora) {
        repo.confirmar(usuario,clave,tipo,hash,id,ahora);
        return new MovimientoConfirmacionResponse(usuario,id,tipo,true,false);
    }
}
