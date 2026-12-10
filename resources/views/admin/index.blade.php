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
                <div class="finanzas-grid">
                    <dl><dt>Total de usuarios</dt><dd data-estadistica="usuariosTotal">{{ $estadisticas['usuariosTotal'] }}</dd></dl>
                    <dl><dt>Usuarios activos</dt><dd data-estadistica="usuariosActivos">{{ $estadisticas['usuariosActivos'] }}</dd></dl>
                    <dl><dt>Usuarios inactivos</dt><dd data-estadistica="usuariosInactivos">{{ $estadisticas['usuariosInactivos'] }}</dd></dl>
                </div>
            </x-card>
            <x-card titulo="Roles del sistema">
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
