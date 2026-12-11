@extends('layouts.app')
@section('title', 'Dashboard administrativo | Smart Ahorro')
@section('page-title', 'Dashboard administrativo')
@section('page-subtitle', 'Estadísticas generales de cuentas y roles')
@section('content')
    @if ($estadisticas === null)
        <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
        <p><a class="btn-secundario" href="{{ route('admin.index') }}">Volver a consultar</a></p>
    @else
        <div class="finanzas-secciones">
            <x-card titulo="Usuarios registrados">
                <div class="sa-admin-overview">
                  <div class="sa-admin-ring {{ $estadisticas['usuariosTotal'] === 0 ? 'sa-admin-ring-empty' : '' }}" aria-hidden="true" style="--sa-activos: {{ $estadisticas['usuariosTotal'] > 0 ? 100 * min($estadisticas['usuariosTotal'], max(0,$estadisticas['usuariosActivos'])) / $estadisticas['usuariosTotal'] : 0 }}%"><div><strong>{{ $estadisticas['usuariosTotal'] }}</strong><small>Total</small></div></div>
                  <div class="sa-chart-legend sa-admin-legend" aria-hidden="true"><span class="sa-legend-ingreso">Activos</span><span class="sa-legend-anterior">Inactivos</span></div>
                </div>
                <div class="finanzas-grid">
                    <dl><dt>Total de usuarios</dt><dd data-estadistica="usuariosTotal">{{ $estadisticas['usuariosTotal'] }}</dd></dl>
                    <dl><dt>Usuarios activos</dt><dd data-estadistica="usuariosActivos">{{ $estadisticas['usuariosActivos'] }}</dd></dl>
                    <dl><dt>Usuarios inactivos</dt><dd data-estadistica="usuariosInactivos">{{ $estadisticas['usuariosInactivos'] }}</dd></dl>
                </div>
            </x-card>
            <x-card titulo="Roles del sistema">
                <div class="sa-admin-overview">
                  <div class="sa-admin-ring {{ $estadisticas['rolesTotal'] === 0 ? 'sa-admin-ring-empty' : '' }}" aria-hidden="true" style="--sa-activos: {{ $estadisticas['rolesTotal'] > 0 ? 100 * min($estadisticas['rolesTotal'], max(0,$estadisticas['rolesActivos'])) / $estadisticas['rolesTotal'] : 0 }}%"><div><strong>{{ $estadisticas['rolesTotal'] }}</strong><small>Total</small></div></div>
                  <div class="sa-chart-legend sa-admin-legend" aria-hidden="true"><span class="sa-legend-ingreso">Activos</span><span class="sa-legend-anterior">Inactivos</span></div>
                </div>
                <div class="finanzas-grid">
                    <dl><dt>Total de roles</dt><dd data-estadistica="rolesTotal">{{ $estadisticas['rolesTotal'] }}</dd></dl>
                    <dl><dt>Roles activos</dt><dd data-estadistica="rolesActivos">{{ $estadisticas['rolesActivos'] }}</dd></dl>
                    <dl><dt>Roles inactivos</dt><dd data-estadistica="rolesInactivos">{{ $estadisticas['rolesInactivos'] }}</dd></dl>
                </div>
            </x-card>
            <p class="finanzas-muted">Datos agregados consultados en Spring Boot. Este panel no contiene información financiera individual.</p>
        </div>
    @endif
@endsection
