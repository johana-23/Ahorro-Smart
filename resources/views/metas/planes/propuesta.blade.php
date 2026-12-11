@extends('layouts.app')
@section('title', 'Propuesta de ahorro - Smart Ahorro')
@section('page-title', 'Propuesta de ahorro')
@section('page-subtitle', $meta['nombreMeta'])
@section('content')
  @php
    $e = $propuesta['evaluacion'];
    $c = $e['elegido'];
    $advertencia = $e['viabilidadElegido'] !== 'VIABLE' || !$c['cubreObjetivo'];
    $estados = ['VIABLE'=>'Viable', 'NO_VIABLE'=>'No viable con la capacidad estimada', 'INCOMPLETA'=>'Información financiera incompleta'];
  @endphp
  <x-card titulo="Resultado de la evaluación">
    <p><strong>Capacidad mensual:</strong> {{ $e['capacidad']['capacidadMensual'] === null ? 'Sin información suficiente' : '$'.number_format($e['capacidad']['capacidadMensual'], 2, ',', '.').' COP' }}</p>
    <p><strong>Aporte requerido:</strong> ${{ number_format($e['requerido']['aporteRequerido'], 2, ',', '.') }} COP · {{ $estados[$e['viabilidadRequerido']] }}</p>
    <p><strong>Aporte sugerido:</strong> {{ $e['aporteSugerido'] === null || $e['aporteSugerido'] <= 0 ? 'No hay sugerencia positiva' : '$'.number_format($e['aporteSugerido'], 2, ',', '.').' COP' }}</p>
    <p><strong>Aporte evaluado:</strong> ${{ number_format($c['aporteEvaluado'], 2, ',', '.') }} COP · {{ ucfirst($c['frecuencia']) }}</p>
    <p><strong>Viabilidad del aporte evaluado:</strong> {{ $estados[$e['viabilidadElegido']] }}</p>
    <p><strong>Total programado:</strong> ${{ number_format($c['totalProgramado'], 2, ',', '.') }} COP</p>
    <p><strong>Faltante al vencimiento:</strong> ${{ number_format($c['faltanteAlVencimiento'], 2, ',', '.') }} COP</p>
    @if ($e['viabilidadRequerido'] !== 'VIABLE' || $advertencia)
      <x-alerta tipo="aviso">Revisa el plazo, el objetivo, el aporte o los datos de tu perfil financiero. Las cuotas son estimaciones, no dinero disponible ni reservado.</x-alerta>
    @endif
    @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_PERFIL'))
      <a href="{{ route('perfil.edit') }}" class="btn-secundario">Revisar perfil financiero</a>
    @endif
    <a href="{{ route('metas.planes.index', $meta['id']) }}" class="btn-secundario">Ajustar propuesta</a>
  </x-card>
  <div style="margin-top:20px;">
    <x-card titulo="Capacidad por mes">
      <div class="tabla-desplazable tabla-ahorro" role="region" aria-label="Capacidad mensual por período" tabindex="0"><table class="tabla-lista" aria-label="Capacidad mensual por período">
        <thead><tr><th scope="col">Mes</th><th scope="col">Otros planes</th><th scope="col">Capacidad restante</th><th scope="col">Aporte evaluado</th></tr></thead>
        <tbody>@foreach ($e['meses'] as $m)
          <tr><td>{{ $m['periodo'] }}</td><td>${{ number_format($m['otrosPlanes'], 2, ',', '.') }}</td><td>{{ $m['capacidadRestante'] === null ? 'Desconocida' : '$'.number_format($m['capacidadRestante'], 2, ',', '.') }}</td><td>${{ number_format($m['aporteElegido'], 2, ',', '.') }}</td></tr>
        @endforeach</tbody>
      </table></div>
    </x-card>
  </div>
  <div style="margin-top:20px;">
    <x-card titulo="Calendario propuesto">
      <div class="tabla-desplazable tabla-ahorro" role="region" aria-label="Calendario propuesto" tabindex="0"><table class="tabla-lista" aria-label="Calendario propuesto">
        <thead><tr><th scope="col">Fecha</th><th scope="col">Cuota esperada (COP)</th></tr></thead>
        <tbody>@forelse ($c['cuotas'] as $cuota)
          <tr><td>{{ $cuota['fecha'] }}</td><td>${{ number_format($cuota['montoEsperado'], 2, ',', '.') }}</td></tr>
        @empty <tr><td colspan="2">No hay cuotas para confirmar.</td></tr> @endforelse</tbody>
      </table></div>
      @if (count($c['cuotas']) > 0 && $c['aporteEvaluado'] > 0)
        <form method="POST" action="{{ route('metas.planes.confirmar', $meta['id']) }}" style="margin-top:16px;">
          @csrf
          <input type="hidden" name="clave_idempotencia" value="{{ $clave }}" />
          @if ($propuesta['planActivoId'] !== null)
            <div class="campo"><label for="estado_anterior">Plan activo anterior #{{ $propuesta['planActivoId'] }}</label>
              <select name="estado_anterior" id="estado_anterior" required><option value="">Selecciona una opción</option><option value="pausado">Pausar y conservar historial</option><option value="finalizado">Finalizar y conservar historial</option></select>
            </div>
          @endif
          @if ($advertencia)
            <p><label class="ahorro-confirmacion"><input type="checkbox" name="acepta_advertencias" value="1" required /> Entiendo las advertencias de viabilidad o cobertura y elijo este plan.</label></p>
          @endif
          <p>Confirmar el plan no descuenta dinero. Spring Boot verificará nuevamente las condiciones antes de guardarlo.</p>
          <button class="btn-gradiente" type="submit">Confirmar plan</button>
        </form>
      @endif
    </x-card>
  </div>
  <p><a class="btn-secundario" href="{{ route('metas.planes.index', $meta['id']) }}">Volver a planes</a></p>
@endsection
