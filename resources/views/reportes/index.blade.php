@extends('layouts.app')
@section('title', 'Reportes financieros - Smart Ahorro')
@section('page-title', 'Reportes financieros')
@section('page-subtitle', 'Visualiza tus movimientos registrados y el estado de tus ahorros.')
@section('content')
@php
  $a=$datos['resumen']; $c=$a['contextoActual']; $cap=$c['capacidadAhorro'];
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
<div class="finanzas-secciones">
  <x-card titulo="Período del reporte">
    <form data-date-range action="{{ route('reportes.index') }}" method="GET">
      <div class="finanzas-grid">
        <div class="campo"><label for="inicio">Fecha inicial</label><input type="date" name="inicio" id="inicio" min="1000-01-01" max="{{ $hoy }}" value="{{ $a['inicio'] }}" required></div>
        <div class="campo"><label for="fin">Fecha final</label><input type="date" name="fin" id="fin" min="1000-01-01" max="{{ $hoy }}" value="{{ $a['fin'] }}" required></div>
      </div>
      <div class="finanzas-acciones">
        <button type="submit" class="btn-gradiente">Consultar período</button>
        <a href="{{ route('reportes.index') }}" class="btn-secundario">Últimos seis meses</a>
      </div>
    </form>
    <p>{{ $estado[$a['estadoDatos']] }}. Corte: {{ $fechaHora($a['cortePeriodo']) }} (Colombia).</p>
    @if($a['incluyeDiaEnCurso'])<p>El último día está en curso. Los resultados son parciales.</p>@endif
    @if($a['movimientosSinHora']>0)<p class="finanzas-muted">{{ $a['movimientosSinHora'] }} movimientos no tienen hora registrada.</p>@endif
    <p class="finanzas-muted">El balance registrado no equivale al saldo disponible. Los valores reflejan lo registrado, no necesariamente todas las operaciones reales.</p>
    <div class="finanzas-acciones">
    @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_HISTORIAL'))
      <a class="btn-secundario" href="{{ route('historial.index',['inicio'=>$a['inicio'],'fin'=>$a['fin']]) }}">Ver historial del período</a>
    @endif
    <a class="btn-secundario" href="{{ route('reportes.exportar',['formato'=>'pdf','inicio'=>$a['inicio'],'fin'=>$a['fin']]) }}">Descargar PDF</a>
    <a class="btn-secundario" href="{{ route('reportes.exportar',['formato'=>'xlsx','inicio'=>$a['inicio'],'fin'=>$a['fin']]) }}">Descargar Excel</a>
    </div>
    <p class="finanzas-muted">Incluye el reporte y el historial del período. Máximo 500 registros y 500 metas/versiones de planes en conjunto. Se consultan nuevamente al descargar.</p>
  </x-card>
  <x-card titulo="Resumen del período">
    <div class="finanzas-grid">
      @foreach(['Ingresos registrados'=>$a['ingresos'],'Gastos registrados'=>$a['gastos'],'Balance registrado'=>$a['balance'],'Gastos fijos'=>$a['gastosFijos'],'Gastos variables'=>$a['gastosVariables'],'Gastos sin clasificar'=>$a['gastosSinClasificar']] as $label=>$valor)
        <dl><dt>{{ $label }}</dt><dd>{{ $dinero($valor) }}</dd></dl>
      @endforeach
      <dl><dt>Proporción variable</dt><dd>{{ $porcentaje($a['porcentajeVariable']) }}</dd></dl>
    </div>
    <p>{{ $a['cantidadIngresos'] }} ingresos · {{ $a['cantidadGastos'] }} gastos · {{ $a['cantidadGastosSinClasificar'] }} gastos sin categoría.</p>
  </x-card>
  <x-card titulo="Ingresos, gastos y balance por mes">
    <p class="finanzas-muted">Escala común para ingresos y gastos; escala independiente para la magnitud del balance. Los importes y signos se muestran junto a las barras.</p>
    <div class="reporte-barras">
      @foreach($datos['meses'] as $m)
        <div class="reporte-mes">
          <strong>{{ $m['mes'] }}{{ $m['parcial']?' · Parcial':'' }}</strong>
          <p class="finanzas-muted">{{ $m['inicio'] }} a {{ $m['fin'] }} · {{ $m['cantidadIngresos'] }} ingresos, {{ $m['cantidadGastos'] }} gastos</p>
          <div class="reporte-barra"><span>Ingresos</span><strong>{{ $dinero($m['ingresos']) }}</strong><progress class="finanzas-progreso" max="{{ $maxMes }}" value="{{ max(0,$m['ingresos']) }}" aria-label="Ingresos {{ $m['mes'] }}"></progress></div>
          <div class="reporte-barra"><span>Gastos</span><strong>{{ $dinero($m['gastos']) }}</strong><progress class="finanzas-progreso gastos" max="{{ $maxMes }}" value="{{ max(0,$m['gastos']) }}" aria-label="Gastos {{ $m['mes'] }}"></progress></div>
          <div class="reporte-barra"><span>Balance {{ $m['balance']<0?'negativo':($m['balance']>0?'positivo':'igual a cero') }}</span><strong>{{ $dinero($m['balance']) }}</strong><progress class="finanzas-progreso {{ $m['balance']<0?'negativo':'' }}" max="{{ $maxBalance }}" value="{{ abs($m['balance']) }}" aria-label="Magnitud del balance {{ $m['mes'] }}"></progress></div>
        </div>
      @endforeach
    </div>
  </x-card>
  <x-card titulo="Distribución de gastos">
    @forelse($datos['categorias'] as $fila)
      <div class="reporte-barra">
        <span><strong>{{ $fila['nombre'] }}</strong> · {{ $fila['cantidad'] }} registros</span><strong>{{ $dinero($fila['monto']) }} · {{ $porcentaje($fila['porcentaje']) }}</strong>
        @if($fila['porcentaje']!==null)<progress class="finanzas-progreso" max="100" value="{{ max(0,min(100,$fila['porcentaje'])) }}" aria-label="Distribución de {{ $fila['nombre'] }}"></progress>@endif
      </div>
    @empty
      <p>No hay gastos por categoría en el período seleccionado.</p>
    @endforelse
    @if(count($datos['categorias']))
      <div class="tabla-desplazable finanzas-tabla" role="region" aria-label="Gastos fijos y variables por categoría" tabindex="0"><table class="tabla-lista"><thead><tr><th scope="col">Categoría</th><th scope="col">Fijos</th><th scope="col">Variables</th></tr></thead><tbody>
        @foreach($datos['categorias'] as $fila)<tr><th scope="row">{{ $fila['nombre'] }}</th><td>{{ $dinero($fila['gastosFijos']) }}</td><td>{{ $dinero($fila['gastosVariables']) }}</td></tr>@endforeach
      </tbody></table></div>
    @endif
    <h4>Gastos fijos y variables</h4>
    <div class="reporte-barra"><span>Fijos</span><strong>{{ $dinero($a['gastosFijos']) }}</strong><progress class="finanzas-progreso" max="{{ $maxTipo }}" value="{{ max(0,$a['gastosFijos']) }}" aria-label="Gastos fijos"></progress></div>
    <div class="reporte-barra"><span>Variables</span><strong>{{ $dinero($a['gastosVariables']) }}</strong><progress class="finanzas-progreso variable" max="{{ $maxTipo }}" value="{{ max(0,$a['gastosVariables']) }}" aria-label="Gastos variables"></progress></div>
    <p>Proporción variable: {{ $porcentaje($a['porcentajeVariable']) }}.</p>
  </x-card>
  <x-card titulo="Contexto financiero actual (no histórico)">
    <div class="finanzas-grid">
      <dl><dt>Capacidad mensual estimada</dt><dd>{{ $dinero($cap['capacidadMensual']) }}</dd><dt>{{ $estadoCap[$cap['estado']] }}</dt></dl>
      <dl><dt>Saldo disponible actual</dt><dd>{{ $dinero($c['saldoDisponible']) }}</dd><dt>Referencia: {{ $c['fechaReferenciaSaldo']??'No configurada' }}</dt></dl>
      <dl><dt>Reserva actual total</dt><dd>{{ $dinero($r['total']) }}</dd></dl>
      <dl><dt>Fondos retenidos en metas canceladas</dt><dd>{{ $dinero($r['enMetasCanceladas']) }}</dd></dl>
    </div>
    <p>Consultado: {{ $fechaHora($s['consultadoEn']) }} (Colombia).</p>
    <p>{{ $r['metasEnProgreso'] }} metas en progreso · {{ $r['metasCumplidas'] }} cumplidas · {{ $r['metasCanceladas'] }} canceladas.</p>
  </x-card>
  <x-card titulo="Movimientos de ahorro del período">
    <div class="finanzas-grid">
      @foreach(['Aportes nuevos brutos'=>$mov['aportesNuevosBrutos'],'Devoluciones brutas'=>$mov['devolucionesBrutas'],'Transferencias netas a reserva'=>$mov['transferenciasNetas'],'Variación de reserva declarada'=>$mov['variacionReservaDeclarada']] as $label=>$valor)
        <dl><dt>{{ $label }}</dt><dd>{{ $dinero($valor) }}</dd></dl>
      @endforeach
    </div>
    <p>{{ $mov['cantidad'] }} registros de ahorro. No se contabilizan como ingresos ni gastos.</p>
    @if($mov['registrosInconsistentes']>0)<x-alerta tipo="error">Hay {{ $mov['registrosInconsistentes'] }} referencias inconsistentes. Los valores netos no son determinables.</x-alerta>@endif
    @if(count($mov['tipos']))<div class="tabla-desplazable finanzas-tabla" role="region" aria-label="Tipos de movimientos de ahorro" tabindex="0"><table class="tabla-lista"><thead><tr><th scope="col">Tipo</th><th scope="col">Registros</th><th scope="col">Monto bruto registrado</th></tr></thead><tbody>
      @foreach($mov['tipos'] as $t)<tr><th scope="row">{{ $tipos[strtoupper($t['tipo'])] }}</th><td>{{ $t['cantidad'] }}</td><td>{{ $dinero($t['montoBruto']) }}</td></tr>@endforeach
    </tbody></table></div>@endif
  </x-card>
  <x-card titulo="Metas de ahorro — estado actual">
    @forelse($s['metas'] as $m)
      <article class="reporte-meta">
        <div class="finanzas-encabezado"><h4>{{ $m['nombre'] }}</h4><x-badge :tipo="$m['estadoActual'] === 'cumplida' ? 'cumplida' : ($m['estadoActual'] === 'cancelada' ? 'cancelada' : 'progreso')">{{ $estadosMeta[$m['estadoActual']] }}</x-badge></div>
        <p>Inicio: {{ $m['fechaInicio'] }} · Fecha límite vigente: {{ $m['fechaLimiteActual'] }}</p>
        <div class="finanzas-grid">
          @foreach(['Objetivo actual'=>$m['objetivoActual'],'Reserva actual'=>$m['reservaActual'],'Faltante actual'=>$m['faltanteObjetivoActual']] as $label=>$valor)<dl><dt>{{ $label }}</dt><dd>{{ $dinero($valor) }}</dd></dl>@endforeach
        </div>
        <div class="reporte-barra"><span>Progreso actual</span><strong>{{ $porcentaje($m['progresoActual']) }}</strong><progress class="finanzas-progreso" max="100" value="{{ max(0,min(100,$m['progresoActual'])) }}" aria-label="Progreso de {{ $m['nombre'] }}"></progress></div>
        <p>En el período: {{ $m['movimientosPeriodo']['cantidad'] }} registros · Aportes nuevos: {{ $dinero($m['movimientosPeriodo']['aportesNuevosBrutos']) }} · Devoluciones: {{ $dinero($m['movimientosPeriodo']['devolucionesBrutas']) }}.</p>
        <p>Transferencias netas: {{ $dinero($m['movimientosPeriodo']['transferenciasNetas']) }} · Variación de reserva declarada: {{ $dinero($m['movimientosPeriodo']['variacionReservaDeclarada']) }}.</p>
        @if($m['movimientosPeriodo']['registrosInconsistentes']>0)<p>Referencias inconsistentes: {{ $m['movimientosPeriodo']['registrosInconsistentes'] }}.</p>@endif
        @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_METAS'))
          <a class="btn-secundario" href="{{ route('metas.show',['id'=>$m['id']]) }}">Consultar meta</a>
        @endif
      </article>
    @empty
      <p>No hay metas registradas.</p>
    @endforelse
  </x-card>
  <x-card titulo="Planes de ahorro y cuotas">
    <p>Se muestran todas las versiones. Las cuotas se seleccionan por fecha programada en el período; el crédito y el pendiente corresponden al momento actual de consulta. El pendiente de versiones inactivas no es un compromiso activo.</p>
    @forelse($s['planes'] as $p)
      @php($q=$p['cuotasPeriodo'])
      <article class="reporte-meta">
        <div class="finanzas-encabezado"><h4>{{ $nombresMeta[$p['metaId']] }} · Plan #{{ $p['id'] }}</h4><x-badge :tipo="$p['estadoActual'] === 'activo' ? 'progreso' : ($p['estadoActual'] === 'cumplido' ? 'cumplida' : 'neutro')">{{ $estadosPlan[$p['estadoActual']] }}</x-badge></div>
        <p>{{ ucfirst($p['frecuencia']) }} · {{ $dinero($p['montoPeriodico']) }} por período · {{ $p['fechaInicio'] }} a {{ $p['fechaFinPlanificada'] }}.</p>
        <p>{{ $q['cantidad'] }} cuotas programadas en el período · {{ $q['cantidadVencidasActivas'] }} vencidas activas.</p>
        <div class="finanzas-grid">
          @foreach(['Monto programado'=>$q['montoProgramado'],'Crédito neto actual'=>$q['creditoActual'],'Pendiente actual'=>$q['pendienteActual'],'Pendiente vencido activo'=>$q['pendienteVencidoActivo']] as $label=>$valor)<dl><dt>{{ $label }}</dt><dd>{{ $dinero($valor) }}</dd></dl>@endforeach
        </div>
        @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_PLANES'))
          <a class="btn-secundario" href="{{ route('planes.detalle',['plan'=>$p['id']]) }}">Consultar versión</a>
        @endif
      </article>
    @empty
      <p>No hay planes registrados.</p>
    @endforelse
  </x-card>
</div>
@endsection
