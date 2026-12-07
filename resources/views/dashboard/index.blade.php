@extends('layouts.app')

@section('title', 'Dashboard - Smart Ahorro')
@section('page-title')
  Hola, {{ $nombreUsuario }} <span aria-hidden="true">👋</span>
@endsection
@section('page-subtitle', 'Este es el resumen de tu salud financiera hoy.')

@section('extra-css')
  <style>
    .dashboard-tarjetas-superiores {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 260px), 1fr));
      gap: 16px;
      margin-bottom: 16px;
    }

    .dashboard-dos-columnas {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: 16px;
      margin-bottom: 16px;
    }

    .dashboard-panel-principal {
      display: grid;
      grid-template-columns: minmax(0, 2fr) minmax(0, 1fr);
      gap: 16px;
      margin-bottom: 16px;
    }

    .resumen-mensual-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 190px), 1fr));
      gap: 12px;
    }

    .resumen-mensual-dato {
      padding: 14px;
      border: 1px solid var(--borde);
      border-radius: var(--radio);
      background: var(--fondo);
      min-width: 0;
    }

    .resumen-mensual-dato dt {
      font-size: 13px;
      color: var(--texto-secundario);
    }

    .resumen-mensual-dato dd {
      margin: 8px 0 0;
      font-size: clamp(18px, 2vw, 24px);
      font-weight: 700;
      overflow-wrap: anywhere;
    }

    .resumen-mensual-dato i {
      margin-right: 6px;
    }

    .resumen-mensual-dato .indicador-ingreso {
      color: #15803d;
    }

    .resumen-mensual-dato .indicador-gasto {
      color: #b91c1c;
    }

    :root[data-theme="dark"] .resumen-mensual-dato .indicador-ingreso {
      color: #86efac;
    }

    :root[data-theme="dark"] .resumen-mensual-dato .indicador-gasto {
      color: #fca5a5;
    }

    .saldo-icono {
      color: var(--primario);
      margin-left: 8px;
    }

    .semaforo-punto.semaforo-indeterminado {
      background: #94a3b8;
    }

    .tabla-lista td.movimiento-ingreso {
      color: #15803d;
      font-weight: 600;
    }

    .tabla-lista td.movimiento-gasto {
      color: var(--peligro-fondo);
      font-weight: 600;
    }

    :root[data-theme="dark"] .tabla-lista td.movimiento-ingreso {
      color: #86efac;
    }

    .tabla-scroll {
      width: 100%;
      overflow-x: auto;
      -webkit-overflow-scrolling: touch;
    }

    @media (max-width: 900px) {
      .dashboard-dos-columnas,
      .dashboard-panel-principal {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  </style>
@endsection

@section('content')
  @php
    // Las fechas ya fueron validadas por el controlador; se formatean solo para la vista.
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
    $fechaVisible = static function (string $valor) use ($meses): string {
      $fecha = \DateTimeImmutable::createFromFormat('!Y-m-d', $valor);
      return $fecha->format('j') . ' de ' . $meses[(int) $fecha->format('n')] . ' de ' . $fecha->format('Y');
    };
    $periodoVisible = static function (string $inicio, string $fin) use ($fechaVisible): string {
      if ($inicio === $fin) {
        return $fechaVisible($inicio);
      }
      if (substr($inicio, 0, 7) === substr($fin, 0, 7)) {
        return 'Del ' . (int) substr($inicio, 8, 2) . ' al ' . $fechaVisible($fin);
      }
      return 'Del ' . $fechaVisible($inicio) . ' al ' . $fechaVisible($fin);
    };
  @endphp

  <div class="dashboard-tarjetas-superiores">
    <x-card titulo="Saldo disponible">
      <x-slot:acciones><i class="fa-solid fa-wallet saldo-icono" aria-hidden="true"></i></x-slot:acciones>
      @if ($perfil->saldo_actual === null)
        @if ($perfil->fecha_referencia === null)
          <p>Sin saldo inicial disponible registrado.</p>
          <small><a href="{{ route('perfil.edit') }}">Configúralo desde Mi Perfil.</a></small>
        @else
          <p>Saldo disponible no calculable con la información actual.</p>
          <small><a href="{{ route('perfil.saldo.edit') }}">Consulta tu saldo inicial.</a></small>
        @endif
      @else
        <h2 style="font-size:clamp(24px,3vw,32px); margin:0 0 8px; overflow-wrap:anywhere;">
          ${{ number_format($perfil->saldo_actual, 2, ',', '.') }}</h2>
        <p style="margin:0 0 8px; color:var(--texto-secundario);">Dinero libre según tus movimientos registrados.</p>
        @if ($perfil->saldo_actual < 0)
          <x-alerta tipo="error">Tu saldo disponible es negativo. Revisa tu información financiera.</x-alerta>
        @endif
      @endif
    </x-card>

    <x-card titulo="Ahorro reservado en metas">
      <x-slot:acciones><i class="fa-solid fa-piggy-bank saldo-icono" aria-hidden="true"></i></x-slot:acciones>
      <h2 style="overflow-wrap:anywhere;">${{ number_format($perfil->ahorro_reservado, 2, ',', '.') }}</h2>
      <p style="margin:0 0 8px; color:var(--texto-secundario);">Dinero destinado a tus metas de ahorro.</p>
      <small>No forma parte del saldo disponible.</small>
    </x-card>
  </div>

  <div style="margin-bottom:16px;">
    <x-card titulo="Resumen financiero del mes">
      <p style="color:var(--texto-secundario);">{{ $periodoVisible($analisis['inicio'], $analisis['fin']) }}</p>
      <dl class="resumen-mensual-grid" style="margin:0;">
        <div class="resumen-mensual-dato">
          <dt><i class="fa-solid fa-arrow-down indicador-ingreso" aria-hidden="true"></i>Ingresos</dt>
          <dd class="indicador-ingreso">${{ number_format($analisis['ingresos'], 2, ',', '.') }}</dd>
        </div>
        <div class="resumen-mensual-dato">
          <dt><i class="fa-solid fa-arrow-up indicador-gasto" aria-hidden="true"></i>Gastos</dt>
          <dd class="indicador-gasto">${{ number_format($analisis['gastos'], 2, ',', '.') }}</dd>
        </div>
        <div class="resumen-mensual-dato">
          <dt><i class="fa-solid fa-chart-column" aria-hidden="true"></i>Resultado del mes</dt>
          <dd
            class="{{ $analisis['balance'] < 0 ? 'indicador-gasto' : ($analisis['balance'] > 0 ? 'indicador-ingreso' : '') }}">
            ${{ number_format($analisis['balance'], 2, ',', '.') }}</dd>
        </div>
      </dl>
      <p style="margin:10px 0 0; font-size:13px; color:var(--texto-secundario);">Si el resultado es positivo, indica
        cuánto
        dinero te quedó de tus ingresos este mes, antes de los aportes a metas. Si es negativo, gastaste más de lo que
        recibiste. No es un saldo adicional.</p>
    </x-card>
  </div>

  <div class="dashboard-dos-columnas">
    {{-- SEMÁFORO FINANCIERO (RF-025) --}}
    <x-card titulo="Semáforo financiero">
      <div style="display:flex; align-items:center; gap:12px;">
        <span class="semaforo-punto semaforo-{{ $semaforo['color'] }}" style="width:28px;height:28px;"
          aria-hidden="true"></span>
        <div style="min-width:0;">
          <p style="margin:0; font-weight:600; text-transform:capitalize;">{{ $semaforo['color'] }}</p>
          <p style="margin:0; font-size:13px; color:var(--texto-secundario);">{{ $semaforo['mensaje'] }}</p>
          <small>Referencia: {{ $periodoVisible($semaforo['inicio'], $semaforo['fin']) }}</small>
        </div>
      </div>
    </x-card>

    {{-- PLANTA DE AHORRO (RF-026) --}}
    <x-card titulo="Planta de ahorro">
      <div class="planta-card">
        <div class="planta-emoji" aria-hidden="true">{{ $planta->emoji }}</div>
        <p class="planta-estado-{{ $planta->estado_planta }}" style="font-weight:600; margin:8px 0 4px 0;">
          {{ $planta->mensaje }}
        </p>
        @if ($planta->estado_planta !== 'floreciendo' && $metas->isNotEmpty())
          <button type="button" class="btn-primario" disabled aria-disabled="true"
            style="display:inline-block; margin-top:6px; opacity:.65; cursor:not-allowed;"
            title="Metas de ahorro en migración">Cuidar planta (en migración)</button>
        @endif
      </div>
    </x-card>
  </div>

  <div class="dashboard-panel-principal">
    {{-- METAS ACTIVAS --}}
    <x-card titulo="Tus metas activas">
      <x-slot:acciones>
        <span aria-disabled="true" style="font-size:13px; color:var(--texto-secundario); cursor:not-allowed;"
          title="Metas de ahorro en migración">Ver todas (en migración)</span>
      </x-slot:acciones>

      @if ($metas->isEmpty())
        <p style="color:var(--texto-secundario); margin:0;">Aún no tienes metas activas. <span
            aria-disabled="true" style="cursor:not-allowed;" title="Metas de ahorro en migración">Crea una cuando el módulo
            esté disponible</span>.</p>
      @else
        @foreach ($metas as $meta)
          <div style="margin-bottom:14px;">
            <div style="display:flex; justify-content:space-between; gap:8px; font-size:14px;">
              <span>{{ $meta->nombre_meta }}</span>
              <span style="color:var(--texto-secundario);">{{ $meta->progreso }}%</span>
            </div>
            <x-progress-bar :porcentaje="$meta->progreso" />
          </div>
        @endforeach
      @endif
    </x-card>

    {{-- RECOMENDACIÓN (Recomendación determinista) --}}
    <x-card titulo="Recomendación para ti (reglas)">
      <p style="margin:0; font-size:14px;">{{ $recomendacion }}</p>
    </x-card>
  </div>

  {{-- ÚLTIMOS MOVIMIENTOS --}}
  <x-card titulo="Últimos movimientos">
    @if ($movimientos->isEmpty())
      <p style="color:var(--texto-secundario); margin:0;">Sin movimientos recientes.</p>
    @else
      <div class="tabla-scroll">
        <table class="tabla-lista">
          <thead>
            <tr>
              <th>Fecha</th>
              <th>Tipo</th>
              <th>Descripción</th>
              <th>Monto</th>
            </tr>
          </thead>
          <tbody>
            @foreach ($movimientos as $m)
              <tr>
                <td>{{ $fechaVisible($m['fecha']) }}<br /><small>{{ $m['hora'] ?? 'Hora desconocida' }}</small></td>
                <td><x-badge :tipo="$m['tipo'] === 'Ingreso' ? 'cumplida' : 'variable'">{{ $m['tipo'] }}</x-badge></td>
                <td>{{ $m['descripcion'] ?: '—' }}</td>
                <td class="{{ $m['tipo'] === 'Ingreso' ? 'movimiento-ingreso' : 'movimiento-gasto' }}"
                  style="white-space:nowrap;">
                  {{ $m['tipo'] === 'Ingreso' ? '+' : '-' }} ${{ number_format($m['monto'], 2, ',', '.') }}
                </td>
              </tr>
            @endforeach
          </tbody>
        </table>
      </div>
    @endif
  </x-card>

@endsection