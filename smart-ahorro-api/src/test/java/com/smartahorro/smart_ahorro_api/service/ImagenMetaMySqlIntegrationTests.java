package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.MetaAhorroRequest;
import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class ImagenMetaMySqlIntegrationTests {
    private static final Path DIR = temporal();
    private static Path temporal() {
        try { return Files.createTempDirectory("smart-ahorro-imagenes-test-"); }
        catch (IOException e) { throw new IllegalStateException(e); }
    }
    @DynamicPropertySource static void propiedades(DynamicPropertyRegistry registro) {
        registro.add("smart-ahorro.metas.imagenes.directorio", DIR::toString);
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registro;
    @Autowired AuthSessionService sesiones;
    @Autowired MetaAhorroService metas;
    @Autowired ImagenMetaService imagenes;
    @Autowired PlatformTransactionManager transacciones;
    @Autowired WebApplicationContext contexto;
    MockMvc mvc;
    record Cuenta(long id, String token) {}

    @BeforeEach void preparar() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }
    private Cuenta cuenta() {
        String email = "imagen-" + UUID.randomUUID() + "@example.invalid";
        long id = registro.register(new RegisterRequest("Usuario Imagen", email, "ClavePrueba123"));
        return new Cuenta(id, sesiones.login(email, "ClavePrueba123").accessToken());
    }
    private long meta(Cuenta c) {
        return metas.registrar(c.id(), new MetaAhorroRequest("Viaje", "100", 6, "0", UUID.randomUUID().toString())).movimientoId();
    }
    private String referencia(long id) {
        return jdbc.queryForObject("SELECT imagen FROM meta_ahorro WHERE idmeta_ahorro=?", String.class, id);
    }
    private MockMultipartFile archivo(byte[] contenido) {
        return new MockMultipartFile("imagen", "foto.png", "image/png", contenido);
    }
    @Test void cargaConsultaPropiedadYReemplazo() throws Exception {
        var c = cuenta(); var ajena = cuenta(); long id = meta(c);
        String url = "/api/v1/metas/" + id + "/imagen";
        byte[] datos = ImagenMetaServiceTests.imagen("png", 3, 2);
        try {
            mvc.perform(get(url).header("Authorization", "Bearer " + c.token())).andExpect(status().isNotFound());
            mvc.perform(multipart(url).file(archivo(datos))).andExpect(status().isUnauthorized());
            mvc.perform(multipart(url).file(archivo(datos)).header("Authorization", "Bearer " + ajena.token())).andExpect(status().isNotFound());
            mvc.perform(multipart(url).file(archivo(datos)).header("Authorization", "Bearer " + c.token())).andExpect(status().isNoContent());
            String original = referencia(id);
            assertTrue(Files.exists(DIR.resolve(original)));
            assertTrue(metas.consultar(c.id(), id).tieneImagen());
            mvc.perform(get(url).header("Authorization", "Bearer " + ajena.token()).accept("image/png")).andExpect(status().isNotFound());
            mvc.perform(get(url).header("Authorization", "Bearer " + c.token()).accept("image/png"))
                    .andExpect(status().isOk()).andExpect(content().contentType("image/png"))
                    .andExpect(header().string("Cache-Control", "private, no-store"))
                    .andExpect(content().bytes(datos));
            mvc.perform(multipart(url).file(archivo(new byte[]{1,2})).header("Authorization", "Bearer " + c.token())).andExpect(status().isBadRequest());
            assertEquals(original, referencia(id));
            mvc.perform(multipart(url).file(archivo(ImagenMetaServiceTests.imagen("png", 4, 2))).header("Authorization", "Bearer " + c.token())).andExpect(status().isNoContent());
            assertNotEquals(original, referencia(id));
            assertFalse(Files.exists(DIR.resolve(original)));
        } finally {
            // Limpiar únicamente la referencia de la meta sintética de esta prueba.
            jdbc.update("UPDATE meta_ahorro SET imagen=NULL WHERE idmeta_ahorro=? AND usuario_idusuario=?", id, c.id());
        }
    }
    @Test void rollbackConservaArchivoAnterior() throws Exception {
        var c = cuenta(); long id = meta(c);
        byte[] datos = ImagenMetaServiceTests.imagen("png", 2, 2);
        try {
            imagenes.guardar(c.id(), id, archivo(datos));
            String original = referencia(id);
            final String[] nueva = {null};
            new TransactionTemplate(transacciones).executeWithoutResult(estado -> {
                imagenes.guardar(c.id(), id, archivo(datos));
                nueva[0] = referencia(id);
                assertNotEquals(original, nueva[0]);
                estado.setRollbackOnly();
            });
            assertEquals(original, referencia(id));
            assertTrue(Files.exists(DIR.resolve(original)));
            assertFalse(Files.exists(DIR.resolve(nueva[0])));
        } finally {
            jdbc.update("UPDATE meta_ahorro SET imagen=NULL WHERE idmeta_ahorro=? AND usuario_idusuario=?", id, c.id());
        }
    }
    @AfterAll static void limpiar() throws IOException {
        try (var archivos = Files.list(DIR)) {
            for (Path archivo : archivos.toList()) Files.deleteIfExists(archivo);
        }
        Files.deleteIfExists(DIR);
    }
}
