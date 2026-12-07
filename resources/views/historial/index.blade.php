@extends('layouts.app')
@section('title', 'Historial financiero - Smart Ahorro')
@section('page-title', 'Historial financiero')
@section('page-subtitle', 'Consulta movimientos, operaciones de ahorro y ajustes registrados.')
@section('content')
  @php
    $f = $datos['filtros']; $t = $datos['totales'];
    $dinero = fn($v) => $v === null ? 'No determinado' : '$ '.number_format($v, 2, ',', '.');
    $cat = $f['sinClasificar'] ? 'sin' : ($f['categoriaId'] === null ? '' : (string)$f['categoriaId']);
  @endphp
  <x-card titulo="Filtros del historial">
    <form data-date-range method="GET" action="{{ route('historial.index') }}" class="finanzas-filtros">
      <div class="campo"><label for="inicio">Desde</label><input type="date" id="inicio" name="inicio" min="1000-01-01" max="{{ $hoy }}" value="{{ $datos['inicio'] }}" required></div>
      <div class="campo"><label for="fin">Hasta</label><input type="date" id="fin" name="fin" min="1000-01-01" max="{{ $hoy }}" value="{{ $datos['fin'] }}" required></div>
      <div class="campo"><label for="tipo">Tipo de registro</label><select name="tipo" id="tipo">
        <option value="">Todos</option>
        @foreach($tipos as $k=>$nombre)<option value="{{ $k }}" @selected($f['tipo']===$k)>{{ $nombre }}</option>@endforeach
      </select></div>
      <div class="campo"><label for="categoriaId">Categoría (solo gastos)</label><select name="categoriaId" id="categoriaId">
        <option value="">Todas</option><option value="sin" @selected($cat==='sin')>Sin clasificar</option>
        @foreach($categorias as $c)<option value="{{ $c['id'] }}" @selected($cat===(string)$c['id'])>{{ $c['nombreCategoria'] }}</option>@endforeach
      </select></div>
      <div class="campo"><label for="tamano">Registros por página (1–50)</label><input type="number" name="tamano" id="tamano" min="1" max="50" value="{{ $datos['tamano'] }}" required></div>
      <div class="finanzas-acciones">
        <button type="submit" class="btn-primario">Filtrar</button>
        <a class="btn-secundario" href="{{ route('historial.index') }}">Mes actual</a>
      </div>
    </form>
    <p>La categoría se aplica únicamente cuando seleccionas Todos o Gasto.</p>
    <p>Período: {{ $datos['inicio'] }} a {{ $datos['fin'] }} · Corte: {{ str_replace('T',' ',$datos['cortePeriodo']) }} · Colombia · COP</p>
    @if($datos['incluyeDiaEnCurso'])<p>El día actual está incompleto; el resultado corresponde a la hora de corte.</p>@endif
    @php($descarga = \Illuminate\Support\Arr::except($enlaces,['pagina','tamano']))
    <div class="finanzas-acciones">
    <a class="btn-secundario" href="{{ route('historial.exportar',['formato'=>'pdf']+$descarga) }}">Descargar PDF</a>
    <a class="btn-secundario" href="{{ route('historial.exportar',['formato'=>'xlsx']+$descarga) }}">Descargar Excel</a>
    </div>
    <p>Exporta todos los registros filtrados (máximo 500), no solo la página visible. Se consultan nuevamente al descargar.</p>
  </x-card>
  <div class="finanzas-grid finanzas-seccion">
    @foreach(['ingresos'=>'Ingresos registrados','gastos'=>'Gastos registrados','balance'=>'Balance registrado','aportesNuevos'=>'Aportes nuevos','devoluciones'=>'Devoluciones','transferenciasNetasAReserva'=>'Transferencias netas a reserva','variacionReservaDeclarada'=>'Variación de reserva declarada','saldoInicialOriginalRegistrado'=>'Saldo inicial original (si está incluido)','diferenciaAjustesSaldoInicial'=>'Diferencia de ajustes del saldo inicial'] as $k=>$nombre)
      <x-card><p style="color:var(--texto-secundario);margin:0;">{{ $nombre }}</p><p class="finanzas-importe">{{ $dinero($t[$k]) }}</p></x-card>
    @endforeach
  </div>
  <x-card titulo="Totales del filtro completo">
    <p>Ingresos: {{ $t['cantidadIngresos'] }} · Gastos: {{ $t['cantidadGastos'] }} · Registros de aportes: {{ $t['cantidadAportes'] }} · Versiones de planes: {{ $t['cantidadVersionesPlan'] }} · Ajustes del saldo inicial: {{ $t['cantidadAjustesSaldoInicial'] }}</p>
    <p>El balance registrado es ingresos menos gastos filtrados; no equivale al saldo disponible. Las operaciones internas de ahorro no son ingresos ni gastos. Los planes representan compromisos de planificación.</p>
    @if($t['registrosSinHora']>0)<p>Hay {{ $t['registrosSinHora'] }} registros sin hora conocida; su orden dentro del día no representa una hora real.</p>@endif
    @if($t['aportesConOrigenInconsistente']>0)<x-alerta tipo="error">Existen {{ $t['aportesConOrigenInconsistente'] }} aportes con origen inconsistente. Los importes netos de ahorro no pueden determinarse.</x-alerta>@endif
  </x-card>
  <x-card titulo="Registros financieros">
    <p>{{ $datos['totalRegistros'] }} registros que coinciden con los filtros. Los totales no se limitan a esta página.</p>
    <div class="tabla-desplazable finanzas-tabla" role="region" aria-label="Registros del historial financiero" tabindex="0">
      <table class="tabla-lista">
        <thead><tr><th scope="col">Fecha y hora</th><th scope="col">Tipo y referencia</th><th scope="col">Detalle y trazabilidad</th><th scope="col">Importe registrado</th></tr></thead>
        <tbody>
        @forelse($datos['registros'] as $r)
          <tr>
            <td>{{ $r['fecha'] }}<br>{{ $r['hora'] ?? ($r['fuente']==='PLAN'?'Fecha de inicio':'Hora desconocida') }}</td>
            <td>{{ $tipos[strtoupper($r['tipo'])] }}<br><small>{{ $r['fuente'] }} #{{ $r['id'] }}</small></td>
            <td style="overflow-wrap:anywhere;min-width:160px;">
              @if($r['descripcion']!==null) <div>{{ $r['descripcion'] }}</div>@endif
              @if($r['origenIngreso']!==null)<div>Origen: {{ $r['origenIngreso'] }}</div>@endif
              @if($r['categoria']!==null)<div>Categoría: {{ $r['categoria'] }} · {{ $r['tipoGasto'] }}</div>@endif
              @if($r['metaId']!==null)<div>Meta #{{ $r['metaId'] }}: {{ $r['metaNombre'] }}</div>@endif
              @if($r['aporteOrigenId']!==null)<div>Aporte de origen #{{ $r['aporteOrigenId'] }} · {{ $r['tipoAporteOrigen'] }}</div>@endif
              @if($r['cuotaId']!==null)<div>Cuota #{{ $r['cuotaId'] }}</div>@endif
              @if($r['motivo']!==null)<div>Motivo: {{ $r['motivo'] }}</div>@endif
              @if($r['usuarioResponsableId']!==null)<div>Responsable #{{ $r['usuarioResponsableId'] }}</div>@endif
              @if($r['fuente']==='PLAN')<div>Frecuencia: {{ $r['frecuencia'] }} · Estado actual: {{ $r['estadoPlanActual'] }}</div><div>Fin previsto: {{ $r['fechaFinPlan'] }}</div>@endif
            </td>
            <td>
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
          <tr><td colspan="4">No hay registros en esta página para los filtros seleccionados.</td></tr>
        @endforelse
        </tbody>
      </table>
    </div>
    <nav aria-label="Paginación del historial" class="paginacion-simple">
      @if($datos['pagina']>1)<a class="btn-secundario" href="{{ route('historial.index',$enlaces+['pagina'=>max(1,min($datos['pagina']-1,max(1,$datos['totalPaginas'])))]) }}" rel="prev">Anterior</a>@endif
      <span class="pagina-actual">Página {{ $datos['totalPaginas']===0?0:$datos['pagina'] }} de {{ $datos['totalPaginas'] }}</span>
      @if($datos['pagina']<$datos['totalPaginas'])<a class="btn-secundario" href="{{ route('historial.index',$enlaces+['pagina'=>$datos['pagina']+1]) }}" rel="next">Siguiente</a>@endif
      @if($datos['pagina']>$datos['totalPaginas'] && $datos['totalPaginas']>0)<a class="btn-secundario" href="{{ route('historial.index',$enlaces+['pagina'=>1]) }}">Primera página</a>@endif
    </nav>
  </x-card>
@endsection
