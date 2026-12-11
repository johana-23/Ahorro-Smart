@extends('layouts.app')
@section('title', 'Detalle de rol | Smart Ahorro')
@section('page-title', 'Detalle de rol')
@section('content')
    <x-card titulo="Información del rol">
        <dl><dt>Código</dt><dd>{{ $rol['codigo'] }}</dd><dt>Nombre</dt><dd>{{ $rol['nombre'] }}</dd><dt>Descripción</dt><dd>{{ $rol['descripcion'] ?? 'Sin descripción' }}</dd><dt>Estado</dt><dd>{{ $rol['activo'] ? 'Activo' : 'Inactivo' }}</dd><dt>Tipo</dt><dd>{{ $rol['protegido'] ? 'Protegido' : 'Personalizado' }}</dd></dl>
        @if($rol['protegido'])
            <p>Los roles base están protegidos y no se pueden editar ni desactivar.</p>
        @else
            <p>El código no se puede modificar. Puedes desactivar el rol cuando ya no se necesite, si tienes autorización. Desactivarlo conserva el historial y no elimina el registro.</p>
        @endif
    </x-card>
    <x-card titulo="Permisos asociados">
        @forelse($rol['permisos'] as $permiso)
            <p><strong>{{ $permiso['codigo'] }}</strong> — {{ $permiso['nombre'] }} ({{ $permiso['modulo'] }})</p>
        @empty
            <p>Sin permisos asociados.</p>
        @endforelse
    </x-card>
    @if(!$rol['protegido'] && !$rolPropio && \App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'ADM_PERMISOS_LEER','ADM_PERMISOS_GESTIONAR', ...array_column($rol['permisos'],'codigo')))
        <p><a class="btn-secundario" data-rbac-gestionar-permisos href="{{ route('admin.roles.permisos.edit',$rol['id']) }}">Gestionar permisos</a></p>
    @endif
    @if($puedeEditar)
        <x-card titulo="Editar rol personalizado">
            <form method="POST" action="{{ route('admin.roles.update',$rol['id']) }}" data-rbac-editar-rol>
                @csrf
                @method('PATCH')
                <div class="campo"><label for="nombre">Nombre</label><input id="nombre" name="nombre" required maxlength="100" value="{{ $rol['nombre'] }}"></div>
                <div class="campo"><label for="descripcion">Descripción</label><textarea id="descripcion" name="descripcion" maxlength="255" rows="3">{{ $rol['descripcion'] }}</textarea></div>
                @if(!$rolPropio)
                    <div class="campo"><label for="activo">Estado</label><select id="activo" name="activo"><option value="1" @selected($rol['activo'])>Activo</option><option value="0" @selected(!$rol['activo'])>Inactivo</option></select></div>
                @else
                    <p>No puedes cambiar el estado de un rol propio.</p>
                @endif
                <div class="campo"><label for="motivo">Motivo del cambio</label><textarea id="motivo" name="motivo" required maxlength="255" rows="3"></textarea></div>
                <button class="btn-primario" type="submit">Guardar cambios</button>
            </form>
        </x-card>
    @endif
    <p><a class="btn-secundario" href="{{ route('admin.roles.index') }}">Volver a roles</a></p>
@endsection
