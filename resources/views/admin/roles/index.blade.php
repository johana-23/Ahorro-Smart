@extends('layouts.app')
@section('title', 'Roles | Smart Ahorro')
@section('page-title', 'Gestión de roles')
@section('page-subtitle', 'Roles base y personalizados del sistema')
@section('content')
    @php
        $base = collect($roles)->filter(fn ($rol) => $rol['protegido']);
        $personalizados = collect($roles)->filter(fn ($rol) => !$rol['protegido'] && $rol['activo']);
        $inactivos = collect($roles)->filter(fn ($rol) => !$rol['protegido'] && !$rol['activo']);
    @endphp
    <x-card titulo="Roles registrados">
        <p>Utiliza los roles base para las cuentas habituales. Crea un rol personalizado solo si necesitas un conjunto diferente de permisos.</p>
        @if($puedeCrear)<p><a class="btn-primario" href="{{ route('admin.roles.create') }}" data-rbac-crear-rol>Crear rol personalizado</a></p>@endif
        <p>Roles base: {{ $base->count() }} · Personalizados activos: {{ $personalizados->count() }} · Personalizados inactivos: {{ $inactivos->count() }}</p>
        @if(empty($roles))
            <p>No se encontraron roles.</p>
        @else
            @foreach(['base' => ['Roles base', $base], 'activos' => ['Roles personalizados activos', $personalizados], 'inactivos' => ['Roles personalizados inactivos', $inactivos]] as $grupo => [$titulo, $registros])
                @if($grupo === 'inactivos')
                    <details data-rbac-grupo-roles="inactivos">
                        <summary>{{ $titulo }} ({{ $registros->count() }})</summary>
                        <p>Se conservan para trazabilidad. No se pueden asignar por primera vez mientras estén inactivos.</p>
                @else
                    <section data-rbac-grupo-roles="{{ $grupo }}">
                        <h3>{{ $titulo }}</h3>
                        @if($grupo === 'base')<p>Son roles protegidos. No se pueden editar ni desactivar.</p>@endif
                @endif
                @if($registros->isEmpty())
                    <p>No hay roles en este grupo.</p>
                @else
                    <div class="tabla-desplazable finanzas-tabla" role="region" aria-label="{{ $titulo }}" tabindex="0">
                        <table class="tabla-lista">
                            <thead><tr><th scope="col">Código</th><th scope="col">Nombre</th><th scope="col">Estado</th><th scope="col">Tipo</th><th scope="col">Permisos</th><th scope="col">Acción</th></tr></thead>
                            <tbody>
                                @foreach($registros as $rol)
                                    <tr><td>{{ $rol['codigo'] }}</td><td>{{ $rol['nombre'] }}</td><td>{{ $rol['activo'] ? 'Activo' : 'Inactivo' }}</td><td>{{ $rol['protegido'] ? 'Protegido' : 'Personalizado' }}</td><td>{{ count($rol['permisos']) }}</td><td><a class="btn-secundario" href="{{ route('admin.roles.show',$rol['id']) }}">Ver detalle</a></td></tr>
                                @endforeach
                            </tbody>
                        </table>
                    </div>
                @endif
                @if($grupo === 'inactivos')</details>@else</section>@endif
            @endforeach
        @endif
    </x-card>
@endsection
