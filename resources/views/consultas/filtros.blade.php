@php
    $tiposSeleccionados = $filtros['tipos'] ?? [];
    if (empty($tiposSeleccionados) && !empty($filtros['tipo'])) $tiposSeleccionados = [$filtros['tipo']];
    $categoriasSeleccionadas = $filtros['categorias'] ?? [];
    if (isset($filtros['categoriaId'])) $categoriasSeleccionadas[] = $filtros['categoriaId'];
    $sinCategoria = ($filtros['incluirSinClasificar'] ?? false) || ($filtros['sinClasificar'] ?? false);
    if (empty($tiposSeleccionados) && (isset($filtros['categoriaId']) || ($filtros['sinClasificar'] ?? false))) $tiposSeleccionados = ['GASTO'];
    $categoriasFiltro = $opciones['categorias'] ?? [];
    $metasFiltro = $opciones['metas'] ?? [];
    $listasFiltro = [
        ['tipos','Tipos de registro',\App\Services\Api\HistorialApiService::TIPOS,$tiposSeleccionados],
        ['tiposGasto','Tipo de gasto',\App\Support\FiltrosConsultaFinanciera::GASTOS,$filtros['tiposGasto'] ?? []],
        ['estadosMeta','Estado actual de metas',\App\Support\FiltrosConsultaFinanciera::METAS,$filtros['estadosMeta'] ?? []],
        ['estadosPlan','Estado actual de planes',\App\Support\FiltrosConsultaFinanciera::PLANES,$filtros['estadosPlan'] ?? []],
    ];
    $activos = count($tiposSeleccionados) + count($categoriasSeleccionadas) + (int)$sinCategoria;
    foreach (['tiposGasto','metas','estadosMeta','estadosPlan'] as $k) $activos += count($filtros[$k] ?? []);
    foreach (['origen','buscar','montoMin','montoMax'] as $k) $activos += (int)isset($filtros[$k]);
    if (($filtros['orden'] ?? 'recientes') !== 'recientes') $activos++;
@endphp
<details class="consulta-multi" @if($activos > 0) open @endif>
    <summary><i class="fa-solid fa-sliders" aria-hidden="true"></i><span>Filtros avanzados</span><span class="consulta-contador">{{ $activos }} seleccionados</span></summary>
    <p class="consulta-ayuda">Selecciona varias opciones de un mismo grupo. Los filtros de categoría y tipo de gasto se aplican a gastos; el origen, a ingresos; las metas y sus estados, a aportes y planes. Para excluir otros tipos de registro, selecciónalos expresamente. Sin selección, se incluyen todos.</p>
    <div class="consulta-grid">
        @foreach($listasFiltro as [$clave,$titulo,$opcionesLista,$seleccion])
            <fieldset class="consulta-grupo @if($clave === 'tipos') consulta-ancho @endif">
                <legend>{{ $titulo }}</legend>
                <div class="consulta-opciones">
                    @foreach($opcionesLista as $valor=>$etiqueta)
                        <label class="consulta-opcion"><input type="checkbox" name="{{ $clave }}[]" value="{{ $valor }}" @checked(in_array($valor,$seleccion,true))><span>{{ $etiqueta }}</span></label>
                    @endforeach
                </div>
            </fieldset>
        @endforeach
        <fieldset class="consulta-grupo consulta-ancho">
            <legend>Categorías de gastos</legend>
            <div class="consulta-opciones">
                <label class="consulta-opcion"><input type="checkbox" name="incluirSinClasificar" value="true" @checked($sinCategoria)><span>Sin clasificar</span></label>
                @foreach($categoriasFiltro as $categoria)
                    <label class="consulta-opcion"><input type="checkbox" name="categorias[]" value="{{ $categoria['id'] }}" @checked(in_array($categoria['id'],$categoriasSeleccionadas,true))><span>{{ $categoria['nombre'] }}</span></label>
                @endforeach
            </div>
        </fieldset>
        <fieldset class="consulta-grupo consulta-ancho">
            <legend>Metas de ahorro</legend>
            <div class="consulta-opciones consulta-opciones-scroll">
                @forelse($metasFiltro as $meta)
                    <label class="consulta-opcion"><input type="checkbox" name="metas[]" value="{{ $meta['id'] }}" @checked(in_array($meta['id'],$filtros['metas'] ?? [],true))><span>{{ $meta['nombre'] }}</span></label>
                @empty
                    <span class="consulta-ayuda">No hay metas disponibles.</span>
                @endforelse
            </div>
        </fieldset>
        <div class="campo"><label for="origen">Origen de ingreso (contiene)</label><input type="text" id="origen" name="origen" maxlength="100" value="{{ $filtros['origen'] ?? '' }}" placeholder="Ej. salario"></div>
        <div class="campo"><label for="buscar">Buscar descripción, motivo o meta</label><input type="search" id="buscar" name="buscar" maxlength="200" value="{{ $filtros['buscar'] ?? '' }}" placeholder="Buscar registro"></div>
        <div class="campo"><label for="montoMin">Monto mínimo (COP)</label><input type="number" id="montoMin" name="montoMin" min="0" max="9999999999.99" step="0.01" value="{{ $filtros['montoMin'] ?? '' }}" placeholder="Sin mínimo"></div>
        <div class="campo"><label for="montoMax">Monto máximo (COP)</label><input type="number" id="montoMax" name="montoMax" min="0" max="9999999999.99" step="0.01" value="{{ $filtros['montoMax'] ?? '' }}" placeholder="Sin máximo"></div>
        <div class="campo"><label for="orden">Orden de los registros</label><select id="orden" name="orden">@foreach(\App\Support\FiltrosConsultaFinanciera::ORDEN as $k=>$v)<option value="{{ $k }}" @selected(($filtros['orden'] ?? 'recientes') === $k)>{{ $v }}</option>@endforeach</select></div>
        <p class="consulta-ayuda">En planes se compara el monto periódico; en ajustes del saldo, la diferencia absoluta. El orden afecta el detalle, no el orden cronológico de las gráficas.</p>
    </div>
</details>
