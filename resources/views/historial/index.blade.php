@extends('layouts.app')
@section('title', 'Historial financiero - Smart Ahorro')
@section('page-title', 'Historial financiero')
@section('page-subtitle', 'Consulta movimientos, operaciones de ahorro y ajustes registrados.')
@section('content')
  @php
    $f = $datos['filtros']; $t = $datos['totales'];
    $dinero = fn($v) => $v === null ? 'No determinado' : '$ '.number_format($v, 2, ',', '.');
    $cat = $f['sinClasificar'] ? 'sin' : ($f['categoriaId'] === null ? '' : (string)$f['categoriaId']);
    // Solo presentación: ícono y color de cada tipo de registro y de cada total.
    $iconoTipo = ['INGRESO'=>['fa-arrow-trend-up','ingreso'],'GASTO'=>['fa-arrow-trend-down','gasto'],'NORMAL'=>['fa-piggy-bank','ahorro'],'DEVOLUCION'=>['fa-rotate-left','devolucion'],'REVERSION_APORTE'=>['fa-arrow-rotate-left','devolucion'],'COMPENSACION_DEVOLUCION'=>['fa-right-left','ahorro'],'SALDO_INICIAL'=>['fa-seedling','ahorro'],'AJUSTE_INICIAL_AUMENTO'=>['fa-circle-arrow-up','ahorro'],'AJUSTE_INICIAL_DISMINUCION'=>['fa-circle-arrow-down','devolucion'],'VERSION_PLAN'=>['fa-calendar-check','plan'],'SALDO_INICIAL_DISPONIBLE'=>['fa-wallet','saldo'],'AJUSTE_SALDO_INICIAL'=>['fa-sliders','saldo']];
    $estiloTotal = ['ingresos'=>['fa-arrow-trend-up','ingresos'],'gastos'=>['fa-arrow-trend-down','gastos'],'balance'=>['fa-scale-balanced','balance'],'aportesNuevos'=>['fa-circle-plus','fijos'],'devoluciones'=>['fa-rotate-left','variables'],'transferenciasNetasAReserva'=>['fa-right-left','balance'],'variacionReservaDeclarada'=>['fa-chart-line','fijos'],'saldoInicialOriginalRegistrado'=>['fa-wallet','proporcion'],'diferenciaAjustesSaldoInicial'=>['fa-sliders','sinclasificar']];
  @endphp
  <div class="finanzas-secciones analisis reportes historial">
  <x-card titulo="Filtros del historial" class="analisis-periodo">
    <x-slot:acciones>
      <div class="analisis-chips">
        <span class="dashboard-chip analisis-chip-estado"><i class="fa-regular fa-calendar" aria-hidden="true"></i> {{ $datos['inicio'] }} <i class="fa-solid fa-arrow-right-long" aria-hidden="true"></i> {{ $datos['fin'] }}</span>
        <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
          <p>Período: {{ $datos['inicio'] }} a {{ $datos['fin'] }} · Corte: {{ str_replace('T',' ',$datos['cortePeriodo']) }} · Colombia · COP</p>
          @if($datos['incluyeDiaEnCurso'])<p>El día actual está incompleto; el resultado corresponde a la hora de corte.</p>@endif
          <p>La categoría se aplica únicamente cuando seleccionas Todos o Gasto.</p>
        </div></details>
      </div>
    </x-slot:acciones>
    <form data-date-range method="GET" action="{{ route('historial.index') }}" class="finanzas-filtros">
      <div class="campo"><label for="inicio"><i class="fa-regular fa-calendar" aria-hidden="true"></i> Desde</label><input type="date" id="inicio" name="inicio" min="1000-01-01" max="{{ $hoy }}" value="{{ $datos['inicio'] }}" required></div>
      <div class="campo"><label for="fin"><i class="fa-regular fa-calendar-check" aria-hidden="true"></i> Hasta</label><input type="date" id="fin" name="fin" min="1000-01-01" max="{{ $hoy }}" value="{{ $datos['fin'] }}" required></div>
      <div class="campo"><label for="tipo"><i class="fa-solid fa-layer-group" aria-hidden="true"></i> Tipo de registro</label><select name="tipo" id="tipo">
        <option value="">Todos</option>
        @foreach($tipos as $k=>$nombre)<option value="{{ $k }}" @selected($f['tipo']===$k)>{{ $nombre }}</option>@endforeach
      </select></div>
      <div class="campo"><label for="categoriaId"><i class="fa-solid fa-tag" aria-hidden="true"></i> Categoría (solo gastos)</label><select name="categoriaId" id="categoriaId">
        <option value="">Todas</option><option value="sin" @selected($cat==='sin')>Sin clasificar</option>
        @foreach($categorias as $c)<option value="{{ $c['id'] }}" @selected($cat===(string)$c['id'])>{{ $c['nombreCategoria'] }}</option>@endforeach
      </select></div>
      <div class="campo"><label for="tamano"><i class="fa-solid fa-list-ol" aria-hidden="true"></i> Registros por página (1–50)</label><input type="number" name="tamano" id="tamano" min="1" max="50" value="{{ $datos['tamano'] }}" required></div>
      <div class="finanzas-acciones">
        <button type="submit" class="btn-primario btn-gradiente"><i class="fa-solid fa-filter" aria-hidden="true"></i> Filtrar</button>
        <a class="btn-secundario" href="{{ route('historial.index') }}"><i class="fa-regular fa-calendar" aria-hidden="true"></i> Mes actual</a>
      </div>
    </form>
    @php($descarga = \Illuminate\Support\Arr::except($enlaces,['pagina','tamano']))
    <div class="reportes-exportar">
    <a class="btn-secundario reportes-btn-icono reportes-btn-pdf" title="Descargar PDF" href="{{ route('historial.exportar',['formato'=>'pdf']+$descarga) }}"><i class="fa-solid fa-file-pdf" aria-hidden="true"></i><span class="reportes-oculto">Descargar PDF</span></a>
    <a class="btn-secundario reportes-btn-icono reportes-btn-excel" title="Descargar Excel" href="{{ route('historial.exportar',['formato'=>'xlsx']+$descarga) }}"><i class="fa-solid fa-file-excel" aria-hidden="true"></i><span class="reportes-oculto">Descargar Excel</span></a>
    <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
    <p>Exporta todos los registros filtrados (máximo 500), no solo la página visible. Se consultan nuevamente al descargar.</p>
    </div></details>
    </div>
  </x-card>
  <div class="finanzas-grid historial-totales">
    @foreach(['ingresos'=>'Ingresos registrados','gastos'=>'Gastos registrados','balance'=>'Balance registrado','aportesNuevos'=>'Aportes nuevos','devoluciones'=>'Devoluciones','transferenciasNetasAReserva'=>'Transferencias netas a reserva','variacionReservaDeclarada'=>'Variación de reserva declarada','saldoInicialOriginalRegistrado'=>'Saldo inicial original (si está incluido)','diferenciaAjustesSaldoInicial'=>'Diferencia de ajustes del saldo inicial'] as $k=>$nombre)
      <x-card class="analisis-indicador analisis-indicador-{{ $estiloTotal[$k][1] }} historial-total"><p class="historial-total-nombre"><i class="fa-solid {{ $estiloTotal[$k][0] }}" aria-hidden="true"></i> {{ $nombre }}</p><p class="finanzas-importe">{{ $dinero($t[$k]) }}</p></x-card>
    @endforeach
  </div>
  <x-card titulo="Totales del filtro completo" class="historial-conteos">
    <x-slot:acciones>
      <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
        <p>El balance registrado es ingresos menos gastos filtrados; no equivale al saldo disponible. Las operaciones internas de ahorro no son ingresos ni gastos. Los planes representan compromisos de planificación.</p>
        @if($t['registrosSinHora']>0)<p>Hay {{ $t['registrosSinHora'] }} registros sin hora conocida; su orden dentro del día no representa una hora real.</p>@endif
      </div></details>
    </x-slot:acciones>
    <p class="reportes-conteo-metas">
      <span class="reportes-conteo historial-conteo-ingreso" title="Ingresos"><i class="fa-solid fa-arrow-trend-up" aria-hidden="true"></i><span class="reportes-oculto">Ingresos:</span> {{ $t['cantidadIngresos'] }}</span><span class="reportes-oculto"> · </span>
      <span class="reportes-conteo historial-conteo-gasto" title="Gastos"><i class="fa-solid fa-arrow-trend-down" aria-hidden="true"></i><span class="reportes-oculto">Gastos:</span> {{ $t['cantidadGastos'] }}</span><span class="reportes-oculto"> · </span>
      <span class="reportes-conteo reportes-conteo-progreso" title="Registros de aportes"><i class="fa-solid fa-piggy-bank" aria-hidden="true"></i><span class="reportes-oculto">Registros de aportes:</span> {{ $t['cantidadAportes'] }}</span><span class="reportes-oculto"> · </span>
      <span class="reportes-conteo historial-conteo-plan" title="Versiones de planes"><i class="fa-solid fa-calendar-check" aria-hidden="true"></i><span class="reportes-oculto">Versiones de planes:</span> {{ $t['cantidadVersionesPlan'] }}</span><span class="reportes-oculto"> · </span>
      <span class="reportes-conteo reportes-conteo-canceladas" title="Ajustes del saldo inicial"><i class="fa-solid fa-sliders" aria-hidden="true"></i><span class="reportes-oculto">Ajustes del saldo inicial:</span> {{ $t['cantidadAjustesSaldoInicial'] }}</span>
    </p>
    @if($t['aportesConOrigenInconsistente']>0)<x-alerta tipo="error">Existen {{ $t['aportesConOrigenInconsistente'] }} aportes con origen inconsistente. Los importes netos de ahorro no pueden determinarse.</x-alerta>@endif
  </x-card>
  <x-card titulo="Registros financieros" class="historial-registros">
    <x-slot:acciones>
      <span class="reportes-conteo reportes-conteo-progreso" title="registros que coinciden con los filtros"><i class="fa-solid fa-receipt" aria-hidden="true"></i> {{ $datos['totalRegistros'] }}</span>
      <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
        <p>{{ $datos['totalRegistros'] }} registros que coinciden con los filtros. Los totales no se limitan a esta página.</p>
      </div></details>
    </x-slot:acciones>
    <div class="tabla-desplazable finanzas-tabla" role="region" aria-label="Registros del historial financiero" tabindex="0">
      <table class="tabla-lista">
        <thead><tr><th scope="col">Fecha y hora</th><th scope="col">Tipo y referencia</th><th scope="col">Detalle y trazabilidad</th><th scope="col">Importe registrado</th></tr></thead>
        <tbody>
        @forelse($datos['registros'] as $r)
          <tr>
            <td class="historial-fecha"><span><i class="fa-regular fa-calendar" aria-hidden="true"></i> {{ $r['fecha'] }}</span><br><small><i class="fa-regular fa-clock" aria-hidden="true"></i> {{ $r['hora'] ?? ($r['fuente']==='PLAN'?'Fecha de inicio':'Hora desconocida') }}</small></td>
            <td><span class="historial-tipo historial-tipo-{{ $iconoTipo[strtoupper($r['tipo'])][1] ?? 'saldo' }}"><i class="fa-solid {{ $iconoTipo[strtoupper($r['tipo'])][0] ?? 'fa-circle' }}" aria-hidden="true"></i> {{ $tipos[strtoupper($r['tipo'])] }}</span><br><small class="historial-ref">{{ $r['fuente'] }} #{{ $r['id'] }}</small></td>
            <td class="historial-detalle" style="overflow-wrap:anywhere;min-width:160px;">
              @if($r['descripcion']!==null) <div>{{ $r['descripcion'] }}</div>@endif
              @if($r['origenIngreso']!==null)<div><i class="fa-solid fa-building-columns" aria-hidden="true" title="Origen"></i> <span class="reportes-oculto">Origen:</span> {{ $r['origenIngreso'] }}</div>@endif
              @if($r['categoria']!==null)<div><i class="fa-solid fa-tag" aria-hidden="true" title="Categoría"></i> <span class="reportes-oculto">Categoría:</span> {{ $r['categoria'] }} · {{ $r['tipoGasto'] }}</div>@endif
              @if($r['metaId']!==null)<div><i class="fa-solid fa-bullseye" aria-hidden="true"></i> Meta #{{ $r['metaId'] }}: {{ $r['metaNombre'] }}</div>@endif
              @if($r['aporteOrigenId']!==null)<div><i class="fa-solid fa-link" aria-hidden="true"></i> Aporte de origen #{{ $r['aporteOrigenId'] }} · {{ $r['tipoAporteOrigen'] }}</div>@endif
              @if($r['cuotaId']!==null)<div><i class="fa-solid fa-list-check" aria-hidden="true"></i> Cuota #{{ $r['cuotaId'] }}</div>@endif
              @if($r['motivo']!==null)<div><i class="fa-solid fa-comment" aria-hidden="true" title="Motivo"></i> <span class="reportes-oculto">Motivo:</span> {{ $r['motivo'] }}</div>@endif
              @if($r['usuarioResponsableId']!==null)<div><i class="fa-solid fa-user" aria-hidden="true"></i> Responsable #{{ $r['usuarioResponsableId'] }}</div>@endif
              @if($r['fuente']==='PLAN')<div><i class="fa-solid fa-repeat" aria-hidden="true" title="Frecuencia"></i> <span class="reportes-oculto">Frecuencia:</span> {{ $r['frecuencia'] }} · Estado actual: {{ $r['estadoPlanActual'] }}</div><div><i class="fa-solid fa-flag-checkered" aria-hidden="true" title="Fin previsto"></i> <span class="reportes-oculto">Fin previsto:</span> {{ $r['fechaFinPlan'] }}</div>@endif
            </td>
            <td class="historial-importe historial-importe-{{ $iconoTipo[strtoupper($r['tipo'])][1] ?? 'saldo' }}">
              @if($r['fuente']==='PLAN')
                {{ $dinero($r['montoPeriodico']) }}<br><small>Monto periódico, no desembolso</small>
              @elseif($r['fuente']==='AJUSTE_SALDO_INICIAL')
                {{ $dinero($r['montoAnterior']) }} → {{ $dinero($r['montoNuevo']) }}
              @else
                {{ $dinero($r['monto']) }}
              @endif
            </td>
          </tr>
        @empty
          <tr><td colspan="4"><div class="analisis-vacio"><i class="fa-solid fa-folder-open" aria-hidden="true"></i><p>No hay registros en esta página para los filtros seleccionados.</p></div></td></tr>
        @endforelse
        </tbody>
      </table>
    </div>
    <nav aria-label="Paginación del historial" class="paginacion-simple">
      @if($datos['pagina']>1)<a class="btn-secundario" href="{{ route('historial.index',$enlaces+['pagina'=>max(1,min($datos['pagina']-1,max(1,$datos['totalPaginas'])))]) }}" rel="prev"><i class="fa-solid fa-chevron-left" aria-hidden="true"></i> Anterior</a>@endif
      <span class="pagina-actual"><i class="fa-regular fa-file-lines" aria-hidden="true"></i> Página {{ $datos['totalPaginas']===0?0:$datos['pagina'] }} de {{ $datos['totalPaginas'] }}</span>
      @if($datos['pagina']<$datos['totalPaginas'])<a class="btn-secundario" href="{{ route('historial.index',$enlaces+['pagina'=>$datos['pagina']+1]) }}" rel="next">Siguiente <i class="fa-solid fa-chevron-right" aria-hidden="true"></i></a>@endif
      @if($datos['pagina']>$datos['totalPaginas'] && $datos['totalPaginas']>0)<a class="btn-secundario" href="{{ route('historial.index',$enlaces+['pagina'=>1]) }}"><i class="fa-solid fa-backward-step" aria-hidden="true"></i> Primera página</a>@endif
    </nav>
  </x-card>
  </div>
@endsection
