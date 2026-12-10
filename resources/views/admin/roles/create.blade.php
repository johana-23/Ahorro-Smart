@extends('layouts.app')
@section('title', 'Crear rol | Smart Ahorro')
@section('page-title', 'Crear rol personalizado')
@section('page-subtitle', 'El nuevo rol empieza activo y sin permisos')
@section('content')
    <x-card titulo="Información del nuevo rol">
        <form method="POST" action="{{ route('admin.roles.store') }}">
            @csrf
            <div class="campo"><label for="codigo">Código único (mayúsculas)</label><input id="codigo" name="codigo" required maxlength="50" pattern="[A-Z][A-Z0-9_]*" placeholder="GESTOR"></div>
            <p>El código no se puede modificar después de crear el rol.</p>
            <div class="campo"><label for="nombre">Nombre</label><input id="nombre" name="nombre" required maxlength="100"></div>
            <div class="campo"><label for="descripcion">Descripción (opcional)</label><textarea id="descripcion" name="descripcion" maxlength="255" rows="3"></textarea></div>
            <div class="campo"><label for="motivo">Motivo</label><textarea id="motivo" name="motivo" required maxlength="255" rows="3"></textarea></div>
            <button class="btn-primario" type="submit">Crear rol</button>
        </form>
    </x-card>
    @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'),'ADM_ROLES_LEER'))
        <p><a class="btn-secundario" href="{{ route('admin.roles.index') }}">Volver a roles</a></p>
    @endif
@endsection
