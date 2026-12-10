<x-card titulo="Saldo disponible">
  @if ($saldo === null)
    <p>No tienes permiso para consultar el saldo disponible. Spring Boot verificará las reglas financieras de cada operación.</p>
  @elseif ($saldo['montoInicialVigente'] === null)
    <p>Sin saldo inicial disponible registrado. Puedes registrar ingresos, pero debes configurar el saldo para registrar gastos.</p>
    <a href="{{ route('perfil.saldo.edit') }}" class="btn-secundario">Configurar saldo inicial</a>
  @elseif ($saldo['saldoActual'] === null)
    <p>Saldo disponible no calculable con la información actual. Revisa los movimientos históricos sin hora.</p>
  @else
    <p class="{{ $saldo['saldoActual'] < 0 ? 'monto-negativo' : '' }}" style="font-size:1.4rem;font-weight:600;">${{ number_format($saldo['saldoActual'], 2, ',', '.') }}</p>
    @if ($saldo['saldoActual'] < 0)
      <x-alerta tipo="aviso">Tu saldo disponible es negativo. No se permiten operaciones que lo empeoren.</x-alerta>
    @endif
  @endif
  @if ($saldo !== null && $saldo['fechaReferencia'] !== null)
    <small>Los movimientos anteriores o iguales al corte inicial no vuelven a afectar el saldo disponible. Corte: {{ $saldo['fechaHoraReferencia'] ?? $saldo['fechaReferencia'] }} (Colombia).</small>
  @endif
</x-card>
