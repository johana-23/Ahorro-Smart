@extends('layouts.app')
@section('title', 'Mi cuenta | Smart Ahorro')
@section('page-title', 'Mi cuenta')
@section('page-subtitle', 'Información personal de tu cuenta')
@section('content')
    @if($errors->any())
        <x-alerta tipo="error">
            @foreach($errors->all() as $error)<p>{{ $error }}</p>@endforeach
        </x-alerta>
    @endif
    <x-card titulo="Datos personales">
        <form method="POST" action="{{ route('cuenta.update') }}">
            @csrf
            @method('PATCH')
            <div class="campo">
                <label for="nombre">Nombre completo</label>
                <input type="text" name="nombre" id="nombre" required minlength="4" maxlength="100" autocomplete="name"
                    value="{{ is_string(old('nombre')) ? old('nombre') : $nombreUsuario }}"
                    @error('nombre') aria-invalid="true" aria-describedby="error-nombre" @enderror>
                @error('nombre')<small id="error-nombre" class="campo-error">{{ $message }}</small>@enderror
            </div>
            <div class="campo">
                <label for="correo">Correo electrónico (solo lectura)</label>
                <input type="email" id="correo" value="{{ $emailUsuario }}" readonly>
            </div>
            <button type="submit" class="btn-primario">Guardar nombre</button>
        </form>
    </x-card>
    <x-card titulo="Roles activos">
        @forelse($rolesCuenta as $rol)
            <p>{{ $rol['nombre'] }} ({{ $rol['codigo'] }})</p>
        @empty
            <p>No tienes roles activos asignados. Puedes consultar y actualizar tu cuenta personal.</p>
        @endforelse
        <p>Los roles y permisos son administrados por Spring Boot.</p>
    </x-card>
    @php
        $identidad = request()->attributes->get('spring_identity');
        $puede = fn (...$permisos) => \App\Support\NavegacionRbac::permite($identidad, ...$permisos);
        $limitaciones = [];
        if ($puede('ADM_USUARIOS_ESTADO') && !$puede('ADM_USUARIOS_LEER')) {
            $limitaciones[] = 'Cambio de estado de usuarios: el formulario requiere acceso a la consulta de usuarios.';
        }
        if ($puede('ADM_ROLES_GESTIONAR') && !$puede('ADM_ROLES_LEER')) {
            $limitaciones[] = 'Gestión de roles: puedes crear roles; para editar uno existente se requiere acceso a su consulta.';
        }
        if ($puede('ADM_PERMISOS_GESTIONAR') && !$puede('ADM_ROLES_LEER', 'ADM_PERMISOS_LEER')) {
            $limitaciones[] = 'Asignación de permisos: el formulario requiere acceso a la consulta de roles y permisos.';
        }
        if ($puede('ADM_ASIGNAR_ROLES') && !$puede('ADM_USUARIOS_LEER', 'ADM_ROLES_LEER')) {
            $limitaciones[] = 'Asignación de roles: el formulario requiere acceso a la consulta de usuarios y roles.';
        }
    @endphp
    @if($limitaciones)
        <x-card titulo="Accesos parciales">
            <p>Tu cuenta tiene permisos de gestión con algunas consultas restringidas. No se conceden permisos adicionales automáticamente.</p>
            <ul>
                @foreach($limitaciones as $limitacion)<li>{{ $limitacion }}</li>@endforeach
            </ul>
        </x-card>
    @endif
@endsection
