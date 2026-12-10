@extends('layouts.app')
@section('title', 'Planes de ahorro - Smart Ahorro')
@section('page-title', 'Planes de ahorro')
@section('page-subtitle', $meta['nombreMeta'])
@section('content')
  @if ($errors->any())
    <x-alerta tipo="error">@foreach ($errors->all() as $error) <p>{{ $error }}</p> @endforeach</x-alerta>
  @endif
  @if ($pendiente)
    <x-card titulo="Confirmación pendiente">
      <p>No se pudo confirmar una solicitud anterior. Reintenta la misma operación antes de generar otro plan para esta meta.</p>
      <p>Frecuencia: {{ ucfirst($pendiente['frecuencia']) }}. Aporte: ${{ number_format($pendiente['montoAporte'], 2, ',', '.') }} COP.</p>
      <form method="POST" action="{{ route('metas.planes.confirmar', $meta['id']) }}">
        @csrf
        <input type="hidden" name="clave_idempotencia" value="{{ $pendiente['claveIdempotencia'] }}" />
        <button class="btn-gradiente" type="submit">Reintentar confirmación</button>
      </form>
    </x-card>
  @elseif ($meta['estadoMeta'] === 'en_progreso' || $meta['estadoMeta'] === null)
    <x-card titulo="Proponer un plan">
      @if ($meta['estadoMeta'] !== null)
        <p>Monto pendiente: <strong>${{ number_format($meta['montoPendiente'], 2, ',', '.') }} COP</strong>. Fecha límite: {{ $meta['fechaLimite'] }}.</p>
      @else
        <p>El detalle de la meta no está autorizado. Spring Boot verificará el estado y evaluará las condiciones de la propuesta.</p>
      @endif
      <p>El cálculo considera tu perfil financiero y las cuotas pendientes de otros planes activos.</p>
      <form method="POST" action="{{ route('metas.planes.propuesta', $meta['id']) }}">
        @csrf
        <div class="campo">
          <label for="frecuencia">Frecuencia de ahorro</label>
          <select id="frecuencia" @error('frecuencia') aria-invalid="true" aria-describedby="error-frecuencia" @enderror name="frecuencia" required>
            @foreach (['mensual','quincenal','semanal'] as $f)
              <option value="{{ $f }}" @selected(old('frecuencia', 'mensual') === $f)>{{ ucfirst($f) }}</option>
            @endforeach
          </select>
          @error('frecuencia')<small class="campo-error" id="error-frecuencia">{{ $message }}</small>@enderror
        </div>
        <div class="campo">
          <label for="monto_aporte">Aporte personalizado (opcional)</label>
          <small>Déjalo vacío para evaluar la sugerencia automática. Si no hay una sugerencia positiva, se mostrará el aporte requerido como escenario teórico.</small>
          <div class="currency-field"><span class="currency-prefix">$ COP</span><input type="text" inputmode="decimal" data-currency-input pattern="[0-9]{1,10}([.,][0-9]{1,2})?" id="monto_aporte" @error('monto_aporte') aria-invalid="true" aria-describedby="error-monto_aporte" @enderror name="monto_aporte" value="{{ old('monto_aporte') }}" /></div>
          @error('monto_aporte')<small class="campo-error" id="error-monto_aporte">{{ $message }}</small>@enderror
          <small>Sin separadores de miles, máximo dos decimales.</small>
        </div>
        <button type="submit" class="btn-gradiente">Evaluar propuesta</button>
      </form>
    </x-card>
  @else
    <x-card><p>La meta no está en progreso. Puedes consultar sus planes históricos.</p></x-card>
  @endif
  <div style="margin-top:20px;">
    <x-card titulo="Historial de planes">
      @forelse ($planes as $plan)
        <div style="border-bottom:1px solid var(--borde); padding:12px 0;">
          <p><strong>Plan #{{ $plan['id'] }}</strong> · <x-badge :tipo="$plan['estado'] === 'activo' ? 'progreso' : ($plan['estado'] === 'cumplido' ? 'cumplida' : 'neutro')">{{ ucfirst($plan['estado']) }}</x-badge></p>
          <p>${{ number_format($plan['montoAporte'], 2, ',', '.') }} COP · {{ ucfirst($plan['frecuencia']) }}</p>
          <p>{{ $plan['fechaInicio'] }} — {{ $plan['fechaFin'] ?? 'Sin fecha límite registrada' }}</p>
          <a class="btn-secundario" href="{{ route('planes.detalle', $plan['id']) }}">Consultar calendario</a>
        </div>
      @empty
        <p>Todavía no hay planes registrados.</p>
      @endforelse
    </x-card>
  </div>
  @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_METAS'))
    <p><a class="btn-secundario" href="{{ route('metas.show', $meta['id']) }}">Volver a la meta</a></p>
  @endif
@endsection
