<x-card titulo="Saldo disponible" class="movimientos-saldo">
  @if ($saldo !== null && $saldo['fechaReferencia'] !== null)
    <x-slot:acciones>
      <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary>
        <div class="dashboard-info-panel">
          <small>Los movimientos anteriores o iguales al corte inicial no vuelven a afectar el saldo disponible. Corte: {{ $saldo['fechaHoraReferencia'] ?? $saldo['fechaReferencia'] }} (Colombia).</small>
        </div>
      </details>
    </x-slot:acciones>
  @endif
  <span class="movimientos-saldo-icono" aria-hidden="true"><i class="fa-solid fa-wallet"></i></span>
  <div class="movimientos-saldo-cuerpo">
  @if ($saldo === null)
    <p class="movimientos-saldo-aviso">No tienes permiso para consultar el saldo disponible. Spring Boot verificará las reglas financieras de cada operación.</p>
  @elseif ($saldo['montoInicialVigente'] === null)
    <p class="movimientos-saldo-aviso">Sin saldo inicial disponible registrado. Puedes registrar ingresos, pero debes configurar el saldo para registrar gastos.</p>
    <a href="{{ route('perfil.saldo.edit') }}" class="btn-primario movimientos-saldo-boton"><i class="fa-solid fa-gear" aria-hidden="true"></i> Configurar saldo inicial</a>
  @elseif ($saldo['saldoActual'] === null)
    <p class="movimientos-saldo-aviso">Saldo disponible no calculable con la información actual. Revisa los movimientos históricos sin hora.</p>
  @else
    <p class="movimientos-saldo-monto {{ $saldo['saldoActual'] < 0 ? 'monto-negativo' : '' }}">${{ number_format($saldo['saldoActual'], 2, ',', '.') }}</p>
    @if ($saldo['saldoActual'] < 0)
      <x-alerta tipo="aviso">Tu saldo disponible es negativo. No se permiten operaciones que lo empeoren.</x-alerta>
    @endif
  @endif
  </div>
</x-card>
