@extends('layouts.app')
@section('title', 'Categorías | Smart Ahorro')
@section('page-title', 'Administración de categorías')
@section('page-subtitle', 'Catálogo compartido de gastos')
@section('content')
    <x-card titulo="Crear categoría">
        <form method="POST" action="{{ route('admin.categorias.store') }}" data-rbac-crear-categoria>
            @csrf
            <div class="campo"><label for="nueva-nombre">Nombre</label><input id="nueva-nombre" name="nombre" required maxlength="50"></div>
            <div class="campo"><label for="nueva-descripcion">Descripción (opcional)</label><textarea id="nueva-descripcion" name="descripcion" maxlength="200" rows="2"></textarea></div>
            <div class="campo"><label for="nueva-motivo">Motivo</label><textarea id="nueva-motivo" name="motivo" required maxlength="255" rows="2"></textarea></div>
            <p>La nueva categoría comienza activa.</p>
            <button class="btn-primario" type="submit">Crear categoría</button>
        </form>
    </x-card>
    <x-card titulo="Categorías registradas">
        <p>Las categorías inactivas no se ofrecen para gastos nuevos. Los gastos existentes conservan su categoría histórica. No se puede renombrar una categoría con gastos asociados.</p>
        <div class="tabla-desplazable finanzas-tabla" role="region" aria-label="Categorías registradas" tabindex="0">
            <table class="tabla-lista">
                <thead><tr><th scope="col">Nombre</th><th scope="col">Descripción</th><th scope="col">Estado</th><th scope="col">Acción</th></tr></thead>
                <tbody>
                    @forelse($categorias as $categoria)
                        <tr>
                            <td>{{ $categoria['nombre'] }}</td>
                            <td>{{ $categoria['descripcion'] ?? 'Sin descripción' }}</td>
                            <td>{{ $categoria['activa'] ? 'Activa' : 'Inactiva' }}</td>
                            <td><a class="btn-secundario" href="#categoria-{{ $categoria['id'] }}">Editar</a></td>
                        </tr>
                    @empty
                        <tr><td colspan="4">No se encontraron categorías.</td></tr>
                    @endforelse
                </tbody>
            </table>
        </div>
    </x-card>
    @foreach($categorias as $categoria)
        <x-card :titulo="'Editar: '.$categoria['nombre']" :id="'categoria-'.$categoria['id']">
            <form method="POST" action="{{ route('admin.categorias.update',$categoria['id']) }}" data-rbac-editar-categoria>
                @csrf
                @method('PATCH')
                <div class="campo"><label for="nombre-{{ $categoria['id'] }}">Nombre</label><input id="nombre-{{ $categoria['id'] }}" name="nombre" required maxlength="50" value="{{ $categoria['nombre'] }}"></div>
                <div class="campo"><label for="descripcion-{{ $categoria['id'] }}">Descripción</label><textarea id="descripcion-{{ $categoria['id'] }}" name="descripcion" maxlength="200" rows="2">{{ $categoria['descripcion'] }}</textarea></div>
                <div class="campo"><label for="activa-{{ $categoria['id'] }}">Estado</label><select id="activa-{{ $categoria['id'] }}" name="activa"><option value="1" @selected($categoria['activa'])>Activa</option><option value="0" @selected(!$categoria['activa'])>Inactiva</option></select></div>
                <div class="campo"><label for="motivo-{{ $categoria['id'] }}">Motivo del cambio</label><textarea id="motivo-{{ $categoria['id'] }}" name="motivo" required maxlength="255" rows="2"></textarea></div>
                <button class="btn-primario" type="submit">Guardar cambios</button>
            </form>
        </x-card>
    @endforeach
@endsection
