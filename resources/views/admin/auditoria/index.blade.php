@extends('layouts.app')
@section('title', 'Auditoría | Smart Ahorro')
@section('page-title', 'Auditoría administrativa')
@section('page-subtitle', 'Historial de operaciones administrativas · Solo lectura')
@section('content')
    <x-card titulo="Filtrar eventos">
        <form method="GET" action="{{ route('admin.auditoria.index') }}">
            <div class="finanzas-grid">
                <div class="campo"><label for="actorId">ID del actor</label><input type="number" min="1" id="actorId" name="actorId" value="{{ $filtros['actorId'] }}"></div>
                <div class="campo"><label for="accion">Acción</label><input id="accion" name="accion" maxlength="60" value="{{ $filtros['accion'] }}" placeholder="ROL_CREADO"></div>
                <div class="campo"><label for="objetivoTipo">Tipo de objetivo</label><input id="objetivoTipo" name="objetivoTipo" maxlength="40" value="{{ $filtros['objetivoTipo'] }}" placeholder="USUARIO"></div>
                <div class="campo"><label for="objetivoId">ID del objetivo</label><input type="number" min="1" id="objetivoId" name="objetivoId" value="{{ $filtros['objetivoId'] }}"></div>
                <div class="campo"><label for="desde">Desde (UTC)</label><input type="datetime-local" step="1" id="desde" name="desde" value="{{ $filtros['desde'] }}"></div>
                <div class="campo"><label for="hasta">Hasta (UTC)</label><input type="datetime-local" step="1" id="hasta" name="hasta" value="{{ $filtros['hasta'] }}"></div>
                <div class="campo"><label for="resultado">Resultado</label><input id="resultado" name="resultado" maxlength="20" value="{{ $filtros['resultado'] }}" placeholder="EXITOSO"></div>
            </div>
            <p>Las fechas se interpretan en UTC (Colombia: UTC−5). Ambos límites son inclusivos.</p>
            <button type="submit" class="btn-primario">Buscar</button>
            <a class="btn-secundario" href="{{ route('admin.auditoria.index') }}">Limpiar filtros</a>
        </form>
    </x-card>
    <x-card titulo="Eventos registrados">
        <p>Total de resultados: {{ $total }}</p>
        <div class="tabla-desplazable finanzas-tabla" role="region" aria-label="Eventos de auditoría" tabindex="0">
            <table class="tabla-lista">
                <thead><tr><th scope="col">ID</th><th scope="col">Fecha UTC</th><th scope="col">Actor</th><th scope="col">Acción</th><th scope="col">Objetivo</th><th scope="col">Resultado</th><th scope="col">Detalle</th></tr></thead>
                <tbody>
                @forelse($eventos as $evento)
                    <tr>
                        <td>{{ $evento['id'] }}</td><td>{{ $evento['fecha'] }}</td><td>{{ $evento['actorId'] ?? 'Sistema' }}</td>
                        <td>{{ $evento['accion'] }}</td><td>{{ $evento['objetivoTipo'] }} #{{ $evento['objetivoId'] }}</td><td>{{ $evento['resultado'] }}</td>
                        <td><details><summary>Ver detalle</summary>
                            <p>Origen: {{ $evento['origen'] }}</p><p>Motivo: {{ $evento['motivo'] ?? 'Sin motivo registrado' }}</p>
                            @foreach(['antes'=>'Antes','despues'=>'Después'] as $campo=>$titulo)
                                <p><strong>{{ $titulo }}</strong></p>
                                @if($evento[$campo] === null)<p>Sin estado registrado</p>
                                @else
                                    <pre style="white-space:pre-wrap;overflow-wrap:anywhere">{{ json_encode((object)$evento[$campo], JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES) }}</pre>
                                @endif
                            @endforeach
                        </details></td>
                    </tr>
                @empty
                    <tr><td colspan="7">No se encontraron eventos.</td></tr>
                @endforelse
                </tbody>
            </table>
        </div>
        <nav class="paginacion-simple" aria-label="Paginación de auditoría">
            @if($pagina > 1)<a class="btn-secundario" rel="prev" href="{{ route('admin.auditoria.index', $filtros + ['pagina'=>max(1,min($pagina-1,max(1,$paginas)))]) }}">Anterior</a>@endif
            <span>Página {{ $paginas === 0 ? 0 : $pagina }} de {{ $paginas }}</span>
            @if($pagina < $paginas && $pagina < 107374183)<a class="btn-secundario" rel="next" href="{{ route('admin.auditoria.index', $filtros + ['pagina'=>$pagina+1]) }}">Siguiente</a>@endif
        </nav>
    </x-card>
@endsection
