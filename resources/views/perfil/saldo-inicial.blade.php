@extends('layouts.app')
@section('title', 'Saldo inicial - Smart Ahorro')
@section('page-title', 'Mi Perfil · Saldo inicial')
@section('page-subtitle', 'Registra el punto de partida de tus finanzas y consulta sus correcciones.')

@section('content')
@if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_PERFIL'))
<p><a href="{{ route('perfil.edit') }}">← Volver a Mi Perfil</a></p>
@endif
@php
  $montoAnterior = old('monto');
  $motivoAnterior = old('motivo');
  $claveAnterior = old('clave_idempotencia');
  // La API entrega fechas locales de Colombia. Formatear solo para mostrar,
  // sin convertir la zona horaria ni modificar la referencia original.
  $formatearFecha = static function (string $valor): array {
    $meses = [
      1 => 'enero',
      'febrero',
      'marzo',
      'abril',
      'mayo',
      'junio',
      'julio',
      'agosto',
      'septiembre',
      'octubre',
      'noviembre',
      'diciembre'
    ];
    $tieneHora = strlen($valor) > 10;
    $fecha = \DateTimeImmutable::createFromFormat(
      $tieneHora ? '!Y-m-d\\TH:i:s' : '!Y-m-d',
      substr($valor, 0, $tieneHora ? 19 : 10),
      new \DateTimeZone('America/Bogota')
    );
    return [
      'fecha' => $fecha->format('j') . ' de ' . $meses[(int) $fecha->format('n')] . ' de ' . $fecha->format('Y'),
      'hora' => $tieneHora ? $fecha->format('g:i') . ' ' . ($fecha->format('a') === 'am' ? 'a. m.' : 'p. m.') : null,
    ];
  };
@endphp
@if ($errors->any())
  <x-alerta tipo="error">
    @foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach
  </x-alerta>
@endif
<x-card titulo="Saldo inicial disponible">
  @if ($saldo['montoInicialVigente'] === null)
    <p>Registra el dinero libre que tienes disponible, sin incluir el ahorro inicial de tus metas. El momento del registro
      será el corte fijo. Los movimientos posteriores actualizarán el saldo incluso el mismo día. Puedes registrar cero.
    </p>
    <form method="POST" action="{{ route('perfil.saldo.registrar') }}">
      @csrf
      <div class="campo">
        <label for="monto">Monto inicial (COP)</label>
        <div class="currency-field">
          <span class="currency-prefix">$ COP</span>
          <input id="monto" @error('monto') aria-invalid="true" aria-describedby="error-monto" @enderror name="monto" type="number" data-currency-input inputmode="decimal" min="0" max="9999999999.99" step="0.01"
            required value="{{ is_scalar($montoAnterior) ? $montoAnterior : '' }}" />
        </div>
          @error('monto')<small class="campo-error" id="error-monto">{{ $message }}</small>@enderror
        <small>Sin separador de miles. La fecha y hora de referencia se establecen automáticamente y no pueden
          modificarse.</small>
      </div>
      <button type="submit" class="btn-primario">Registrar saldo inicial</button>
    </form>
  @else
  <div style="display:flex; flex-wrap:wrap; gap:24px; margin-bottom:16px;">
    <div><small>Monto inicial vigente</small>
      <h3>${{ number_format($saldo['montoInicialVigente'], 2, ',', '.') }}</h3>
    </div>
    @php($referenciaVisible = $formatearFecha($saldo['fechaHoraReferencia'] ?? $saldo['fechaReferencia']))
    <div>
      <small>Fecha de registro del saldo inicial</small>
      <h3>{{ $referenciaVisible['fecha'] }}</h3>
      @if ($referenciaVisible['hora'] !== null)
        <p>{{ $referenciaVisible['hora'] }}</p>
        <small>Hora de Colombia</small>
      @else
        <small>Registro anterior sin hora: se conserva la regla desde el día siguiente.</small>
      @endif
    </div>
    <div>
      <small>Saldo disponible</small>
      @if ($saldo['saldoActual'] !== null && $saldo['saldoActual'] < 0)
        <h3 class="monto-negativo">{{ '$' . number_format($saldo['saldoActual'], 2, ',', '.') }}</h3>
      @else
        <h3 style="color:var(--texto-principal);">
          {{ $saldo['saldoActual'] === null ? 'No disponible' : '$' . number_format($saldo['saldoActual'], 2, ',', '.') }}
        </h3>
      @endif
    </div>
  </div>
  @if ($saldo['saldoActual'] !== null && $saldo['saldoActual'] < 0)
    <x-alerta tipo="error">Tu saldo disponible es negativo. La corrección queda registrada; no es un gasto nuevo. Revisa
      tu información antes de registrar nuevos gastos.</x-alerta>
  @endif
  @if ($saldo['saldoActual'] === null)
    <x-alerta tipo="error">No es posible calcular el saldo con la información actual. Si existen movimientos del día del
      corte sin hora, será necesario aclarar cuándo ocurrieron.</x-alerta>
  @endif
  <p>Corrige únicamente el monto inicial que tenías en la referencia indicada. No utilices este formulario para
    registrar ingresos, gastos ni el saldo actual. La corrección conservará el valor anterior y el motivo en el
    historial.</p>
  <form method="POST" action="{{ route('perfil.saldo.ajustar') }}">
    @csrf
    <input type="hidden" name="clave_idempotencia"
      value="{{ is_string($claveAnterior) && preg_match('/\A[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\z/', $claveAnterior) ? $claveAnterior : $clave }}" />
    <div class="campo">
      <label for="monto">Nuevo monto inicial (COP)</label>
      <div class="currency-field">
        <span class="currency-prefix">$ COP</span>
        <input id="monto" @error('monto') aria-invalid="true" aria-describedby="error-monto" @enderror name="monto" type="number" data-currency-input inputmode="decimal" min="0" max="9999999999.99" step="0.01"
          required value="{{ is_scalar($montoAnterior) ? $montoAnterior : $saldo['montoInicialVigente'] }}" />
      </div>
          @error('monto')<small class="campo-error" id="error-monto">{{ $message }}</small>@enderror
    </div>
    <div class="campo">
      <label for="motivo">Motivo de la corrección</label>
      <textarea id="motivo" name="motivo" @error('motivo') aria-invalid="true" aria-describedby="error-motivo" @enderror required maxlength="255"
        rows="3">{{ is_string($motivoAnterior) ? $motivoAnterior : '' }}</textarea>
      @error('motivo')<small class="campo-error" id="error-motivo">{{ $message }}</small>@enderror
    </div>
    <button type="submit" class="btn-primario">Registrar ajuste</button>
    <a href="{{ route('perfil.saldo.edit') }}">Limpiar formulario</a>
  </form>
  @endif
</x-card>
<div style="margin-top:20px;">
  <x-card titulo="Historial de ajustes">
    @forelse ($ajustes as $ajuste)
    <div style="padding:12px 0; border-bottom:1px solid var(--borde); overflow-wrap:anywhere;">
      <p><strong>${{ number_format($ajuste['montoAnterior'], 2, ',', '.') }}</strong> →
        <strong>${{ number_format($ajuste['montoNuevo'], 2, ',', '.') }}</strong></p>
      <p>{{ $ajuste['motivo'] }}</p>
      @php($fechaAjusteVisible = $formatearFecha($ajuste['fechaAjuste']))
      <small>{{ $fechaAjusteVisible['fecha'] }} · {{ $fechaAjusteVisible['hora'] }} (hora de Colombia) · Responsable:
        usuario #{{ $ajuste['usuarioResponsableId'] }} · Ajuste #{{ $ajuste['id'] }}</small>
    </div>
    @empty
    <p>Aún no hay ajustes registrados.</p>
    @endforelse
  </x-card>
</div>
@endsection
