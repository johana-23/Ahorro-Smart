package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.entity.MetaAhorro;
import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import com.smartahorro.smart_ahorro_api.repository.MetaAhorroRepository;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ImagenMetaService {
    static final int MAX_BYTES = 2 * 1024 * 1024;
    static final int MAX_LADO = 4096;
    static final long MAX_PIXELES = 12_000_000L;
    private static final Logger LOG = LoggerFactory.getLogger(ImagenMetaService.class);
    private final MetaAhorroRepository metas;
    private final MovimientoFinancieroService finanzas;
    private final Path directorio;

    public ImagenMetaService(MetaAhorroRepository metas, MovimientoFinancieroService finanzas,
            @Value("${smart-ahorro.metas.imagenes.directorio:${user.home}/.smart-ahorro/imagenes-metas}") String directorio) {
        this.metas = metas;
        this.finanzas = finanzas;
        this.directorio = Path.of(directorio).toAbsolutePath().normalize();
    }

    public record Imagen(byte[] contenido, String extension, String tipoContenido) {}

    static Imagen validar(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) throw invalida("Selecciona una imagen.");
        if (archivo.getSize() > MAX_BYTES) throw demasiadoGrande();
        byte[] datos;
        try (var entrada = archivo.getInputStream()) {
            datos = entrada.readNBytes(MAX_BYTES + 1);
        } catch (IOException ex) {
            throw invalida("No fue posible leer la imagen.");
        }
        if (datos.length > MAX_BYTES) throw demasiadoGrande();
        String nombre = archivo.getOriginalFilename();
        String extension = nombre == null || !nombre.contains(".") ? "" :
                nombre.substring(nombre.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if ("jpeg".equals(extension)) extension = "jpg";
        if (!extension.equals("jpg") && !extension.equals("png") && !extension.equals("webp")) {
            throw invalida("Solo se permiten imágenes JPG, PNG o WEBP.");
        }
        // No confiar en el MIME ni en el nombre enviados por el navegador.
        try (var entrada = new MemoryCacheImageInputStream(new ByteArrayInputStream(datos))) {
            var lectores = ImageIO.getImageReaders(entrada);
            if (!lectores.hasNext()) throw invalida("El contenido no corresponde a una imagen válida.");
            var lector = lectores.next();
            try {
                String formato = lector.getFormatName().toLowerCase(Locale.ROOT);
                if ("jpeg".equals(formato)) formato = "jpg";
                if (!extension.equals(formato)) throw invalida("El formato real no coincide con la extensión.");
                lector.setInput(entrada, true, true);
                int ancho = lector.getWidth(0), alto = lector.getHeight(0);
                if (ancho < 1 || alto < 1 || ancho > MAX_LADO || alto > MAX_LADO ||
                        (long) ancho * alto > MAX_PIXELES) {
                    throw invalida("La imagen excede las dimensiones permitidas (4096 por lado y 12 megapíxeles).");
                }
                // Decodificar la primera imagen, no solo reconocer su encabezado.
                final boolean[] advertencia = {false};
                lector.addIIOReadWarningListener((origen, aviso) -> advertencia[0] = true);
                var imagen = lector.read(0);
                if (imagen == null || advertencia[0]) throw invalida("La imagen está dañada o incompleta.");
                imagen.flush();
            } finally {
                lector.dispose();
            }
        } catch (MovimientoException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw invalida("La imagen está dañada o su formato no es válido.");
        }
        return new Imagen(datos, extension, mime(extension));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void guardar(long usuario, long id, MultipartFile archivo) {
        finanzas.bloquear(usuario);
        MetaAhorro meta = propia(usuario, id);
        Imagen imagen = validar(archivo);
        String anterior = meta.getImagen();
        String referencia = "meta-" + id + "-" + UUID.randomUUID() + "." + imagen.extension();
        Path destino = directorio.resolve(referencia);
        // CREATE_NEW: una coincidencia de nombre jamás sobreescribe un archivo existente.
        try {
            Files.createDirectories(directorio);
            if (Files.isSymbolicLink(directorio)) throw new IOException("Directorio no permitido");
            Files.createFile(destino);
        } catch (IOException ex) {
            throw falloAlmacenamiento();
        }
        try {
            Files.write(destino, imagen.contenido(), StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCompletion(int estado) {
                    if (estado == STATUS_ROLLED_BACK) borrar(destino);
                    if (estado == STATUS_COMMITTED && gestionada(id, anterior)) borrar(directorio.resolve(anterior));
                    // En estado desconocido conservar ambos archivos para conciliación.
                }
            });
        } catch (IOException | RuntimeException ex) {
            borrar(destino);
            throw falloAlmacenamiento();
        }
        meta.actualizarImagen(referencia);
        metas.saveAndFlush(meta);
    }

    // El mismo bloqueo evita leer una referencia antigua mientras se reemplaza.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Imagen consultar(long usuario, long id) {
        finanzas.bloquear(usuario);
        String referencia = propia(usuario, id).getImagen();
        if (!gestionada(id, referencia)) throw noEncontrada();
        Path archivo = directorio.resolve(referencia);
        if (Files.isSymbolicLink(directorio) || !Files.isRegularFile(archivo, LinkOption.NOFOLLOW_LINKS))
            throw noEncontrada();
        try (var entrada = Files.newInputStream(archivo, LinkOption.NOFOLLOW_LINKS)) {
            byte[] datos = entrada.readNBytes(MAX_BYTES + 1);
            if (datos.length == 0 || datos.length > MAX_BYTES) throw falloAlmacenamiento();
            String extension = referencia.substring(referencia.lastIndexOf('.') + 1);
            return new Imagen(datos, extension, mime(extension));
        } catch (IOException ex) {
            throw falloAlmacenamiento();
        }
    }

    private MetaAhorro propia(long usuario, long id) {
        return metas.findByIdAndUsuarioId(id, usuario).orElseThrow(() ->
                new MovimientoException(HttpStatus.NOT_FOUND, "NOT_FOUND", "La meta no existe."));
    }

    private static boolean gestionada(long id, String referencia) {
        return referencia != null && referencia.matches("meta-" + id + "-[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}\\.(jpg|png|webp)");
    }

    private static String mime(String extension) {
        return switch (extension) {
            case "jpg" -> "image/jpeg";
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> throw invalida("Formato no permitido.");
        };
    }
    private void borrar(Path archivo) {
        try { Files.deleteIfExists(archivo); }
        catch (IOException | RuntimeException ex) { LOG.warn("No se pudo limpiar una imagen de meta; requiere conciliación."); }
    }
    private static MovimientoException invalida(String mensaje) {
        return new MovimientoException(HttpStatus.BAD_REQUEST, "IMAGEN_INVALIDA", mensaje);
    }
    private static MovimientoException demasiadoGrande() {
        return new MovimientoException(HttpStatus.PAYLOAD_TOO_LARGE, "IMAGEN_DEMASIADO_GRANDE", "La imagen no puede superar 2 MB.");
    }
    private static MovimientoException noEncontrada() {
        return new MovimientoException(HttpStatus.NOT_FOUND, "IMAGEN_NO_ENCONTRADA", "La meta no tiene una imagen disponible.");
    }
    private static MovimientoException falloAlmacenamiento() {
        return new MovimientoException(HttpStatus.SERVICE_UNAVAILABLE, "IMAGEN_ALMACENAMIENTO", "No fue posible acceder al almacenamiento de imágenes.");
    }
}
