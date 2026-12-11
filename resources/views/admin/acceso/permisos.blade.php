@extends('layouts.app')
@section('title', 'Permisos del rol | Smart Ahorro')
@section('page-title', 'Gestionar permisos del rol')
@section('content')
    <x-card titulo="{{ $rol['nombre'] }} ({{ $rol['codigo'] }})">
        <p>Los permisos son acciones autorizadas, no roles adicionales. Marca únicamente las acciones que debe permitir este rol personalizado. Los permisos no seleccionados se retirarán del rol. Solo aparecen permisos que puedes delegar.</p>
        <form method="POST" action="{{ route('admin.roles.permisos.update',$rol['id']) }}" data-rbac-form-permisos>
            @csrf
            @method('PUT')
            <input type="hidden" name="seleccion_completa" value="1">
            @forelse(collect($opciones)->groupBy('modulo') as $modulo => $grupo)
                <fieldset><legend>{{ $modulo }}</legend>
                    @foreach($grupo as $permiso)
                        <p><label><input type="checkbox" name="permisoIds[]" value="{{ $permiso['id'] }}" @checked(in_array($permiso['id'],$actuales,true))> {{ $permiso['codigo'] }} — {{ $permiso['nombre'] }}</label></p>
                    @endforeach
                </fieldset>
            @empty
                <p>No hay permisos disponibles para delegar.</p>
            @endforelse
            <div class="campo"><label for="motivo">Motivo del cambio</label><textarea id="motivo" name="motivo" required maxlength="255" rows="3"></textarea></div>
            <p><label><input type="checkbox" name="confirmar" value="1" required> Confirmo reemplazar el conjunto completo, incluso si queda vacío.</label></p>
            <button type="submit" class="btn-primario">Guardar permisos</button>
        </form>
    </x-card>
    <p><a class="btn-secundario" href="{{ route('admin.roles.show',$rol['id']) }}">Volver al rol</a></p>
@endsection
