@extends('layouts.app')
@section('title', 'Proyecciones y simulaciones - Smart Ahorro')
@section('page-title', 'Proyecciones y simulaciones')
@section('page-subtitle', $meta['nombreMeta'])
@section('content')
  @php
    $dinero = fn ($v) => $v === null ? 'No calculable' : '$'.number_format($v, 2, ',', '.').' COP';
    $estados = ['OBJETIVO_CUBIERTO'=>'Objetivo cubierto','SIN_APORTE'=>'Sin aporte periódico','EN_PLAZO'=>'Dentro del plazo','FUERA_DE_PLAZO'=>'Fuera del plazo','FECHA_FUERA_RANGO'=>'Fecha fuera del rango'];
    $viabilidades = ['INCOMPLETA'=>'Perfil incompleto','VIABLE'=>'Viable según la capacidad estimada','NO_VIABLE'=>'Supera la capacidad estimada'];
  @endphp
  @if ($errors->any())
    <x-alerta tipo="error">@foreach ($errors->all() as $error)<p>{{ $error }}</p>@endforeach</x-alerta>
  @endif
  <x-card titulo="Situación actual">
    <p>Fecha de cálculo: {{ $datos['fechaBase'] }}. Fecha límite real: {{ $datos['fechaLimite'] }}.</p>
    <p>Objetivo: <strong>{{ $dinero($datos['montoObjetivo']) }}</strong> · Reserva: {{ $dinero($datos['montoReservado']) }} · Pendiente: {{ $dinero($datos['montoPendiente']) }}.</p>
    <p>Capacidad mensual declarada: {{ $dinero($datos['capacidad']['capacidadMensual']) }}.</p>
    <p>Los resultados son estimaciones y no confirman aportes ni planes.</p>
  </x-card>
  <div style="margin-top:20px;">
    <x-card titulo="Proyección del plan vigente">
      @if ($v = $datos['planVigente'])
        <p>@if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_PLANES'))<a href="{{ route('planes.detalle', $v['planId']) }}">Consultar plan #{{ $v['planId'] }}</a>@else Plan #{{ $v['planId'] }} @endif · {{ ucfirst($v['frecuencia']) }} · {{ $dinero($v['montoAporte']) }}</p>
        <p>Cuotas pendientes: {{ $dinero($v['pendienteCuotas']) }} · Pendiente vencido: {{ $dinero($v['pendienteVencido']) }}</p>
        <p>Importe futuro proyectado según calendario: {{ $dinero($v['proyectadoCalendario']) }}</p>
        <p>Faltante tras las cuotas existentes: {{ $dinero($v['faltanteCalendario']) }}</p>
        <p>Importe futuro al vencimiento: {{ $dinero($v['proyectadoAlVencimiento']) }} · Faltante al vencimiento: {{ $dinero($v['faltanteAlVencimiento']) }}</p>
        <p><strong>Fecha estimada:</strong> {{ $v['fechaEstimada'] ?? 'Sin estimación con las cuotas vigentes' }}</p>
        @include('metas.simulacion.evaluacion', ['evaluacion'=>$v['evaluacion']])
      @else
        <p>No hay un plan activo para esta meta. Puedes evaluar alternativas sin crear un plan.</p>
      @endif
    </x-card>
  </div>
  <div style="margin-top:20px;">
    <x-card titulo="Comparar alternativas">
      <p>Evalúa hasta tres alternativas. Deja el objetivo y plazo vacíos para utilizar los de la meta. El plazo total se cuenta desde {{ $datos['fechaInicio'] }}, no desde hoy. Usa punto decimal y no incluyas separadores de miles.</p>
      <form method="POST" action="{{ route('metas.simulacion.comparar', $meta['id']) }}">
        @csrf
        <div style="display:grid; grid-template-columns:repeat(auto-fit,minmax(min(100%,240px),1fr));gap:16px;">
          @for ($i = 0; $i < 3; $i++)
            <fieldset class="ahorro-escenario">
              <legend>Alternativa {{ $i+1 }}</legend>
              <div class="campo">
                <label for="objetivo-{{ $i }}">Objetivo (COP)</label>
                <input id="objetivo-{{ $i }}" name="escenarios[{{ $i }}][montoObjetivo]" type="text" inputmode="decimal" data-currency-input pattern="[0-9]{1,10}(\.[0-9]{1,2})?" value="{{ old('escenarios.'.$i.'.montoObjetivo', $escenarios[$i]['montoObjetivo'] ?? '') }}" />
              </div>
              <div class="campo">
                <label for="plazo-{{ $i }}">Plazo total (meses)</label>
                <input id="plazo-{{ $i }}" name="escenarios[{{ $i }}][plazoMeses]" type="number" min="1" max="120" step="1" value="{{ old('escenarios.'.$i.'.plazoMeses', $escenarios[$i]['plazoMeses'] ?? '') }}" />
              </div>
              <div class="campo">
                <label for="frecuencia-{{ $i }}">Frecuencia</label>
                <select id="frecuencia-{{ $i }}" name="escenarios[{{ $i }}][frecuencia]">
                  @foreach (['mensual','quincenal','semanal'] as $f)
                    <option value="{{ $f }}" @selected(old('escenarios.'.$i.'.frecuencia', $escenarios[$i]['frecuencia'] ?? 'mensual') === $f)>{{ ucfirst($f) }}</option>
                  @endforeach
                </select>
              </div>
              <div class="campo">
                <label for="aporte-{{ $i }}">Aporte periódico (COP)</label>
                <small>Deja vacío para omitir esta alternativa; escribe 0 para simular sin aportes.</small>
                <input id="aporte-{{ $i }}" name="escenarios[{{ $i }}][montoAporte]" type="text" inputmode="decimal" data-currency-input pattern="[0-9]{1,10}(\.[0-9]{1,2})?" value="{{ old('escenarios.'.$i.'.montoAporte', $escenarios[$i]['montoAporte'] ?? '') }}" />
              </div>
            </fieldset>
          @endfor
        </div>
        <button type="submit" class="btn-gradiente">Comparar escenarios</button>
        <a class="btn-secundario" href="{{ route('metas.simulacion.index', $meta['id']) }}">Limpiar simulación</a>
      </form>
    </x-card>
  </div>
  @if (count($datos['alternativas']))
    <div style="margin-top:20px;display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,280px),1fr));gap:16px;">
      @foreach ($datos['alternativas'] as $a)
        @php($p = $a['proyeccion'])
        <x-card :titulo="'Resultado alternativa '.$a['numero']">
          <p><x-badge :tipo="in_array($p['estado'], ['OBJETIVO_CUBIERTO', 'EN_PLAZO'], true) ? 'cumplida' : ($p['estado'] === 'FUERA_DE_PLAZO' ? 'variable' : 'neutro')">{{ $estados[$p['estado']] }}</x-badge></p>
          <p>Objetivo: {{ $dinero($p['montoObjetivo']) }} · Pendiente: {{ $dinero($p['montoPendiente']) }}</p>
          <p>Aporte: {{ $dinero($p['aportePeriodico']) }} · {{ ucfirst($p['frecuencia']) }}</p>
          <p>Plazo total: {{ $a['plazoMeses'] }} meses · Fecha límite: {{ $p['fechaLimite'] }}</p>
          <p>Fecha estimada: <strong>{{ $p['fechaEstimada'] ?? 'Sin estimación' }}</strong></p>
          <p>Aportes necesarios: {{ $p['aportesNecesarios'] ?? 'No calculable' }} · Días estimados: {{ $p['diasEstimados'] ?? 'No calculable' }}</p>
          <p>Importe futuro al vencimiento: {{ $dinero($p['programadoAlVencimiento']) }} · Faltante: {{ $dinero($p['faltanteAlVencimiento']) }}</p>
          @include('metas.simulacion.evaluacion', ['evaluacion'=>$a['evaluacion']])
          <details class="ahorro-detalle"><summary>Supuestos de esta proyección</summary><ul>@foreach ($p['supuestos'] as $s)<li>{{ $s }}</li>@endforeach</ul></details>
        </x-card>
      @endforeach
    </div>
  @endif
  <div style="margin-top:20px;">
    <x-card titulo="Supuestos y limitaciones"><ul>@foreach ($datos['supuestos'] as $s)<li>{{ $s }}</li>@endforeach</ul></x-card>
  </div>
  <p>@if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_METAS'))<a class="btn-secundario" href="{{ route('metas.show', $meta['id']) }}">Volver a la meta</a>@endif @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_PLANES'))<a class="btn-secundario" href="{{ route('metas.planes.index', $meta['id']) }}">Consultar planes</a>@endif</p>
@endsection
