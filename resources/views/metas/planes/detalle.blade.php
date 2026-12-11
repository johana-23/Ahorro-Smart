@extends('layouts.app')
@section('title', 'Detalle de plan - Smart Ahorro')
@section('page-title', 'Plan de ahorro #'.$plan['id'])
@section('page-subtitle', 'Calendario e historial de la versión')
@section('content')
  @if ($errors->any()) <x-alerta tipo="error">@foreach ($errors->all() as $error) <p>{{ $error }}</p> @endforeach</x-alerta> @endif
  <x-card titulo="Condiciones del plan">
    <p><strong>Estado:</strong> <x-badge :tipo="$plan['estado'] === 'cumplido' ? 'cumplida' : ($plan['estado'] === 'activo' ? 'progreso' : 'neutro')">{{ ucfirst($plan['estado']) }}</x-badge></p>
    <p><strong>Aporte elegido:</strong> ${{ number_format($plan['montoAporte'], 2, ',', '.') }} COP · {{ ucfirst($plan['frecuencia']) }}</p>
    <p><strong>Capacidad evaluada al confirmar:</strong> {{ $plan['capacidadEvaluada'] === null ? 'Desconocida' : '$'.number_format($plan['capacidadEvaluada'], 2, ',', '.').' COP' }}</p>
    <p><strong>Inicio:</strong> {{ $plan['fechaInicio'] }} · <strong>Límite planificado:</strong> {{ $plan['fechaFin'] ?? 'Sin fecha registrada' }}</p>
    @if ($plan['estado'] === 'activo')
      <p>Pausar o finalizar conserva todas las cuotas y el dinero ya reservado. Para cambiar condiciones, genera una nueva propuesta desde el historial de planes.</p>
      <div style="display:flex; flex-wrap:wrap; gap:8px;">
        <form method="POST" action="{{ route('planes.pausa', $plan['id']) }}">@csrf <button type="submit" class="btn-secundario">Pausar plan</button></form>
        <form method="POST" action="{{ route('planes.finalizacion', $plan['id']) }}">@csrf <button type="submit" class="btn-secundario">Finalizar plan</button></form>
      </div>
    @endif
  </x-card>
  <div style="margin-top:20px;">
    <x-card titulo="Aportes programados">
      <p>Las cuotas esperadas no son aportes reales. Registra un aporte para cubrir total o parcialmente una cuota del plan activo.</p>
      <div class="tabla-desplazable tabla-ahorro" role="region" aria-label="Cuotas programadas" tabindex="0"><table class="tabla-lista" aria-label="Cuotas programadas">
        <thead><tr><th scope="col">Fecha</th><th scope="col">Esperado (COP)</th><th scope="col">Registrado</th><th scope="col">Pendiente</th><th scope="col">Estado</th><th scope="col">Acción</th></tr></thead>
        <tbody>@forelse ($cuotas as $cuota)
          <tr><td>{{ $cuota['fecha'] }}</td><td>${{ number_format($cuota['montoEsperado'], 2, ',', '.') }}</td><td>${{ number_format($cuota['montoRegistrado'], 2, ',', '.') }}</td><td>${{ number_format($cuota['montoPendiente'], 2, ',', '.') }}</td><td>{{ ucfirst($cuota['estado']) }}</td><td>
          @if (\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_APORTES') && $plan['estado'] === 'activo' && $cuota['montoPendiente'] > 0 && !session()->has('aportes.pendiente'))
            <details class="ahorro-detalle"><summary>Registrar aporte</summary>
              <form method="POST" action="{{ route('metas.aportar', $plan['metaId']) }}">
                @csrf
                <input type="hidden" name="cuota_id" value="{{ $cuota['id'] }}" />
                <input type="hidden" name="clave_idempotencia" value="{{ \Illuminate\Support\Str::uuid() }}" />
                <div class="campo"><label for="cuota-{{ $cuota['id'] }}">Monto (COP)</label>
                <input id="cuota-{{ $cuota['id'] }}" type="number" data-currency-input name="monto" min="0.01" step="0.01" max="{{ number_format($cuota['montoPendiente'],2,'.','') }}" required /></div>
                <label class="ahorro-confirmacion"><input type="checkbox" name="confirmar" value="1" required /> Confirmo la transferencia.</label>
                <button class="btn-gradiente" type="submit">Aportar</button>
              </form>
            </details>
          @else — @endif
          </td></tr>
        @empty <tr><td colspan="6">No hay cuotas registradas.</td></tr> @endforelse</tbody>
      </table></div>
    </x-card>
  </div>
  <p><a class="btn-secundario" href="{{ route('metas.planes.index', $plan['metaId']) }}">Volver a planes</a> @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_APORTES'))<a class="btn-secundario" href="{{ route('metas.aportes.index', $plan['metaId']) }}">Historial de aportes</a>@endif</p>
@endsection
