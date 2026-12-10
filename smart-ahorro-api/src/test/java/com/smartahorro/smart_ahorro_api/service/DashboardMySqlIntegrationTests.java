package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.RegisterRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.smartahorro.smart_ahorro_api.dto.AnalisisFinancieroResponse.EstadoDatos;
import com.smartahorro.smart_ahorro_api.dto.CapacidadAhorroResponse.Estado;
import com.smartahorro.smart_ahorro_api.dto.RecomendacionesFinancierasResponse.Codigo;
import com.smartahorro.smart_ahorro_api.dto.RecomendacionesFinancierasResponse.Fuente;
import com.smartahorro.smart_ahorro_api.dto.RecomendacionesFinancierasResponse.Prioridad;
import java.time.ZoneId;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/** Únicamente sobre smart_ahorro_ia_rbac_test con el esquema completo. Fixtures revertidos al finalizar. */
@SpringBootTest
@Transactional
class DashboardMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistrationService registration;
    @Autowired DashboardService dashboard;
    @Autowired AnalisisFinancieroService analisis;
    @Autowired ResumenFinancieroService resumenFinanciero;

    private long usuario(String nombre) {
        return registration.register(new RegisterRequest(nombre, "dashboard-"+UUID.randomUUID()+"@example.invalid", "ClavePrueba123"));
    }
    @Test void consultaRealAisladaYSinEscrituras() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class), "No se permiten fixtures fuera de la base de pruebas");
        long id=usuario("Usuario Dashboard"), otro=usuario("Otro usuario");
        LocalDate hoy=LocalDate.now(ZoneId.of("America/Bogota")), corte=hoy.minusDays(10);
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia) VALUES (?,?,?)",id,new BigDecimal("500000.00"),corte);
        jdbc.update("INSERT INTO perfil(usuario_idusuario,ingresos_aproximados,gastos_mensuales) VALUES (?,?,?)",id,2000000,1200000);
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,descripcion) VALUES (?,?,?,?)",id,300000,hoy,"Ingreso válido");
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,descripcion) VALUES (?,?,?,?)",id,900000,corte.minusDays(1),"Anterior al corte");
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,descripcion) VALUES (?,?,?,?)",id,999999,hoy.plusDays(1),"Futuro");
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,descripcion) VALUES (?,?,?,?)",otro,999999,hoy,"De otro usuario");
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,tipo_gasto) VALUES (?,?,?,?)",id,100000,hoy,"fijo");
        jdbc.update("INSERT INTO meta_ahorro(usuario_idusuario,nombre_meta,monto_actual,monto_objetivo,fecha_inicio,plazo_meses,estado_meta) VALUES (?,?,?,?,?,?,?)",id,"Meta propia",250000,1000000,corte,6,"en_progreso");
        long meta=jdbc.queryForObject("SELECT idmeta_ahorro FROM meta_ahorro WHERE usuario_idusuario=?",Long.class,id);
        jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,monto,fecha_aporte,tipo_aporte) VALUES (?,?,?,?)",meta,100000,corte.plusDays(1).atStartOfDay(),"saldo_inicial");
        jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,monto,fecha_aporte,tipo_aporte) VALUES (?,?,?,?)",meta,200000,hoy.minusDays(1).atStartOfDay(),"normal");
        long aporte=jdbc.queryForObject("SELECT idaporte FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=? AND tipo_aporte='normal'",Long.class,meta);
        jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,monto,fecha_aporte,tipo_aporte,aporte_origen_idaporte) VALUES (?,?,?,?,?)",meta,50000,hoy.atStartOfDay(),"reversion_aporte",aporte);
        var respuesta=dashboard.obtenerDashboard(id);
        assertEquals("Usuario Dashboard", respuesta.getNombreUsuario());
        assertEquals(0,new BigDecimal("550000").compareTo(respuesta.getPerfil().getSaldoActual()));
        assertEquals(0,new BigDecimal("800000").compareTo(respuesta.getPerfil().getDineroBolsilloEstimado()));
        assertEquals(0,new BigDecimal("250000").compareTo(respuesta.getPerfil().getAhorroReservado()));
        assertEquals("floreciendo",respuesta.getPlanta().getEstadoPlanta());
        assertEquals(1,respuesta.getMetas().size());
        assertTrue(respuesta.getMovimientos().stream().noneMatch(m->"Futuro".equals(m.getDescripcion()) || "De otro usuario".equals(m.getDescripcion())));
        var vacio=dashboard.obtenerDashboard(otro);
        assertNull(vacio.getPerfil().getSaldoActual());
        assertEquals("sin_metas",vacio.getPlanta().getEstadoPlanta());
        assertEquals("indeterminado",vacio.getSemaforo().getColor());
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM planta_ahorro WHERE usuario_idusuario IN (?,?)",Integer.class,id,otro));
    }

    @Test void resumenCompartidoConCorteExactoYReservaSeparada() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        long id = usuario("Resumen Dashboard"), otro = usuario("Otro resumen");
        var corte = LocalDateTime.of(2026, 12, 3, 10, 0);
        var ahora = LocalDateTime.of(2026, 12, 6, 12, 0);
        jdbc.update("INSERT INTO saldo_inicial_usuario(usuario_idusuario,monto_inicial_vigente,fecha_referencia,fecha_hora_referencia) VALUES (?,?,?,?)",
                id, 1000, corte.toLocalDate(), corte);
        jdbc.update("INSERT INTO perfil(usuario_idusuario,ingresos_aproximados,gastos_mensuales,compromisos_mensuales) VALUES (?,?,?,?)", id, 100, 80, 21);
        String ingreso = "INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)";
        jdbc.update(ingreso, id, 100, corte.toLocalDate(), "09:59:59.999999");
        jdbc.update(ingreso, id, 200, corte.toLocalDate(), "10:00:00");
        jdbc.update(ingreso, id, 300, corte.toLocalDate(), "10:00:00.000001");
        jdbc.update(ingreso, id, 999, ahora.toLocalDate(), "12:00:00.000001");
        jdbc.update(ingreso, id, 999, corte.toLocalDate().minusMonths(1), null);
        jdbc.update(ingreso, otro, 999, ahora.toLocalDate(), null);
        String gasto = "INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,hora_gasto,tipo_gasto) VALUES (?,?,?,?,?)";
        jdbc.update(gasto, id, 20, corte.toLocalDate(), "09:00:00", "fijo");
        jdbc.update(gasto, id, 50, ahora.toLocalDate(), "11:00:00", "variable");
        jdbc.update(gasto, id, 999, ahora.toLocalDate(), "13:00:00", "variable");
        jdbc.update("INSERT INTO meta_ahorro(usuario_idusuario,nombre_meta,monto_actual,monto_objetivo,fecha_inicio,plazo_meses,estado_meta) VALUES (?,?,?,?,?,?,?)",
                id, "Reserva", 150, 1000, corte.toLocalDate(), 6, "en_progreso");
        long meta = jdbc.queryForObject("SELECT idmeta_ahorro FROM meta_ahorro WHERE usuario_idusuario=?", Long.class, id);
        jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,monto,fecha_aporte,tipo_aporte) VALUES (?,?,?,?)", meta, 50, corte, "saldo_inicial");
        jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,monto,fecha_aporte,tipo_aporte) VALUES (?,?,?,?)", meta, 100, corte.plusDays(1), "normal");
        var resultado = dashboard.obtenerDashboard(id, ahora);
        var resumen = resultado.getResumenMensual();
        assertEquals(analisis.analizarPeriodo(id, null, null, ahora), resumen);
        assertEquals(ahora, resumen.cortePeriodo());
        assertEquals(EstadoDatos.CON_MOVIMIENTOS, resumen.estadoDatos());
        monto("600", resumen.ingresos()); monto("70", resumen.gastos()); monto("530", resumen.balance());
        monto("1150", resultado.getPerfil().getSaldoActual());
        monto("150", resultado.getPerfil().getAhorroReservado());
        assertEquals(corte.toLocalDate(), resultado.getPerfil().getFechaReferencia());
        monto("-1", resumen.contextoActual().capacidadAhorro().capacidadMensual());
        assertEquals(Estado.NEGATIVA, resumen.contextoActual().capacidadAhorro().estado());
        monto("530", (BigDecimal) resultado.getAnalisis().get("balance_mes"));
        assertEquals("Sin clasificar", resultado.getAnalisis().get("categoria_top"));
        monto("70", (BigDecimal) resultado.getAnalisis().get("categoria_top_monto"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM analisis_financiero WHERE usuario_idusuario=?", Integer.class, id));
    }

    @Test void distingueDatosAusentesDeImportesCero() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        long vacio = usuario("Sin datos"), cero = usuario("Capacidad cero");
        var ahora = LocalDateTime.of(2026, 12, 6, 12, 0);
        var a = dashboard.obtenerDashboard(vacio, ahora).getResumenMensual();
        assertEquals(EstadoDatos.SIN_MOVIMIENTOS, a.estadoDatos());
        monto("0", a.balance()); assertNull(a.porcentajeVariable());
        assertNull(a.contextoActual().saldoDisponible());
        assertEquals(Estado.INCOMPLETA, a.contextoActual().capacidadAhorro().estado());
        assertNull(a.contextoActual().capacidadAhorro().capacidadMensual());
        jdbc.update("INSERT INTO perfil(usuario_idusuario,ingresos_aproximados,gastos_mensuales,compromisos_mensuales) VALUES (?,?,?,?)", cero, 100, 80, 20);
        var b = dashboard.obtenerDashboard(cero, ahora).getResumenMensual();
        assertEquals(Estado.CERO, b.contextoActual().capacidadAhorro().estado());
        monto("0", b.contextoActual().capacidadAhorro().capacidadMensual());
    }

    @Test void semaforoExplicaCoberturaSinRedondearUmbrales() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        long id = usuario("Semáforo propio"), otro = usuario("Semáforo ajeno");
        var ahora = LocalDateTime.of(2026, 12, 6, 12, 0);
        String gasto = "INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,tipo_gasto) VALUES (?,?,?,?)";
        jdbc.update(gasto, id, 100, LocalDate.of(2026, 9, 1), "fijo");
        jdbc.update(gasto, id, 100, LocalDate.of(2026, 10, 15), "variable");
        jdbc.update(gasto, id, 100, LocalDate.of(2026, 11, 30), "fijo");
        jdbc.update(gasto, id, 999, LocalDate.of(2026, 8, 31), "fijo");
        jdbc.update(gasto, id, 999, ahora.toLocalDate(), "fijo");
        jdbc.update(gasto, otro, 999, LocalDate.of(2026, 10, 15), "variable");
        String meta = "INSERT INTO meta_ahorro(usuario_idusuario,nombre_meta,monto_actual,monto_objetivo,fecha_inicio,plazo_meses,estado_meta) VALUES (?,?,?,?,?,?,?)";
        jdbc.update(meta, id, "Retenida", 40, 1000, LocalDate.of(2026, 9, 1), 6, "cancelada");
        jdbc.update(meta, id, "Activa", new BigDecimal("59.99"), 1000, LocalDate.of(2026, 9, 1), 6, "en_progreso");
        jdbc.update(meta, otro, "Ajena", 999, 1000, LocalDate.of(2026, 9, 1), 6, "en_progreso");
        var rojo = dashboard.obtenerDashboard(id, ahora).getSemaforo();
        assertEquals("rojo", rojo.getColor());
        assertEquals("2026-09-01", rojo.getInicio());
        assertEquals("2026-11-30", rojo.getFin());
        monto("99.99", rojo.getReserva()); monto("300", rojo.getGastoTotalReferencia());
        monto("100", rojo.getGastoMensualPromedio()); monto("0.9999", rojo.getMesesCubiertos());
        assertEquals(3, rojo.getMesesConGastos());
        assertEquals(3, rojo.getMesesReferencia().size());
        assertTrue(rojo.getMesesReferencia().stream().allMatch(m -> m.gastos().compareTo(new BigDecimal("100")) == 0));
        // Preparar escenarios aislados de lectura: no son operaciones de escritura de negocio.
        for (String[] caso : new String[][]{{"60", "amarillo", "1"}, {"259.99", "amarillo", "2.9999"}, {"260", "verde", "3"}}) {
            jdbc.update("UPDATE meta_ahorro SET monto_actual=? WHERE usuario_idusuario=? AND estado_meta='en_progreso'", new BigDecimal(caso[0]), id);
            var semaforo = dashboard.obtenerDashboard(id, ahora).getSemaforo();
            assertEquals(caso[1], semaforo.getColor()); monto(caso[2], semaforo.getMesesCubiertos());
        }
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM analisis_financiero WHERE usuario_idusuario=?", Integer.class, id));
    }

    @Test void semaforoNoInventaGastosEnMesAusenteYRespetaCambioDeAno() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        long id = usuario("Referencia incompleta");
        var ahora = LocalDateTime.of(2027, 1, 1, 12, 0);
        String gasto = "INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,tipo_gasto) VALUES (?,?,?,?)";
        jdbc.update(gasto, id, 20, LocalDate.of(2026, 10, 1), "fijo");
        jdbc.update(gasto, id, 40, LocalDate.of(2026, 12, 31), "variable");
        var incompleto = dashboard.obtenerDashboard(id, ahora).getSemaforo();
        assertEquals("indeterminado", incompleto.getColor());
        assertEquals("2026-10-01", incompleto.getInicio());
        assertEquals("2026-12-31", incompleto.getFin());
        assertEquals(2, incompleto.getMesesConGastos());
        monto("60", incompleto.getGastoTotalReferencia());
        monto("0", incompleto.getMesesReferencia().get(1).gastos());
        assertNull(incompleto.getGastoMensualPromedio()); assertNull(incompleto.getMesesCubiertos());
        jdbc.update(gasto, id, 31, LocalDate.of(2026, 11, 30), "fijo");
        var sinReserva = dashboard.obtenerDashboard(id, ahora).getSemaforo();
        assertEquals("rojo", sinReserva.getColor());
        monto("91", sinReserva.getGastoTotalReferencia()); monto("30.33", sinReserva.getGastoMensualPromedio());
        monto("0", sinReserva.getReserva()); monto("0", sinReserva.getMesesCubiertos());
    }

    @Test void plantaConservaFechaDeAporteParcialYRetrocedeTrasReversionTotal() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        long id = usuario("Planta propia"), otro = usuario("Planta ajena");
        var ahora = LocalDateTime.of(2026, 12, 6, 12, 0, 0, 123_456_000);
        long activa = metaPlanta(id, "Activa", "en_progreso", ahora);
        long cancelada = metaPlanta(id, "Cancelada", "cancelada", ahora);
        long cumplida = metaPlanta(id, "Cumplida", "cumplida", ahora);
        long ajena = metaPlanta(otro, "Ajena", "en_progreso", ahora);
        // Fixtures de lectura. El motor de escritura se comprueba en sus propias pruebas.
        aportePlanta(activa, 40, ahora.minusHours(1), "saldo_inicial", null);
        aportePlanta(activa, 5, ahora.minusMinutes(30), "ajuste_inicial_aumento", null);
        aportePlanta(cancelada, 20, ahora.minusMinutes(5), "normal", null);
        aportePlanta(cumplida, 20, ahora.minusMinutes(4), "normal", null);
        aportePlanta(ajena, 20, ahora.minusMinutes(3), "normal", null);
        aportePlanta(activa, 20, ahora.plusSeconds(2), "normal", null);
        var sinAportes = dashboard.obtenerDashboard(id, ahora).getPlanta();
        assertEquals("sin_aportes", sinAportes.getEstadoPlanta());
        assertEquals(1L, sinAportes.getMetasActivas());
        assertNull(sinAportes.getUltimoAporteValido());
        assertNull(sinAportes.getProximoCambioEn());
        assertNull(sinAportes.getMilisegundosHastaProximoCambio());
        assertEquals(ahora, sinAportes.getConsultadoEn());
        assertEquals("America/Bogota", sinAportes.getZonaHoraria());
        var anterior = ahora.minusHours(60);
        var reciente = ahora.minusHours(2);
        long viejo = aportePlanta(activa, 50, anterior, "normal", null);
        long nuevo = aportePlanta(activa, 100, reciente, "normal", null);
        aportePlanta(activa, 40, ahora.minusMinutes(20), "reversion_aporte", nuevo);
        // La reversión de fecha futura no se considera en este corte.
        aportePlanta(activa, 60, ahora.plusSeconds(1), "reversion_aporte", nuevo);
        var parcial = dashboard.obtenerDashboard(id, ahora).getPlanta();
        assertEquals("floreciendo", parcial.getEstadoPlanta());
        assertEquals(reciente, parcial.getUltimoAporteValido());
        assertEquals(reciente.plusHours(48), parcial.getProximoCambioEn());
        assertEquals(Long.valueOf(46 * 3_600_000L), parcial.getMilisegundosHastaProximoCambio());
        // Un segundo corte incluye la reversión restante, pero todavía excluye el aporte futuro.
        var corteTotal = ahora.plusSeconds(1);
        var total = dashboard.obtenerDashboard(id, corteTotal).getPlanta();
        assertEquals("marchitandose", total.getEstadoPlanta());
        assertEquals(anterior, total.getUltimoAporteValido());
        assertEquals(anterior.plusHours(72), total.getProximoCambioEn());
        assertEquals(Long.valueOf(12 * 3_600_000L - 1000), total.getMilisegundosHastaProximoCambio());
        aportePlanta(activa, 50, corteTotal, "reversion_aporte", viejo);
        assertEquals("sin_aportes", dashboard.obtenerDashboard(id, corteTotal).getPlanta().getEstadoPlanta());
        jdbc.update("UPDATE meta_ahorro SET estado_meta='cancelada' WHERE idmeta_ahorro=? AND usuario_idusuario=?", activa, id);
        var sinMetas = dashboard.obtenerDashboard(id, corteTotal).getPlanta();
        assertEquals("sin_metas", sinMetas.getEstadoPlanta());
        assertEquals(0L, sinMetas.getMetasActivas());
        assertNull(sinMetas.getUltimoAporteValido());
        assertNull(sinMetas.getProximoCambioEn());
        assertNull(sinMetas.getMilisegundosHastaProximoCambio());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM planta_ahorro WHERE usuario_idusuario=?", Integer.class, id));
    }

    @Test void plantaCambiaEnUmbralesExactosSinEscribirEstado() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        long id = usuario("Umbrales planta");
        var ultimo = LocalDateTime.of(2026, 12, 1, 12, 0, 0, 123_456_000);
        long meta = metaPlanta(id, "Umbral", "en_progreso", ultimo);
        aportePlanta(meta, 20, ultimo, "normal", null);
        var h48 = ultimo.plusHours(48);
        var h72 = ultimo.plusHours(72);
        var antes = dashboard.obtenerDashboard(id, h48.minusNanos(1000)).getPlanta();
        assertEquals("floreciendo", antes.getEstadoPlanta());
        assertEquals(Long.valueOf(1), antes.getMilisegundosHastaProximoCambio());
        var limite = dashboard.obtenerDashboard(id, h48).getPlanta();
        assertEquals("marchitandose", limite.getEstadoPlanta());
        assertEquals(h72, limite.getProximoCambioEn());
        assertEquals(Long.valueOf(24 * 3_600_000L), limite.getMilisegundosHastaProximoCambio());
        assertEquals("marchitandose", dashboard.obtenerDashboard(id, h72.minusNanos(1000)).getPlanta().getEstadoPlanta());
        var agua = dashboard.obtenerDashboard(id, h72).getPlanta();
        assertEquals("necesita_agua", agua.getEstadoPlanta());
        assertEquals(ultimo, agua.getUltimoAporteValido());
        assertNull(agua.getProximoCambioEn());
        assertNull(agua.getMilisegundosHastaProximoCambio());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM aporte_meta WHERE meta_ahorro_idmeta_ahorro=?", Integer.class, meta));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM planta_ahorro WHERE usuario_idusuario=?", Integer.class, id));
    }

    private long metaPlanta(long usuario, String nombre, String estado, LocalDateTime referencia) {
        jdbc.update("INSERT INTO meta_ahorro(usuario_idusuario,nombre_meta,monto_actual,monto_objetivo,fecha_inicio,plazo_meses,estado_meta) VALUES (?,?,?,?,?,?,?)",
                usuario, nombre, "cumplida".equals(estado) ? 1000 : 200, 1000, referencia.toLocalDate().minusDays(7), 6, estado);
        return jdbc.queryForObject("SELECT idmeta_ahorro FROM meta_ahorro WHERE usuario_idusuario=? AND nombre_meta=?", Long.class, usuario, nombre);
    }

    private long aportePlanta(long meta, int monto, LocalDateTime fecha, String tipo, Long origen) {
        jdbc.update("INSERT INTO aporte_meta(meta_ahorro_idmeta_ahorro,monto,fecha_aporte,tipo_aporte,aporte_origen_idaporte) VALUES (?,?,?,?,?)",
                meta, monto, fecha, tipo, origen);
        return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    @Test void recomendacionesCoincidenConAnalisisMismoCorteSinPersistencia() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        long id = usuario("Recomendaciones propias"), otro = usuario("Recomendaciones ajenas");
        var ahora = LocalDateTime.of(2026, 12, 6, 12, 0, 0, 123_456_000);
        var inicio = ahora.toLocalDate().withDayOfMonth(1);
        jdbc.update("INSERT INTO perfil(usuario_idusuario,ingresos_aproximados,gastos_mensuales,compromisos_mensuales) VALUES (?,?,?,?)", id, 100, 80, 30);
        String ingreso = "INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)";
        jdbc.update(ingreso, id, 100, inicio, "09:00:00");
        jdbc.update(ingreso, id, 999, ahora.toLocalDate(), "12:00:00.123457");
        jdbc.update(ingreso, otro, 999, inicio, "09:00:00");
        String gasto = "INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,hora_gasto,tipo_gasto) VALUES (?,?,?,?,?)";
        jdbc.update(gasto, id, 120, inicio.plusDays(1), "10:00:00", "variable");
        jdbc.update(gasto, id, 30, ahora.toLocalDate(), "11:00:00", "fijo");
        jdbc.update(gasto, otro, 999, inicio, "10:00:00", "fijo");
        var respuesta = dashboard.obtenerDashboard(id, ahora);
        var detalle = resumenFinanciero.consultar(id, inicio, ahora.toLocalDate(), ahora);
        var rec = respuesta.getRecomendaciones();
        assertEquals(detalle.recomendaciones(), rec);
        assertEquals(detalle.patrones().resumen(), respuesta.getResumenMensual());
        assertEquals(Fuente.REGLAS_INTERNAS, rec.fuente());
        assertEquals("COP", rec.moneda());
        assertEquals(ahora, rec.cortePeriodo());
        assertEquals(inicio, rec.inicio());
        assertEquals(ahora.toLocalDate(), rec.fin());
        assertFalse(rec.advertencias().isEmpty());
        var principal = rec.recomendaciones().getFirst();
        assertEquals(Codigo.REVISAR_DEFICIT_REGISTRADO, principal.codigo());
        assertEquals(Prioridad.ALTA, principal.prioridad());
        monto("-50", principal.evidencias().stream().filter(e -> e.indicador().equals("balance")).findFirst().orElseThrow().valor());
        assertEquals(principal.accion() + " " + principal.explicacion(), respuesta.getRecomendacion());
        assertTrue(rec.recomendaciones().stream().anyMatch(x -> x.codigo() == Codigo.REVISAR_CAPACIDAD_NEGATIVA));
        assertTrue(rec.recomendaciones().stream().anyMatch(x -> x.codigo() == Codigo.CLASIFICAR_GASTOS));
        assertTrue(rec.recomendaciones().stream().allMatch(x -> !x.evidencias().isEmpty() && !x.explicacion().isBlank()));
        assertEquals(rec.recomendaciones().stream().map(x -> x.prioridad()).sorted().toList(),
                rec.recomendaciones().stream().map(x -> x.prioridad()).toList());
        assertEquals(analisis.generar(id, ahora), respuesta.getAnalisis());
        verificarSinPersistenciaRecomendaciones(id);
    }

    @Test void recomendacionesNoConfundenRegistrosAusentesConExcedenteODeficit() {
        assertEquals("smart_ahorro_ia_rbac_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        long vacio = usuario("Sin registros"), soloIngreso = usuario("Solo ingreso"), soloGasto = usuario("Solo gasto");
        var ahora = LocalDateTime.of(2026, 12, 6, 12, 0);
        jdbc.update("INSERT INTO ingreso(usuario_idusuario,monto,fecha_ingreso,hora_ingreso) VALUES (?,?,?,?)", soloIngreso, 100, ahora.toLocalDate(), "09:00:00");
        jdbc.update("INSERT INTO gasto(usuario_idusuario,monto,fecha_gasto,hora_gasto,tipo_gasto) VALUES (?,?,?,?,?)", soloGasto, 100, ahora.toLocalDate(), "10:00:00", "fijo");
        for (long id : new long[]{vacio, soloIngreso, soloGasto}) {
            var respuesta = dashboard.obtenerDashboard(id, ahora);
            var rec = respuesta.getRecomendaciones();
            assertEquals(resumenFinanciero.consultar(id, null, null, ahora).recomendaciones(), rec);
            assertEquals(Codigo.COMPLETAR_REGISTROS, rec.recomendaciones().getFirst().codigo());
            assertTrue(rec.advertencias().stream().anyMatch(a -> a.contains("ambos tipos")));
            assertTrue(rec.recomendaciones().stream().noneMatch(x -> x.codigo() == Codigo.REVISAR_DEFICIT_REGISTRADO
                    || x.codigo() == Codigo.EVALUAR_EXCEDENTE_REGISTRADO || x.codigo() == Codigo.REVISAR_BALANCE_CERO));
            verificarSinPersistenciaRecomendaciones(id);
        }
    }

    private void verificarSinPersistenciaRecomendaciones(long id) {
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM analisis_financiero WHERE usuario_idusuario=?", Long.class, id));
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM solicitud_ia WHERE usuario_idusuario=?", Long.class, id));
        assertEquals(0L, jdbc.queryForObject("""
                SELECT COUNT(*) FROM recomendacion_ia r JOIN analisis_financiero a
                ON a.idanalisis = r.analisis_financiero_idanalisis WHERE a.usuario_idusuario=?
                """, Long.class, id));
    }

    private static void monto(String esperado, BigDecimal real) {
        assertNotNull(real);
        assertEquals(0, new BigDecimal(esperado).compareTo(real));
    }
}
