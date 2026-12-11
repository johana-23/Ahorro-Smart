@php
    $seccionesConsulta = \App\Services\ExportacionFinancieraService::secciones($esReporte);
@endphp
<details class="consulta-multi consulta-exportacion">
    <summary><i class="fa-solid fa-file-export" aria-hidden="true"></i><span>Personalizar exportación</span></summary>
    <p class="consulta-ayuda">Usa los filtros ya aplicados, no los cambios aún sin consultar. La sección Consulta siempre se incluye. Los totales corresponden al filtro completo, aunque elijas menos secciones.</p>
    <form method="GET" action="{{ route($rutaExportar,['formato'=>'pdf']) }}">
        @foreach($descarga as $k=>$v)
            <input type="hidden" name="{{ $k }}" value="{{ $v }}">
        @endforeach
        <input type="hidden" name="personalizar" value="true">
        <fieldset class="consulta-grupo">
            <legend>Contenido del documento</legend>
            <div class="consulta-opciones">
                @foreach($seccionesConsulta as $k=>$v)
                    <label class="consulta-opcion"><input type="checkbox" name="secciones[]" value="{{ $k }}" @checked($k !== 'graficas')><span>{{ $v }}</span></label>
                @endforeach
            </div>
        </fieldset>
        <div class="finanzas-acciones">
            <button type="submit" class="btn-secundario reportes-btn-pdf"><i class="fa-solid fa-file-pdf" aria-hidden="true"></i> Exportar PDF personalizado</button>
            <button type="submit" formaction="{{ route($rutaExportar,['formato'=>'xlsx']) }}" class="btn-secundario reportes-btn-excel"><i class="fa-solid fa-file-excel" aria-hidden="true"></i> Exportar Excel personalizado</button>
        </div>
    </form>
</details>
