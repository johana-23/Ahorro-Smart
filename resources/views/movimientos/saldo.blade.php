<x-card titulo="Saldo disponible">
  @if ($saldo['montoInicialVigente'] === null)
    <p style="overflow-wrap:anywhere;">Sin saldo inicial disponible registrado. Puedes registrar ingresos, pero debes configurar el saldo para registrar gastos.</p>
    <a href="{{ route('perfil.edit') }}" class="btn-secundario">Configurar saldo inicial</a>
  @elseif ($saldo['saldoActual'] === null)
    <p style="overflow-wrap:anywhere;">Saldo disponible no calculable con la información actual. Revisa los movimientos históricos sin hora.</p>
  @else
    <p style="font-size:clamp(20px,2.5vw,24px);font-weight:600;margin:0 0 8px;overflow-wrap:anywhere;">${{ number_format($saldo['saldoActual'], 2, ',', '.') }}</p>
    @if ($saldo['saldoActual'] < 0)
      <p style="overflow-wrap:anywhere;">Tu saldo disponible es negativo. No se permiten operaciones que lo empeoren.</p>
    @endif
  @endif
  @if ($saldo['fechaReferencia'] !== null)
    <small style="display:block;margin-top:8px;overflow-wrap:anywhere;">Los movimientos anteriores o iguales al corte inicial no vuelven a afectar el saldo disponible. Corte: {{ $saldo['fechaHoraReferencia'] ?? $saldo['fechaReferencia'] }} (Colombia).</small>
  @endif
</x-card>