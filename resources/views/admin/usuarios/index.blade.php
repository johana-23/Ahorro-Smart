@extends('layouts.app')
@section('title', 'Usuarios | Smart Ahorro')
@section('page-title', 'Administración de usuarios')
@section('page-subtitle', 'Consulta de cuentas, estados y roles asignados')
@section('content')
    <x-card titulo="Buscar usuarios">
        <form method="GET" action="{{ route('admin.usuarios.index') }}">
            <div class="finanzas-grid">
                <div class="campo"><label for="busqueda">Nombre o correo</label><input id="busqueda" name="busqueda" maxlength="255" value="{{ $filtros['busqueda'] }}"></div>
                <div class="campo"><label for="activo">Estado</label><select id="activo" name="activo">
                    <option value="" @selected($filtros['activo'] === '')>Todos</option>
                    <option value="1" @selected((string)$filtros['activo'] === '1')>Activos</option>
                    <option value="0" @selected((string)$filtros['activo'] === '0')>Inactivos</option>
                </select></div>
                <div class="campo"><label for="rol">Código de rol</label><input id="rol" name="rol" maxlength="50" pattern="[A-Za-z][A-Za-z0-9_]*" value="{{ $filtros['rol'] }}" placeholder="USUARIO"></div>
            </div>
            <button class="btn-primario" type="submit">Buscar</button>
            <a class="btn-secundario" href="{{ route('admin.usuarios.index') }}">Limpiar filtros</a>
        </form>
    </x-card>
    <x-card titulo="Cuentas registradas">
        <p>Total de resultados: {{ $total }}</p>
        <div class="tabla-desplazable finanzas-tabla" role="region" aria-label="Usuarios registrados" tabindex="0">
            <table class="tabla-lista">
                <thead><tr><th scope="col">ID</th><th scope="col">Nombre</th><th scope="col">Correo</th><th scope="col">Estado</th><th scope="col">Roles</th><th scope="col">Acción</th></tr></thead>
                <tbody>
                    @forelse($usuarios as $usuario)
                    <tr><td>{{ $usuario['id'] }}</td><td>{{ $usuario['nombre'] }}</td><td>{{ $usuario['email'] }}</td><td>{{ $usuario['activo'] ? 'Activo' : 'Inactivo' }}</td>
                        <td>@forelse($usuario['roles'] as $rol)<div>{{ $rol['codigo'] }}{{ $rol['activo'] ? '' : ' (inactivo)' }}</div>@empty Sin roles @endforelse</td>
                        <td><a class="btn-secundario" href="{{ route('admin.usuarios.show', $usuario['id']) }}">Ver detalle</a></td></tr>
                    @empty
                    <tr><td colspan="6">No se encontraron usuarios.</td></tr>
                    @endforelse
                </tbody>
            </table>
        </div>
        <nav class="paginacion-simple" aria-label="Paginación de usuarios">
            @if($pagina > 1)<a class="btn-secundario" rel="prev" href="{{ route('admin.usuarios.index', $filtros + ['pagina'=>max(1,min($pagina-1,max(1,$paginas)))]) }}">Anterior</a>@endif
            <span>Página {{ $paginas === 0 ? 0 : $pagina }} de {{ $paginas }}</span>
            @if($pagina < $paginas && $pagina < 107374183)<a class="btn-secundario" rel="next" href="{{ route('admin.usuarios.index', $filtros + ['pagina'=>$pagina+1]) }}">Siguiente</a>@endif
        </nav>
    </x-card>
@endsection
