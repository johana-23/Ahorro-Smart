@extends('layouts.app')
@section('title', 'Análisis financiero - Smart Ahorro')
@section('page-title', 'Análisis financiero')
@section('page-subtitle', 'Comprende tus movimientos y planifica con información registrada.')
@section('content')
@php
  $p = $datos['patrones']; $a = $p['resumen']; $c = $a['contextoActual']; $cap = $c['capacidadAhorro']; $r = $datos['recomendaciones'];
  $dinero = fn($v) => $v === null ? 'No calculable' : '$'.number_format($v, 2, ',', '.').' COP';
  $porcentaje = fn($v) => $v === null ? 'No calculable' : number_format($v, 2, ',', '.').' %';
  $estado = ['SIN_MOVIMIENTOS'=>'Sin movimientos registrados','SOLO_INGRESOS'=>'Solo ingresos registrados','SOLO_GASTOS'=>'Solo gastos registrados','CON_MOVIMIENTOS'=>'Ingresos y gastos registrados'];
  $estadoCap = ['INCOMPLETA'=>'Desconocida (perfil incompleto)','POSITIVA'=>'Positiva','CERO'=>'Igual a cero','NEGATIVA'=>'Negativa'];
  $prioridades = ['ALTA'=>'Alta','MEDIA'=>'Media','INFORMATIVA'=>'Informativa'];
  $evidenciaValor = fn($e) => $e['unidad'] === 'COP' ? $dinero($e['valor']) : ($e['unidad'] === '%' ? $porcentaje($e['valor']) : number_format($e['valor'], 0, ',', '.').' '.$e['unidad']);
  $fechaHora = fn($v) => str_replace('T',' ', $v);
@endphp
<div class="finanzas-secciones analisis">
  <x-card titulo="Período de análisis" class="analisis-periodo">
    <x-slot:acciones>
      <div class="analisis-chips">
        <span class="dashboard-chip analisis-chip-corte"><i class="fa-solid fa-hourglass-half" aria-hidden="true"></i> {{ $p['diasPeriodo'] }} días calendario. Corte: {{ $fechaHora($a['cortePeriodo']) }} (Colombia).</span>
        <span class="dashboard-chip analisis-chip-estado"><i class="fa-solid fa-circle-info" aria-hidden="true"></i> <strong>{{ $estado[$a['estadoDatos']] }}</strong></span>
        <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
          @if ($a['incluyeDiaEnCurso'])<p>El último día está en curso; el análisis incluye únicamente los movimientos efectivos hasta el corte.</p>@endif
          <p>Los resultados reflejan lo registrado, no necesariamente todas las operaciones reales.</p>
        </div></details>
      </div>
    </x-slot:acciones>
    <form data-date-range method="GET" action="{{ route('analisis.index') }}">
      <div class="finanzas-grid analisis-fechas">
        <div class="campo"><label for="inicio">Fecha inicial</label><input type="date" id="inicio" name="inicio" min="1000-01-01" max="{{ $hoy }}" value="{{ $a['inicio'] }}" required></div>
        <div class="campo"><label for="fin">Fecha final</label><input type="date" id="fin" name="fin" min="1000-01-01" max="{{ $hoy }}" value="{{ $a['fin'] }}" required></div>
      </div>
      <div class="finanzas-acciones">
        <button class="btn-gradiente" type="submit"><i class="fa-solid fa-magnifying-glass" aria-hidden="true"></i> Consultar período</button>
        <a class="btn-secundario" href="{{ route('analisis.index') }}"><i class="fa-regular fa-calendar" aria-hidden="true"></i> Mes actual</a>
      </div>
    </form>
  </x-card>
  @php
    // Solo presentación: color e icono de cada indicador.
    $estilosResultado = ['Ingresos registrados'=>['ingresos','fa-arrow-trend-up'],'Gastos registrados'=>['gastos','fa-arrow-trend-down'],'Balance registrado'=>['balance','fa-scale-balanced'],'Gastos fijos'=>['fijos','fa-file-invoice'],'Gastos variables'=>['variables','fa-bag-shopping'],'Gastos sin clasificar'=>['sinclasificar','fa-circle-question']];
  @endphp
  <x-card titulo="Resultados del período" class="analisis-resultados">
    <x-slot:acciones>
      <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
        <p>{{ $a['cantidadIngresos'] }} ingresos · {{ $a['cantidadGastos'] }} gastos · {{ $a['cantidadGastosSinClasificar'] }} gastos sin categoría.</p>
        @if ($a['movimientosSinHora'] > 0)<p class="finanzas-muted">{{ $a['movimientosSinHora'] }} movimientos históricos no tienen hora registrada; la precisión temporal es limitada.</p>@endif
        <p class="finanzas-muted">Los aportes y devoluciones de metas son transferencias internas, no ingresos ni gastos.</p>
      </div></details>
    </x-slot:acciones>
    <div class="finanzas-grid analisis-indicadores">
      @foreach (['Ingresos registrados'=>$a['ingresos'],'Gastos registrados'=>$a['gastos'],'Balance registrado'=>$a['balance'],'Gastos fijos'=>$a['gastosFijos'],'Gastos variables'=>$a['gastosVariables'],'Gastos sin clasificar'=>$a['gastosSinClasificar']] as $label=>$valor)
        <dl class="analisis-indicador analisis-indicador-{{ $estilosResultado[$label][0] }}"><dt><i class="fa-solid {{ $estilosResultado[$label][1] }}" aria-hidden="true"></i> {{ $label }}</dt><dd>{{ $dinero($valor) }}</dd></dl>
      @endforeach
      <dl class="analisis-indicador analisis-indicador-proporcion"><dt><i class="fa-solid fa-chart-pie" aria-hidden="true"></i> Proporción de gastos variables</dt><dd>{{ $porcentaje($a['porcentajeVariable']) }}</dd></dl>
    </div>
  </x-card>
  <div class="analisis-fila">
  <x-card titulo="Contexto financiero actual (no histórico)" class="analisis-contexto analisis-capacidad-{{ strtolower($cap['estado']) }}">
    <div class="finanzas-grid">
      <dl class="analisis-dato-capacidad"><dt><i class="fa-solid fa-triangle-exclamation" aria-hidden="true"></i> Capacidad mensual estimada</dt><dd>{{ $dinero($cap['capacidadMensual']) }}</dd><dt>{{ $estadoCap[$cap['estado']] }}</dt></dl>
      <dl><dt><i class="fa-solid fa-wallet" aria-hidden="true"></i> Saldo disponible actual</dt><dd>{{ $dinero($c['saldoDisponible']) }}</dd><dt>Referencia: {{ $c['fechaReferenciaSaldo'] ?? 'No configurada' }}</dt></dl>
    </div>
    <p class="finanzas-muted">Consultado: {{ $fechaHora($c['consultadoEn']) }}. La capacidad declarada no equivale al saldo disponible ni al balance registrado.</p>
    @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_PERFIL'))
      <a class="btn-secundario" href="{{ route('perfil.edit') }}"><i class="fa-regular fa-user" aria-hidden="true"></i> Revisar perfil financiero</a>
    @endif
  </x-card>
  <x-card titulo="Distribución de gastos por categoría" class="analisis-distribucion">
    @if (count($p['categorias']))
      @foreach ($p['categorias'] as $fila)
        <div class="analisis-categoria">
          <strong>{{ $fila['nombre'] }}</strong> · {{ $dinero($fila['total']) }} · {{ $porcentaje($fila['porcentajeGastos']) }}
          @if ($fila['porcentajeGastos'] !== null)<progress max="100" value="{{ $fila['porcentajeGastos'] }}" aria-label="Concentración de {{ $fila['nombre'] }}" class="finanzas-progreso"></progress>@endif
        </div>
      @endforeach
      <div class="tabla-desplazable finanzas-tabla" role="region" aria-label="Frecuencia y variación por categoría" tabindex="0"><table class="tabla-lista">
        <caption>Frecuencia y variación de categorías con gastos en el período seleccionado</caption>
        <thead><tr><th scope="col">Categoría</th><th scope="col">Total</th><th scope="col">Registros</th><th scope="col">Días</th><th scope="col">Fijos</th><th scope="col">Variables</th><th scope="col">Días variables</th><th scope="col">Promedio</th><th scope="col">Anterior</th><th scope="col">Variación</th><th scope="col">Variación %</th></tr></thead>
        <tbody>@foreach ($p['categorias'] as $fila)
          <tr><th scope="row">{{ $fila['nombre'] }}</th><td>{{ $dinero($fila['total']) }}</td><td>{{ $fila['cantidad'] }}</td><td>{{ $fila['diasConGastos'] }}</td><td>{{ $dinero($fila['fijos']) }}</td><td>{{ $dinero($fila['variables']) }}</td><td>{{ $fila['diasConGastosVariables'] }}</td><td>{{ $dinero($fila['promedioPorRegistro']) }}</td><td>{{ $dinero($fila['totalAnterior']) }}</td><td>{{ $dinero($fila['variacionMonto']) }}</td><td>{{ $porcentaje($fila['variacionPorcentaje']) }}</td></tr>
        @endforeach</tbody>
      </table></div>
    @else
      <div class="analisis-vacio">
        <i class="fa-solid fa-chart-pie" aria-hidden="true"></i>
        <p>No hay gastos por categoría en el período seleccionado.</p>
      </div>
    @endif
  </x-card>
  </div>
  <x-card titulo="Comparación con el período anterior" class="analisis-comparacion">
    @if ($comp = $p['comparacion'])
      <p>{{ $comp['inicio'] }} a {{ $comp['fin'] }} · Corte {{ $fechaHora($comp['cortePeriodo']) }}.</p>
      <p>{{ $estado[$comp['estadoDatos']] }}. Una variación de registros no demuestra por sí sola un cambio real de consumo.</p>
      @php
        $escalaComparacion = max(1, $a['ingresos'], $a['gastos'], $comp['ingresos'], $comp['gastos']);
      @endphp
      <div class="sa-chart-legend" aria-hidden="true"><span class="sa-legend-ingreso">Actual</span><span class="sa-legend-anterior">Anterior</span><small>Misma escala · COP</small></div>
      <div class="sa-visual-flujo" aria-hidden="true">
        @foreach(['ingresos'=>'Ingresos','gastos'=>'Gastos'] as $clave=>$etiqueta)
          <div><span>{{ $etiqueta }}</span><div class="sa-visual-doble"><div class="sa-visual-pista"><span class="sa-visual-barra sa-visual-ingreso" style="--sa-ancho: {{ 100 * max(0,$a[$clave]) / $escalaComparacion }}%"></span></div><div class="sa-visual-pista"><span class="sa-visual-barra sa-visual-anterior" style="--sa-ancho: {{ 100 * max(0,$comp[$clave]) / $escalaComparacion }}%"></span></div></div></div>
        @endforeach
      </div>
      <div class="tabla-desplazable finanzas-tabla" role="region" aria-label="Comparación con el período anterior" tabindex="0"><table class="tabla-lista"><thead><tr><th scope="col">Indicador</th><th scope="col">Anterior</th><th scope="col">Actual</th><th scope="col">Variación</th><th scope="col">Variación %</th></tr></thead><tbody>
        @foreach (['Ingresos'=>['ingresos','variacionIngresos','porcentajeVariacionIngresos'],'Gastos'=>['gastos','variacionGastos','porcentajeVariacionGastos'],'Balance'=>['balance','variacionBalance',null]] as $label=>$campos)
          <tr class="analisis-fila-{{ strtolower($label) }}"><th scope="row">{{ $label }}</th><td>{{ $dinero($comp[$campos[0]]) }}</td><td>{{ $dinero($a[$campos[0]]) }}</td><td>{{ $dinero($comp[$campos[1]]) }}</td><td>{{ $campos[2] === null ? 'No aplica' : $porcentaje($comp[$campos[2]]) }}</td></tr>
        @endforeach
      </tbody></table></div>
      <p class="finanzas-muted">La comparación utiliza ventanas de igual duración. Sin base positiva, la variación porcentual no es calculable.</p>
    @else
      <p class="analisis-sin-dato"><i class="fa-solid fa-rotate" aria-hidden="true"></i> No hay un período anterior válido para comparar.</p>
    @endif
  </x-card>
  @php
    // Solo presentación: ilustración según el tema de cada recomendación.
    $ilustracion = function ($rec) {
      $t = \Illuminate\Support\Str::lower($rec['titulo']);
      if (str_contains($t, 'perfil')) return ['fa-circle-user', 'fa-circle-check', 'perfil'];
      if (str_contains($t, 'saldo')) return ['fa-wallet', 'fa-triangle-exclamation', 'saldo'];
      if (str_contains($t, 'registro')) return ['fa-clipboard-list', 'fa-magnifying-glass', 'registros'];
      return $rec['prioridad'] === 'ALTA' ? ['fa-clipboard-list', 'fa-triangle-exclamation', 'registros'] : ['fa-lightbulb', 'fa-star', 'idea'];
    };
  @endphp
  <x-card titulo="Recomendaciones financieras" class="analisis-recomendaciones">
    <x-slot:acciones><span class="dashboard-chip analisis-chip-reglas">Reglas internas · Sin IA</span></x-slot:acciones>
    <p class="finanzas-muted">Fuente: reglas internas de Smart Ahorro. No se ha utilizado inteligencia artificial.</p>
    @if (count($r['advertencias']))
      <details class="analisis-avisos">
        <summary><i class="fa-solid fa-circle-info" aria-hidden="true"></i> <span>{{ $r['advertencias'][0] }}</span>@if (count($r['advertencias']) > 1)<span class="analisis-avisos-mas">+{{ count($r['advertencias']) - 1 }}</span>@endif</summary>
        <ul>@foreach ($r['advertencias'] as $advertencia)<li>{{ $advertencia }}</li>@endforeach</ul>
      </details>
    @endif
    <div class="analisis-rec-lista">
    @forelse ($r['recomendaciones'] as $rec)
      @php($dibujo = $ilustracion($rec))
      <article class="analisis-rec dashboard-recomendacion-{{ strtolower($rec['prioridad']) }}">
        <x-badge :tipo="$rec['prioridad'] === 'ALTA' ? 'variable' : ($rec['prioridad'] === 'MEDIA' ? 'progreso' : 'neutro')">Prioridad {{ $prioridades[$rec['prioridad']] }}</x-badge>
        <span class="analisis-rec-ilustracion analisis-ilustracion-{{ $dibujo[2] }}" aria-hidden="true"><i class="fa-solid {{ $dibujo[0] }} analisis-ilustracion-base"></i><i class="fa-solid {{ $dibujo[1] }} analisis-ilustracion-detalle"></i></span>
        <h4>{{ $rec['titulo'] }}</h4>
        <details class="ahorro-detalle analisis-porque"><summary>¿Por qué?</summary><p><strong>{{ $rec['accion'] }}</strong></p><p>{{ $rec['explicacion'] }}</p></details>
        @if (count($rec['evidencias']))<details class="ahorro-detalle analisis-evidencias"><summary>Indicadores de respaldo</summary><ul>@foreach ($rec['evidencias'] as $e)<li>{{ ucfirst(preg_replace('/(?<=[a-z])(?=[A-Z])/', ' ', $e['indicador'])) }}: {{ $evidenciaValor($e) }}</li>@endforeach</ul></details>@endif
      </article>
    @empty
      <p>No hay recomendaciones para los datos disponibles.</p>
    @endforelse
    </div>
    <p class="finanzas-muted analisis-nota-ia">{{ $datos['datosSuficientesIa'] ? 'Hay ingresos y gastos registrados para una futura evaluación de IA.' : 'Faltan registros de ingresos o gastos para una futura evaluación de IA.' }} La integración con OpenAI todavía no está habilitada.</p>
  </x-card>
</div>
@endsection
