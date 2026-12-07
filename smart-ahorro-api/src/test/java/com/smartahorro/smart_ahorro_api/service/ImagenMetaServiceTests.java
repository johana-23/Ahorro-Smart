package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.exception.MovimientoException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import static org.junit.jupiter.api.Assertions.*;

class ImagenMetaServiceTests {
    static byte[] imagen(String formato, int ancho, int alto) throws Exception {
        var salida = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB), formato, salida));
        return salida.toByteArray();
    }

    @Test void admiteJpgPngYWebpReales() throws Exception {
        byte[] webp = Base64.getDecoder().decode("UklGRh4AAABXRUJQVlA4TBEAAAAvAkAAAAfQs5Z0tf+BiOh/AAA=");
        assertEquals("image/jpeg", ImagenMetaService.validar(new MockMultipartFile("imagen", "foto.jpeg", "image/jpeg", imagen("jpeg", 3, 2))).tipoContenido());
        assertEquals("image/png", ImagenMetaService.validar(new MockMultipartFile("imagen", "foto.png", "image/png", imagen("png", 3, 2))).tipoContenido());
        assertEquals("image/webp", ImagenMetaService.validar(new MockMultipartFile("imagen", "foto.webp", "image/webp", webp)).tipoContenido());
    }
    @Test void rechazaContenidoFalsoYExtensionIncompatible() throws Exception {
        assertEquals("IMAGEN_INVALIDA", assertThrows(MovimientoException.class, () -> ImagenMetaService.validar(
                new MockMultipartFile("imagen", "foto.png", "image/png", new byte[]{1,2,3}))).codigo());
        assertThrows(MovimientoException.class, () -> ImagenMetaService.validar(
                new MockMultipartFile("imagen", "foto.jpg", "image/jpeg", imagen("png", 3, 2))));
        assertThrows(MovimientoException.class, () -> ImagenMetaService.validar(
                new MockMultipartFile("imagen", "foto.gif", "image/gif", imagen("gif", 3, 2))));
    }
    @Test void rechazaTamanoYDimensionesExcesivas() throws Exception {
        assertEquals(413, assertThrows(MovimientoException.class, () -> ImagenMetaService.validar(
                new MockMultipartFile("imagen", "foto.png", "image/png", new byte[ImagenMetaService.MAX_BYTES + 1]))).status().value());
        assertThrows(MovimientoException.class, () -> ImagenMetaService.validar(
                new MockMultipartFile("imagen", "foto.png", "image/png", imagen("png", 4097, 1))));
    }
}
