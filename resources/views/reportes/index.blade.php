@extends('layouts.app')
@section('title', 'Reportes financieros - Smart Ahorro')
@section('page-title', 'Reportes financieros')
@section('page-subtitle', 'Visualiza tus movimientos registrados y el estado de tus ahorros.')
@section('content')
@php
  $a=$datos['resumen']; $c=$a['contextoActual']; $cap=$c['capacidadAhorro'];
  $f=$datos['filtros'] ?? ['tipo'=>null,'categoriaId'=>null,'sinClasificar'=>false];
  $descarga=$enlaces;
  $s=$datos['ahorro']; $r=$s['reservaActual']; $mov=$s['movimientosPeriodo'];
  $dinero=fn($v)=>$v===null?'No determinado':'$'.number_format($v,2,',','.').' COP';
  $porcentaje=fn($v)=>$v===null?'No determinado':number_format($v,1,',','.').' %';
  $fechaHora=fn($v)=>str_replace('T',' ',$v);
  $estado=['SIN_MOVIMIENTOS'=>'Sin movimientos registrados','SOLO_INGRESOS'=>'Solo ingresos registrados','SOLO_GASTOS'=>'Solo gastos registrados','CON_MOVIMIENTOS'=>'Ingresos y gastos registrados'];
  $estadoCap=['INCOMPLETA'=>'Perfil incompleto','POSITIVA'=>'Positiva','CERO'=>'Igual a cero','NEGATIVA'=>'Negativa'];
  $estadosMeta=['en_progreso'=>'En progreso','cumplida'=>'Cumplida','cancelada'=>'Cancelada'];
  $estadosPlan=['activo'=>'Activo','pausado'=>'Pausado','finalizado'=>'Finalizado','cumplido'=>'Cumplido'];
  $tipos=\App\Services\Api\HistorialApiService::TIPOS;
  $nombresMeta=array_column($s['metas'],'nombre','id');
  // Escalas de dibujo solamente: no se recalculan los indicadores financieros.
  $maxMes=1; $maxBalance=1;
  foreach($datos['meses'] as $m){$maxMes=max($maxMes,$m['ingresos'],$m['gastos']);$maxBalance=max($maxBalance,abs($m['balance']));}
  $maxTipo=max(1,$a['gastosFijos'],$a['gastosVariables']);
@endphp
<div class="finanzas-secciones analisis reportes">
  <x-card titulo="Filtros del reporte" class="analisis-periodo">
    <x-slot:acciones>
      <div class="analisis-chips">
        <span class="dashboard-chip analisis-chip-estado"><i class="fa-solid fa-circle-check" aria-hidden="true"></i> {{ $estado[$a['estadoDatos']] }}</span>
        <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
          <p>{{ $estado[$a['estadoDatos']] }}. Corte: {{ $fechaHora($a['cortePeriodo']) }} (Colombia).</p>
          @if($a['incluyeDiaEnCurso'])<p>El último día está en curso. Los resultados son parciales.</p>@endif
          @if($a['movimientosSinHora']>0)<p class="finanzas-muted">{{ $a['movimientosSinHora'] }} movimientos no tienen hora registrada.</p>@endif
          <p class="finanzas-muted">El balance registrado no equivale al saldo disponible. Los valores reflejan lo registrado, no necesariamente todas las operaciones reales.</p>
        </div></details>
      </div>
    </x-slot:acciones>
    <form data-date-range action="{{ route('reportes.index') }}" method="GET">
      <div class="finanzas-grid analisis-fechas">
        <div class="campo"><label for="inicio">Fecha inicial</label><input type="date" name="inicio" id="inicio" min="1000-01-01" max="{{ $hoy }}" value="{{ $a['inicio'] }}" required></div>
        <div class="campo"><label for="fin">Fecha final</label><input type="date" name="fin" id="fin" min="1000-01-01" max="{{ $hoy }}" value="{{ $a['fin'] }}" required></div>
      </div>
      @include('consultas.filtros',['filtros'=>$f,'opciones'=>$datos['opciones'] ?? ['categorias'=>[],'metas'=>[]]])
      <div class="finanzas-acciones">
        <button type="submit" class="btn-gradiente"><i class="fa-solid fa-magnifying-glass" aria-hidden="true"></i> Aplicar filtros</button>
        <a href="{{ route('reportes.index') }}" class="btn-secundario"><i class="fa-regular fa-calendar" aria-hidden="true"></i> Limpiar filtros</a>
      </div>
    </form>
    <div class="reportes-exportar">
      @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_HISTORIAL'))
        <a class="btn-secundario reportes-btn-icono reportes-btn-historial" title="Ver historial del período" href="{{ route('historial.index',$descarga) }}"><i class="fa-solid fa-clock-rotate-left" aria-hidden="true"></i><span class="reportes-oculto">Ver historial del período</span></a>
      @endif
      <a class="btn-secundario reportes-btn-icono reportes-btn-pdf" title="Descargar PDF" href="{{ route('reportes.exportar',['formato'=>'pdf']+$descarga) }}"><i class="fa-solid fa-file-pdf" aria-hidden="true"></i><span class="reportes-oculto">Descargar PDF</span></a>
      <a class="btn-secundario reportes-btn-icono reportes-btn-excel" title="Descargar Excel" href="{{ route('reportes.exportar',['formato'=>'xlsx']+$descarga) }}"><i class="fa-solid fa-file-excel" aria-hidden="true"></i><span class="reportes-oculto">Descargar Excel</span></a>
      <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
        <p class="finanzas-muted">Incluye el reporte y el historial del período. Máximo 500 registros y 500 metas/versiones de planes en conjunto. Se consultan nuevamente al descargar.</p>
      </div></details>
    </div>
    @include('consultas.exportar',['rutaExportar'=>'reportes.exportar','esReporte'=>true,'descarga'=>$descarga])
    <p class="consulta-ayuda">Los movimientos y las gráficas del período respetan los filtros. El saldo disponible y la reserva global se mantienen como contexto actual. Las listas de metas y planes actuales se filtran por meta y estado, no por fecha del movimiento.</p>
  </x-card>
  @php
    // Solo presentación: color e icono de cada indicador.
    $estilosResumen = ['Ingresos registrados'=>['ingresos','fa-arrow-trend-up'],'Gastos registrados'=>['gastos','fa-arrow-trend-down'],'Balance registrado'=>['balance','fa-scale-balanced'],'Gastos fijos'=>['fijos','fa-file-invoice'],'Gastos variables'=>['variables','fa-bag-shopping'],'Gastos sin clasificar'=>['sinclasificar','fa-circle-question']];
  @endphp
  <x-card titulo="Resumen del período" class="analisis-resultados">
    <x-slot:acciones>
      <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
        <p>{{ $a['cantidadIngresos'] }} ingresos · {{ $a['cantidadGastos'] }} gastos · {{ $a['cantidadGastosSinClasificar'] }} gastos sin categoría.</p>
      </div></details>
    </x-slot:acciones>
    <div class="finanzas-grid analisis-indicadores">
      @foreach(['Ingresos registrados'=>$a['ingresos'],'Gastos registrados'=>$a['gastos'],'Balance registrado'=>$a['balance'],'Gastos fijos'=>$a['gastosFijos'],'Gastos variables'=>$a['gastosVariables'],'Gastos sin clasificar'=>$a['gastosSinClasificar']] as $label=>$valor)
        <dl class="analisis-indicador analisis-indicador-{{ $estilosResumen[$label][0] }}"><dt><i class="fa-solid {{ $estilosResumen[$label][1] }}" aria-hidden="true"></i> {{ $label }}</dt><dd>{{ $dinero($valor) }}</dd></dl>
      @endforeach
      <dl class="analisis-indicador analisis-indicador-proporcion"><dt><i class="fa-solid fa-chart-pie" aria-hidden="true"></i> Proporción variable</dt><dd>{{ $porcentaje($a['porcentajeVariable']) }}</dd></dl>
    </div>
  </x-card>
  <div class="analisis-fila reportes-fila-graficos">
  <x-card titulo="Ingresos, gastos y balance por mes" class="reportes-meses">
    <x-slot:acciones>
      <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
        <p class="finanzas-muted">Escala común para ingresos y gastos; escala independiente para la magnitud del balance. Los importes y signos se muestran junto a las barras.</p>
      </div></details>
    </x-slot:acciones>
    @if(count($datos['meses']))
      <div class="sa-chart-legend" aria-hidden="true"><span class="sa-legend-ingreso">Ingresos</span><span class="sa-legend-gasto">Gastos</span><small>Misma escala · COP</small></div>
      <div class="sa-chart-scroll" role="region" aria-label="Gráfica mensual de ingresos y gastos; valores exactos debajo" tabindex="0">
        <div class="sa-chart-months" style="--sa-meses: {{ max(1,count($datos['meses'])) }}" aria-hidden="true">
          @foreach($datos['meses'] as $m)
            <div class="sa-chart-month"><div class="sa-chart-pair"><span class="sa-chart-column sa-visual-ingreso" style="--sa-alto: {{ 100 * max(0,$m['ingresos']) / $maxMes }}%" title="Ingresos {{ $dinero($m['ingresos']) }}"></span><span class="sa-chart-column sa-visual-gasto" style="--sa-alto: {{ 100 * max(0,$m['gastos']) / $maxMes }}%" title="Gastos {{ $dinero($m['gastos']) }}"></span></div><span class="sa-chart-month-label">{{ $m['mes'] }}{{ $m['parcial']?' · Parcial':'' }}</span></div>
          @endforeach
        </div>
      </div>
    @endif
    <div class="reporte-barras">
      @foreach($datos['meses'] as $m)
        <div class="reporte-mes">
          <strong class="reportes-mes-titulo"><i class="fa-regular fa-calendar" aria-hidden="true"></i> {{ $m['mes'] }}{{ $m['parcial']?' · Parcial':'' }}</strong>
          <details class="dashboard-info reportes-info-mes"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel"><p class="finanzas-muted">{{ $m['inicio'] }} a {{ $m['fin'] }} · {{ $m['cantidadIngresos'] }} ingresos, {{ $m['cantidadGastos'] }} gastos</p></div></details>
          <div class="reporte-barra"><span title="Ingresos"><i class="fa-solid fa-arrow-trend-up reportes-punto-ingresos" aria-hidden="true"></i><span class="reportes-oculto">Ingresos</span></span><strong>{{ $dinero($m['ingresos']) }}</strong><progress class="finanzas-progreso reportes-progreso-ingresos" max="{{ $maxMes }}" value="{{ max(0,$m['ingresos']) }}" aria-label="Ingresos {{ $m['mes'] }}"></progress></div>
          <div class="reporte-barra"><span title="Gastos"><i class="fa-solid fa-arrow-trend-down reportes-punto-gastos" aria-hidden="true"></i><span class="reportes-oculto">Gastos</span></span><strong>{{ $dinero($m['gastos']) }}</strong><progress class="finanzas-progreso gastos" max="{{ $maxMes }}" value="{{ max(0,$m['gastos']) }}" aria-label="Gastos {{ $m['mes'] }}"></progress></div>
          <div class="reporte-barra"><span title="Balance {{ $m['balance']<0?'negativo':($m['balance']>0?'positivo':'igual a cero') }}"><i class="fa-solid fa-scale-balanced reportes-punto-balance" aria-hidden="true"></i><span class="reportes-oculto">Balance {{ $m['balance']<0?'negativo':($m['balance']>0?'positivo':'igual a cero') }}</span></span><strong>{{ $dinero($m['balance']) }}</strong><progress class="finanzas-progreso {{ $m['balance']<0?'negativo':'reportes-progreso-balance' }}" max="{{ $maxBalance }}" value="{{ abs($m['balance']) }}" aria-label="Magnitud del balance {{ $m['mes'] }}"></progress></div>
        </div>
      @endforeach
    </div>
  </x-card>
  <x-card titulo="Distribución de gastos" class="analisis-distribucion">
    @forelse($datos['categorias'] as $fila)
      <div class="reporte-barra">
        <span><strong>{{ $fila['nombre'] }}</strong> <small class="reportes-cantidad" title="{{ $fila['cantidad'] }} registros"><i class="fa-solid fa-receipt" aria-hidden="true"></i> {{ $fila['cantidad'] }}<span class="reportes-oculto"> registros</span></small></span><strong>{{ $dinero($fila['monto']) }} · {{ $porcentaje($fila['porcentaje']) }}</strong>
        @if($fila['porcentaje']!==null)<progress class="finanzas-progreso" max="100" value="{{ max(0,min(100,$fila['porcentaje'])) }}" aria-label="Distribución de {{ $fila['nombre'] }}"></progress>@endif
      </div>
    @empty
      <div class="analisis-vacio">
        <i class="fa-solid fa-chart-pie" aria-hidden="true"></i>
        <p>No hay gastos por categoría en el período seleccionado.</p>
      </div>
    @endforelse
    @if(count($datos['categorias']))
      <details class="reportes-desplegable"><summary title="Gastos fijos y variables por categoría"><i class="fa-solid fa-table" aria-hidden="true"></i><span class="reportes-oculto">Gastos fijos y variables por categoría</span><i class="fa-solid fa-chevron-down reportes-flecha" aria-hidden="true"></i></summary>
      <div class="tabla-desplazable finanzas-tabla" role="region" aria-label="Gastos fijos y variables por categoría" tabindex="0"><table class="tabla-lista"><thead><tr><th scope="col">Categoría</th><th scope="col">Fijos</th><th scope="col">Variables</th></tr></thead><tbody>
        @foreach($datos['categorias'] as $fila)<tr><th scope="row">{{ $fila['nombre'] }}</th><td>{{ $dinero($fila['gastosFijos']) }}</td><td>{{ $dinero($fila['gastosVariables']) }}</td></tr>@endforeach
      </tbody></table></div>
      </details>
    @endif
    <h4 class="reportes-subtitulo"><i class="fa-solid fa-layer-group" aria-hidden="true"></i> Gastos fijos y variables</h4>
    <div class="reporte-barra"><span title="Fijos"><i class="fa-solid fa-file-invoice reportes-punto-fijos" aria-hidden="true"></i><span class="reportes-oculto">Fijos</span></span><strong>{{ $dinero($a['gastosFijos']) }}</strong><progress class="finanzas-progreso reportes-progreso-fijos" max="{{ $maxTipo }}" value="{{ max(0,$a['gastosFijos']) }}" aria-label="Gastos fijos"></progress></div>
    <div class="reporte-barra"><span title="Variables"><i class="fa-solid fa-bag-shopping reportes-punto-variables" aria-hidden="true"></i><span class="reportes-oculto">Variables</span></span><strong>{{ $dinero($a['gastosVariables']) }}</strong><progress class="finanzas-progreso variable" max="{{ $maxTipo }}" value="{{ max(0,$a['gastosVariables']) }}" aria-label="Gastos variables"></progress></div>
    <p class="dashboard-chip reportes-chip-proporcion"><i class="fa-solid fa-chart-pie" aria-hidden="true"></i> Proporción variable: {{ $porcentaje($a['porcentajeVariable']) }}.</p>
  </x-card>
  </div>
  <div class="analisis-fila">
  <x-card titulo="Contexto financiero actual (no histórico)" class="analisis-contexto analisis-capacidad-{{ strtolower($cap['estado']) }}">
    <x-slot:acciones>
      <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
        <p>Consultado: {{ $fechaHora($s['consultadoEn']) }} (Colombia).</p>
      </div></details>
    </x-slot:acciones>
    <div class="finanzas-grid">
      <dl class="analisis-dato-capacidad"><dt><i class="fa-solid fa-triangle-exclamation" aria-hidden="true"></i> Capacidad mensual estimada</dt><dd>{{ $dinero($cap['capacidadMensual']) }}</dd><dt class="reportes-estado-chip">{{ $estadoCap[$cap['estado']] }}</dt></dl>
      <dl><dt><i class="fa-solid fa-wallet" aria-hidden="true"></i> Saldo disponible actual</dt><dd>{{ $dinero($c['saldoDisponible']) }}</dd><dt class="reportes-nota"><i class="fa-regular fa-calendar" aria-hidden="true"></i> Referencia: {{ $c['fechaReferenciaSaldo']??'No configurada' }}</dt></dl>
      <dl><dt><i class="fa-solid fa-piggy-bank" aria-hidden="true"></i> Reserva actual total</dt><dd>{{ $dinero($r['total']) }}</dd></dl>
      <dl><dt><i class="fa-solid fa-lock" aria-hidden="true"></i> Fondos retenidos en metas canceladas</dt><dd>{{ $dinero($r['enMetasCanceladas']) }}</dd></dl>
    </div>
    <p class="reportes-conteo-metas" title="{{ $r['metasEnProgreso'] }} metas en progreso · {{ $r['metasCumplidas'] }} cumplidas · {{ $r['metasCanceladas'] }} canceladas.">
      <span class="reportes-conteo reportes-conteo-progreso"><i class="fa-solid fa-hourglass-half" aria-hidden="true"></i> {{ $r['metasEnProgreso'] }}<span class="reportes-oculto"> metas en progreso ·</span></span>
      <span class="reportes-conteo reportes-conteo-cumplidas"><i class="fa-solid fa-trophy" aria-hidden="true"></i> {{ $r['metasCumplidas'] }}<span class="reportes-oculto"> cumplidas ·</span></span>
      <span class="reportes-conteo reportes-conteo-canceladas"><i class="fa-solid fa-ban" aria-hidden="true"></i> {{ $r['metasCanceladas'] }}<span class="reportes-oculto"> canceladas.</span></span>
    </p>
  </x-card>
  @php($iconosAhorro = ['Aportes nuevos brutos'=>'fa-circle-plus','Devoluciones brutas'=>'fa-rotate-left','Transferencias netas a reserva'=>'fa-right-left','Variación de reserva declarada'=>'fa-chart-line'])
  <x-card titulo="Movimientos de ahorro del período" class="reportes-ahorro">
    <x-slot:acciones>
      <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
        <p>{{ $mov['cantidad'] }} registros de ahorro. No se contabilizan como ingresos ni gastos.</p>
      </div></details>
    </x-slot:acciones>
    <div class="finanzas-grid reportes-ahorro-grid">
      @foreach(['Aportes nuevos brutos'=>$mov['aportesNuevosBrutos'],'Devoluciones brutas'=>$mov['devolucionesBrutas'],'Transferencias netas a reserva'=>$mov['transferenciasNetas'],'Variación de reserva declarada'=>$mov['variacionReservaDeclarada']] as $label=>$valor)
        <dl><dt><i class="fa-solid {{ $iconosAhorro[$label] }}" aria-hidden="true"></i> {{ $label }}</dt><dd>{{ $dinero($valor) }}</dd></dl>
      @endforeach
    </div>
    @if($mov['registrosInconsistentes']>0)<x-alerta tipo="error">Hay {{ $mov['registrosInconsistentes'] }} referencias inconsistentes. Los valores netos no son determinables.</x-alerta>@endif
    @if(count($mov['tipos']))<details class="reportes-desplegable"><summary title="Tipos de movimientos de ahorro"><i class="fa-solid fa-table" aria-hidden="true"></i><span class="reportes-oculto">Tipos de movimientos de ahorro</span><i class="fa-solid fa-chevron-down reportes-flecha" aria-hidden="true"></i></summary><div class="tabla-desplazable finanzas-tabla" role="region" aria-label="Tipos de movimientos de ahorro" tabindex="0"><table class="tabla-lista"><thead><tr><th scope="col">Tipo</th><th scope="col">Registros</th><th scope="col">Monto bruto registrado</th></tr></thead><tbody>
      @foreach($mov['tipos'] as $t)<tr><th scope="row">{{ $tipos[strtoupper($t['tipo'])] }}</th><td>{{ $t['cantidad'] }}</td><td>{{ $dinero($t['montoBruto']) }}</td></tr>@endforeach
    </tbody></table></div></details>@endif
  </x-card>
  </div>
  <x-card titulo="Metas de ahorro — estado actual" class="reportes-metas">
    @forelse($s['metas'] as $m)
      <article class="reporte-meta reportes-meta-{{ $m['estadoActual'] }}">
        <div class="finanzas-encabezado"><h4><i class="fa-solid fa-bullseye" aria-hidden="true"></i> {{ $m['nombre'] }}</h4><x-badge :tipo="$m['estadoActual'] === 'cumplida' ? 'cumplida' : ($m['estadoActual'] === 'cancelada' ? 'cancelada' : 'progreso')">{{ $estadosMeta[$m['estadoActual']] }}</x-badge></div>
        <p class="reportes-fechas"><span title="Inicio"><i class="fa-solid fa-play" aria-hidden="true"></i><span class="reportes-oculto">Inicio:</span> {{ $m['fechaInicio'] }}</span><span class="reportes-oculto"> · </span><span title="Fecha límite vigente"><i class="fa-solid fa-flag-checkered" aria-hidden="true"></i><span class="reportes-oculto">Fecha límite vigente:</span> {{ $m['fechaLimiteActual'] }}</span></p>
        <div class="reportes-meta-cuerpo">
        <div class="meta-anillo" style="--progreso: {{ max(0,min(100,(float)$m['progresoActual'])) }}" aria-hidden="true"><span>{{ round(max(0,min(100,(float)$m['progresoActual']))) }}%</span></div>
        <div class="finanzas-grid">
          @foreach(['Objetivo actual'=>$m['objetivoActual'],'Reserva actual'=>$m['reservaActual'],'Faltante actual'=>$m['faltanteObjetivoActual']] as $label=>$valor)<dl><dt title="{{ $label }}"><i class="fa-solid {{ ['Objetivo actual'=>'fa-bullseye','Reserva actual'=>'fa-piggy-bank','Faltante actual'=>'fa-hourglass-half'][$label] }}" aria-hidden="true"></i> {{ $label }}</dt><dd>{{ $dinero($valor) }}</dd></dl>@endforeach
        </div>
        </div>
        <div class="reporte-barra reportes-barra-meta"><span class="reportes-oculto">Progreso actual</span><strong class="reportes-oculto">{{ $porcentaje($m['progresoActual']) }}</strong><progress class="finanzas-progreso" max="100" value="{{ max(0,min(100,$m['progresoActual'])) }}" aria-label="Progreso de {{ $m['nombre'] }}"></progress></div>
        <details class="dashboard-info reportes-info-inline"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
        <p>En el período: {{ $m['movimientosPeriodo']['cantidad'] }} registros · Aportes nuevos: {{ $dinero($m['movimientosPeriodo']['aportesNuevosBrutos']) }} · Devoluciones: {{ $dinero($m['movimientosPeriodo']['devolucionesBrutas']) }}.</p>
        <p>Transferencias netas: {{ $dinero($m['movimientosPeriodo']['transferenciasNetas']) }} · Variación de reserva declarada: {{ $dinero($m['movimientosPeriodo']['variacionReservaDeclarada']) }}.</p>
        @if($m['movimientosPeriodo']['registrosInconsistentes']>0)<p>Referencias inconsistentes: {{ $m['movimientosPeriodo']['registrosInconsistentes'] }}.</p>@endif
        </div></details>
        @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_METAS'))
          <a class="btn-secundario reportes-btn-consultar" href="{{ route('metas.show',['id'=>$m['id']]) }}"><i class="fa-regular fa-eye" aria-hidden="true"></i> Consultar meta</a>
        @endif
      </article>
    @empty
      <div class="analisis-vacio"><i class="fa-solid fa-bullseye" aria-hidden="true"></i><p>No hay metas registradas que coincidan con la selección.</p></div>
    @endforelse
  </x-card>
  <x-card titulo="Planes de ahorro y cuotas" class="reportes-planes">
    <x-slot:acciones>
      <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
    <p>Se muestran todas las versiones. Las cuotas se seleccionan por fecha programada en el período; el crédito y el pendiente corresponden al momento actual de consulta. El pendiente de versiones inactivas no es un compromiso activo.</p>
      </div></details>
    </x-slot:acciones>
    @forelse($s['planes'] as $p)
      @php($q=$p['cuotasPeriodo'])
      <article class="reporte-meta reportes-plan">
        <div class="finanzas-encabezado"><h4><i class="fa-solid fa-calendar-check" aria-hidden="true"></i> {{ $nombresMeta[$p['metaId']] }} · Plan #{{ $p['id'] }}</h4><x-badge :tipo="$p['estadoActual'] === 'activo' ? 'progreso' : ($p['estadoActual'] === 'cumplido' ? 'cumplida' : 'neutro')">{{ $estadosPlan[$p['estadoActual']] }}</x-badge></div>
        <p class="reportes-fechas"><span><i class="fa-solid fa-repeat" aria-hidden="true"></i> {{ ucfirst($p['frecuencia']) }}</span><span class="reportes-oculto"> · </span><span title="por período"><i class="fa-solid fa-coins" aria-hidden="true"></i> {{ $dinero($p['montoPeriodico']) }}<span class="reportes-oculto"> por período · </span></span><span><i class="fa-regular fa-calendar" aria-hidden="true"></i> {{ $p['fechaInicio'] }} <span class="reportes-oculto">a</span><i class="fa-solid fa-arrow-right-long" aria-hidden="true"></i> {{ $p['fechaFinPlanificada'] }}<span class="reportes-oculto">.</span></span></p>
        <p class="reportes-conteo-metas" title="{{ $q['cantidad'] }} cuotas programadas en el período · {{ $q['cantidadVencidasActivas'] }} vencidas activas.">
          <span class="reportes-conteo reportes-conteo-progreso"><i class="fa-solid fa-list-check" aria-hidden="true"></i> {{ $q['cantidad'] }}<span class="reportes-oculto"> cuotas programadas en el período ·</span></span>
          <span class="reportes-conteo {{ $q['cantidadVencidasActivas'] > 0 ? 'reportes-conteo-vencidas' : 'reportes-conteo-canceladas' }}"><i class="fa-solid fa-triangle-exclamation" aria-hidden="true"></i> {{ $q['cantidadVencidasActivas'] }}<span class="reportes-oculto"> vencidas activas.</span></span>
        </p>
        <div class="finanzas-grid">
          @foreach(['Monto programado'=>$q['montoProgramado'],'Crédito neto actual'=>$q['creditoActual'],'Pendiente actual'=>$q['pendienteActual'],'Pendiente vencido activo'=>$q['pendienteVencidoActivo']] as $label=>$valor)<dl><dt><i class="fa-solid {{ ['Monto programado'=>'fa-calendar-days','Crédito neto actual'=>'fa-circle-check','Pendiente actual'=>'fa-hourglass-half','Pendiente vencido activo'=>'fa-triangle-exclamation'][$label] }}" aria-hidden="true"></i> {{ $label }}</dt><dd>{{ $dinero($valor) }}</dd></dl>@endforeach
        </div>
        @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_PLANES'))
          <a class="btn-secundario reportes-btn-consultar" href="{{ route('planes.detalle',['plan'=>$p['id']]) }}"><i class="fa-regular fa-eye" aria-hidden="true"></i> Consultar versión</a>
        @endif
      </article>
    @empty
      <div class="analisis-vacio"><i class="fa-solid fa-calendar-check" aria-hidden="true"></i><p>No hay planes registrados que coincidan con la selección.</p></div>
    @endforelse
  </x-card>
</div>
@endsection
