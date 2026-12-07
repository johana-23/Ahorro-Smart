package com.smartahorro.smart_ahorro_api.dto;

import java.math.BigDecimal;
import java.util.List;

public class DashboardResponse {

    // Nombre del usuario autenticado
    private String nombreUsuario;

    private PerfilDTO perfil;
    private SemaforoDTO semaforo;
    private PlantaDTO planta;
    private List<MetaDTO> metas;
    private List<MovimientoDTO> movimientos;
    private String recomendacion;
    private RecomendacionesFinancierasResponse recomendaciones;
    public RecomendacionesFinancierasResponse getRecomendaciones() { return recomendaciones; }
    public void setRecomendaciones(RecomendacionesFinancierasResponse recomendaciones) {
        this.recomendaciones = recomendaciones;
    }
    private long notificacionesNuevas;
    private AnalisisFinancieroResponse resumenMensual;
    public AnalisisFinancieroResponse getResumenMensual() { return resumenMensual; }
    public void setResumenMensual(AnalisisFinancieroResponse resumen) { this.resumenMensual = resumen; }

    private java.util.Map<String,Object> analisis;
    public java.util.Map<String,Object> getAnalisis() { return analisis; }
    public void setAnalisis(java.util.Map<String,Object> analisis) { this.analisis = analisis; }

    public DashboardResponse() {
    }

    public String getNombreUsuario() {
        return nombreUsuario;
    }

    public void setNombreUsuario(String nombreUsuario) {
        this.nombreUsuario = nombreUsuario;
    }

    public PerfilDTO getPerfil() {
        return perfil;
    }

    public void setPerfil(PerfilDTO perfil) {
        this.perfil = perfil;
    }

    public SemaforoDTO getSemaforo() {
        return semaforo;
    }

    public void setSemaforo(SemaforoDTO semaforo) {
        this.semaforo = semaforo;
    }

    public PlantaDTO getPlanta() {
        return planta;
    }

    public void setPlanta(PlantaDTO planta) {
        this.planta = planta;
    }

    public List<MetaDTO> getMetas() {
        return metas;
    }

    public void setMetas(List<MetaDTO> metas) {
        this.metas = metas;
    }

    public List<MovimientoDTO> getMovimientos() {
        return movimientos;
    }

    public void setMovimientos(List<MovimientoDTO> movimientos) {
        this.movimientos = movimientos;
    }

    public String getRecomendacion() {
        return recomendacion;
    }

    public void setRecomendacion(String recomendacion) {
        this.recomendacion = recomendacion;
    }

    public long getNotificacionesNuevas() {
        return notificacionesNuevas;
    }

    public void setNotificacionesNuevas(long notificacionesNuevas) {
        this.notificacionesNuevas = notificacionesNuevas;
    }

    public static class PerfilDTO {
        private BigDecimal ingresosAproximados;
        private BigDecimal gastosMensuales;
        private BigDecimal saldoActual;
        private BigDecimal dineroBolsilloEstimado;
        private BigDecimal ahorroReservado;
        private java.time.LocalDate fechaReferencia;
        public BigDecimal getDineroBolsilloEstimado() { return dineroBolsilloEstimado; }
        public void setDineroBolsilloEstimado(BigDecimal valor) { dineroBolsilloEstimado = valor; }
        public BigDecimal getAhorroReservado() { return ahorroReservado; }
        public void setAhorroReservado(BigDecimal valor) { ahorroReservado = valor; }
        public java.time.LocalDate getFechaReferencia() { return fechaReferencia; }
        public void setFechaReferencia(java.time.LocalDate valor) { fechaReferencia = valor; }

        public BigDecimal getIngresosAproximados() {
            return ingresosAproximados;
        }

        public void setIngresosAproximados(BigDecimal ingresosAproximados) {
            this.ingresosAproximados = ingresosAproximados;
        }

        public BigDecimal getGastosMensuales() {
            return gastosMensuales;
        }

        public void setGastosMensuales(BigDecimal gastosMensuales) {
            this.gastosMensuales = gastosMensuales;
        }

        public BigDecimal getSaldoActual() {
            return saldoActual;
        }

        public void setSaldoActual(BigDecimal saldoActual) {
            this.saldoActual = saldoActual;
        }
    }

    public static class SemaforoDTO {
        public record MesReferencia(String inicio, String fin, BigDecimal gastos) {}

        private BigDecimal reserva;
        private BigDecimal gastoTotalReferencia;
        private BigDecimal gastoMensualPromedio;
        private BigDecimal mesesCubiertos;
        private int mesesConGastos;
        private java.util.List<MesReferencia> mesesReferencia;

        public BigDecimal getReserva() { return reserva; }
        public void setReserva(BigDecimal reserva) { this.reserva = reserva; }
        public BigDecimal getGastoTotalReferencia() { return gastoTotalReferencia; }
        public void setGastoTotalReferencia(BigDecimal total) { this.gastoTotalReferencia = total; }
        public BigDecimal getGastoMensualPromedio() { return gastoMensualPromedio; }
        public void setGastoMensualPromedio(BigDecimal promedio) { this.gastoMensualPromedio = promedio; }
        public BigDecimal getMesesCubiertos() { return mesesCubiertos; }
        public void setMesesCubiertos(BigDecimal cobertura) { this.mesesCubiertos = cobertura; }
        public int getMesesConGastos() { return mesesConGastos; }
        public void setMesesConGastos(int meses) { this.mesesConGastos = meses; }
        public java.util.List<MesReferencia> getMesesReferencia() { return mesesReferencia; }
        public void setMesesReferencia(java.util.List<MesReferencia> meses) { this.mesesReferencia = meses; }

        private String color;
        private String inicio;
        private String fin;
        public String getInicio() { return inicio; }
        public void setInicio(String inicio) { this.inicio = inicio; }
        public String getFin() { return fin; }
        public void setFin(String fin) { this.fin = fin; }
        private String mensaje;

        public String getColor() {
            return color;
        }

        public void setColor(String color) {
            this.color = color;
        }

        public String getMensaje() {
            return mensaje;
        }

        public void setMensaje(String mensaje) {
            this.mensaje = mensaje;
        }
    }

    public static class PlantaDTO {
        private java.time.LocalDateTime ultimoAporteValido;
        private java.time.LocalDateTime consultadoEn;
        private java.time.LocalDateTime proximoCambioEn;
        private Long milisegundosHastaProximoCambio;
        private String zonaHoraria;
        private long metasActivas;

        public java.time.LocalDateTime getUltimoAporteValido() { return ultimoAporteValido; }
        public void setUltimoAporteValido(java.time.LocalDateTime valor) { ultimoAporteValido = valor; }
        public java.time.LocalDateTime getConsultadoEn() { return consultadoEn; }
        public void setConsultadoEn(java.time.LocalDateTime valor) { consultadoEn = valor; }
        public java.time.LocalDateTime getProximoCambioEn() { return proximoCambioEn; }
        public void setProximoCambioEn(java.time.LocalDateTime valor) { proximoCambioEn = valor; }
        public Long getMilisegundosHastaProximoCambio() { return milisegundosHastaProximoCambio; }
        public void setMilisegundosHastaProximoCambio(Long valor) { milisegundosHastaProximoCambio = valor; }
        public String getZonaHoraria() { return zonaHoraria; }
        public void setZonaHoraria(String valor) { zonaHoraria = valor; }
        public long getMetasActivas() { return metasActivas; }
        public void setMetasActivas(long valor) { metasActivas = valor; }

        private String emoji;
        private String estadoPlanta;
        private String mensaje;

        public String getEmoji() {
            return emoji;
        }

        public void setEmoji(String emoji) {
            this.emoji = emoji;
        }

        public String getEstadoPlanta() {
            return estadoPlanta;
        }

        public void setEstadoPlanta(String estadoPlanta) {
            this.estadoPlanta = estadoPlanta;
        }

        public String getMensaje() {
            return mensaje;
        }

        public void setMensaje(String mensaje) {
            this.mensaje = mensaje;
        }
    }

    public static class MetaDTO {
        private Long id;
        private String nombreMeta;
        private BigDecimal montoActual;
        private BigDecimal montoObjetivo;
        private BigDecimal progreso;
        private String estadoMeta;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getNombreMeta() {
            return nombreMeta;
        }

        public void setNombreMeta(String nombreMeta) {
            this.nombreMeta = nombreMeta;
        }

        public BigDecimal getMontoActual() {
            return montoActual;
        }

        public void setMontoActual(BigDecimal montoActual) {
            this.montoActual = montoActual;
        }

        public BigDecimal getMontoObjetivo() {
            return montoObjetivo;
        }

        public void setMontoObjetivo(BigDecimal montoObjetivo) {
            this.montoObjetivo = montoObjetivo;
        }

        public BigDecimal getProgreso() {
            return progreso;
        }

        public void setProgreso(BigDecimal progreso) {
            this.progreso = progreso;
        }

        public String getEstadoMeta() {
            return estadoMeta;
        }

        public void setEstadoMeta(String estadoMeta) {
            this.estadoMeta = estadoMeta;
        }
    }

    public static class MovimientoDTO {
        private String tipo;
        private String descripcion;
        private BigDecimal monto;
        private String fecha;
        private java.time.LocalTime hora;
        public java.time.LocalTime getHora() { return hora; }
        public void setHora(java.time.LocalTime hora) { this.hora=hora; }

        public String getTipo() {
            return tipo;
        }

        public void setTipo(String tipo) {
            this.tipo = tipo;
        }

        public String getDescripcion() {
            return descripcion;
        }

        public void setDescripcion(String descripcion) {
            this.descripcion = descripcion;
        }

        public BigDecimal getMonto() {
            return monto;
        }

        public void setMonto(BigDecimal monto) {
            this.monto = monto;
        }

        public String getFecha() {
            return fecha;
        }

        public void setFecha(String fecha) {
            this.fecha = fecha;
        }
    }
}
