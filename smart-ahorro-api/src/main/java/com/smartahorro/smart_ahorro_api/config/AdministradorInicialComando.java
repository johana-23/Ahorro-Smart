package com.smartahorro.smart_ahorro_api.config;

import com.smartahorro.smart_ahorro_api.SmartAhorroApiApplication;
import com.smartahorro.smart_ahorro_api.exception.AdministracionException;
import com.smartahorro.smart_ahorro_api.service.AdministradorInicialService;
import java.io.Console;
import java.util.Arrays;
import java.util.Set;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.jdbc.core.JdbcTemplate;

/** Entrada explicita; nunca se ejecuta como parte del arranque normal. */
public final class AdministradorInicialComando {
    private static final Set<String> BASES = Set.of("smart_ahorro_ia_rbac_test", "smart_ahorro_ia");
    private AdministradorInicialComando() {}

    public static int ejecutar(String[] args) {
        if (args.length != 2 || !BASES.contains(args[1])) {
            System.err.println("Uso: --crear-administrador <base-local-autorizada>");
            return 2;
        }
        String base = args[1];
        Console consola = System.console();
        if (consola == null) {
            System.err.println("Se requiere una consola interactiva con lectura oculta. Use PowerShell o CMD sin redireccion.");
            return 2;
        }
        String confirmacion = consola.readLine("Base local 127.0.0.1:3306/%s. Escriba CREAR %s: ", base, base);
        if (!("CREAR " + base).equals(confirmacion)) return 2;
        // Usar un destino explicito, nunca el valor por defecto de DB_URL.
        SpringApplication app = new SpringApplication(SmartAhorroApiApplication.class);
        app.setWebApplicationType(WebApplicationType.NONE);
        app.setLogStartupInfo(false);
        char[] clave = null;
        char[] repeticion = null;
        try (var contexto = app.run(
                "--spring.main.web-application-type=none",
                "--spring.datasource.url=jdbc:mysql://127.0.0.1:3306/" + base,
                "--spring.jpa.hibernate.ddl-auto=none",
                "--spring.sql.init.mode=never",
                "--smart-ahorro.recordatorios.programador.habilitado=false",
                "--spring.jpa.show-sql=false",
                "--logging.level.org.hibernate.orm.jdbc.bind=OFF",
                "--logging.level.org.hibernate.SQL=OFF")) {
            String real = contexto.getBean(JdbcTemplate.class).queryForObject("SELECT DATABASE()", String.class);
            if (!base.equals(real)) {
                consola.printf("Destino inesperado; operacion cancelada.%n");
                return 2;
            }
            String nombre = consola.readLine("Nombre de la cuenta administrativa: ");
            String correo = consola.readLine("Correo nuevo (no usado por otro usuario): ");
            clave = consola.readPassword("Contrasena (minimo 12 caracteres): ");
            repeticion = consola.readPassword("Confirme la contrasena: ");
            if (clave == null || repeticion == null || !Arrays.equals(clave, repeticion)) {
                consola.printf("Las contrasenas no coinciden o se cancelo la operacion.%n");
                return 2;
            }
            long id = contexto.getBean(AdministradorInicialService.class).crear(nombre, correo, clave);
            consola.printf("ADMINISTRADOR_INICIAL_CREADO id=%d base=%s%n", id, base);
            return 0;
        } catch (AdministracionException ex) {
            consola.printf("Operacion rechazada: %s - %s%n", ex.codigo(), ex.getMessage());
            return 1;
        } catch (RuntimeException ex) {
            // No imprimir valores de entrada, consultas ni excepciones con datos privados.
            consola.printf("No se pudo completar la operacion. Revise la configuracion local y el estado de la cuenta antes de repetir.%n");
            return 1;
        } finally {
            if (clave != null) Arrays.fill(clave, '\0');
            if (repeticion != null) Arrays.fill(repeticion, '\0');
        }
    }
}
