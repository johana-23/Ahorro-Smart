@extends('layouts.app')
@section('title', 'Roles de usuario | Smart Ahorro')
@section('page-title', 'Gestionar roles de usuario')
@section('content')
    <x-card titulo="{{ $usuario['nombre'] }}">
        <p>Cuenta #{{ $usuario['id'] }} — {{ $usuario['email'] }}</p>
        <p>Normalmente basta un rol base: Usuario para gestionar finanzas propias o Administrador para gestionar la plataforma. Los roles personalizados son opcionales.</p>
        <p>Conserva seleccionados los roles que la cuenta debe mantener. No se asignará ningún rol automáticamente.</p>
        @php
            $grupos = collect($opciones)->groupBy(fn ($opcion) => !$opcion['rol']['activo'] ? 'inactivos' : ($opcion['rol']['protegido'] ? 'base' : 'personalizados'));
        @endphp
        <form method="POST" action="{{ route('admin.usuarios.roles.update',$usuario['id']) }}" data-rbac-form-roles>
            @csrf
            @method('PUT')
            <input type="hidden" name="seleccion_completa" value="1">
            @foreach(['base' => 'Roles base', 'personalizados' => 'Roles personalizados opcionales', 'inactivos' => 'Asignaciones inactivas existentes'] as $grupo => $titulo)
                @if($grupos->has($grupo))
                    <fieldset data-rbac-grupo-asignacion="{{ $grupo }}"><legend>{{ $titulo }}</legend>
                        @foreach($grupos->get($grupo) as $opcion)
                            @if(!$opcion['editable'])
                                <input type="hidden" name="rolIds[]" value="{{ $opcion['rol']['id'] }}">
                            @endif
                            <p><label><input type="checkbox" name="rolIds[]" value="{{ $opcion['rol']['id'] }}" @checked($opcion['asignado']) @disabled(!$opcion['editable'])>
                                {{ $opcion['rol']['nombre'] }} ({{ $opcion['rol']['codigo'] }}) — {{ $opcion['rol']['activo'] ? 'Activo' : 'Inactivo' }}{{ $opcion['editable'] ? '' : ' · Asignación conservada' }}</label></p>
                        @endforeach
                    </fieldset>
                @endif
            @endforeach
            @if($grupos->isEmpty())<p>No hay roles disponibles para asignar.</p>@endif
            <div class="campo"><label for="motivo">Motivo del cambio</label><textarea id="motivo" name="motivo" required maxlength="255" rows="3"></textarea></div>
            <p><label><input type="checkbox" name="confirmar" value="1" required> Confirmo guardar únicamente los roles seleccionados y las asignaciones conservadas, incluso si el conjunto queda vacío.</label></p>
            <button type="submit" class="btn-primario">Guardar roles</button>
        </form>
    </x-card>
    <p><a class="btn-secundario" href="{{ route('admin.usuarios.show',$usuario['id']) }}">Volver al usuario</a></p>
@endsection
