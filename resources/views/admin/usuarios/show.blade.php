@extends('layouts.app')
@section('title', 'Detalle de usuario | Smart Ahorro')
@section('page-title', 'Detalle de usuario')
@section('page-subtitle', 'Información administrativa de la cuenta')
@section('content')
    <x-card titulo="Datos de la cuenta">
        <dl><dt>ID</dt><dd>{{ $usuario['id'] }}</dd><dt>Nombre</dt><dd>{{ $usuario['nombre'] }}</dd><dt>Correo</dt><dd>{{ $usuario['email'] }}</dd><dt>Estado</dt><dd>{{ $usuario['activo'] ? 'Activo' : 'Inactivo' }}</dd><dt>Fecha de alta</dt><dd>{{ $usuario['fechaAlta'] ?? 'No registrada' }}</dd></dl>
    </x-card>
    <x-card titulo="Roles asignados">
        @forelse($usuario['roles'] as $rol)<p>{{ $rol['nombre'] }} ({{ $rol['codigo'] }}) — {{ $rol['activo'] ? 'Activo' : 'Inactivo' }}</p>@empty<p>Sin roles asignados.</p>@endforelse
    </x-card>
    @if(request()->attributes->get('spring_identity')['userId'] !== $usuario['id']
        && \App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'),'ADM_ASIGNAR_ROLES','ADM_ROLES_LEER')
        && (!in_array('ADMINISTRADOR',array_column($usuario['roles'],'codigo'),true) || in_array('ADMINISTRADOR',array_column(request()->attributes->get('spring_identity')['roles'],'codigo'),true)))
        <p><a class="btn-secundario" data-rbac-asignar-roles href="{{ route('admin.usuarios.roles.edit',$usuario['id']) }}">Gestionar roles asignados</a></p>
    @endif
    @if($puedeCambiar)
        <x-card titulo="Cambiar estado de cuenta">
            <p>La operación revoca las sesiones de esta cuenta. Spring Boot comprueba las restricciones de seguridad y registra el cambio en auditoría.</p>
            <form method="POST" action="{{ route('admin.usuarios.estado', $usuario['id']) }}" data-rbac-estado>
                @csrf
                @method('PATCH')
                <input type="hidden" name="activo" value="{{ $usuario['activo'] ? '0' : '1' }}">
                <div class="campo"><label for="motivo">Motivo del cambio</label><textarea id="motivo" name="motivo" required maxlength="255" rows="3"></textarea></div>
                <button type="submit" class="btn-primario">Confirmar {{ $usuario['activo'] ? 'desactivación' : 'activación' }}</button>
            </form>
        </x-card>
    @endif
    <p><a class="btn-secundario" href="{{ route('admin.usuarios.index') }}">Volver a usuarios</a></p>
@endsection
