@extends('layouts.app')

@section('title', 'Dashboard - Smart Ahorro')
@section('page-title')
  Hola, {{ $nombreUsuario }} 👋
@endsection
@section('page-subtitle', 'Este es el resumen de tu salud financiera hoy.')

@section('content')
  <div style="display:grid; grid-template-columns:repeat(auto-fit,minmax(200px,1fr)); gap:16px; margin-bottom:16px;">
    <x-card titulo="Saldo disponible real">
      @if ($perfil->saldo_actual === null)
        <p>Sin saldo inicial disponible registrado.</p>
        <small>El registro del saldo inicial se habilitará al migrar su módulo.</small>
      @else
        <h2>${{ number_format($perfil->saldo_actual, 2, ',', '.') }}</h2>
        <small>Fecha de referencia: {{ $perfil->fecha_referencia }}</small>
      @endif
    </x-card>
    <x-card titulo="Ahorro reservado en metas">
      <h2>${{ number_format($perfil->ahorro_reservado, 2, ',', '.') }}</h2>
      <small>No forma parte del saldo disponible.</small>
    </x-card>
    <x-card titulo="Dinero de bolsillo estimado">
      @if ($perfil->dinero_bolsillo_estimado === null)
        <p>Completa tu perfil financiero cuando esté disponible.</p>
      @else
        <h2>${{ number_format($perfil->dinero_bolsillo_estimado, 2, ',', '.') }}</h2>
        <small>Ingresos aproximados menos gastos mensuales declarados. No es saldo real ni capacidad de ahorro
          definitiva.</small>
      @endif
    </x-card>
  </div>
  <div style="margin-bottom:16px;">
    <x-card titulo="Balance del período">
      <p>{{ $analisis['inicio'] }} a {{ $analisis['fin'] }}</p>
      <div style="display:flex; gap:24px; flex-wrap:wrap;">
        <span>Ingresos: ${{ number_format($analisis['ingresos'], 2, ',', '.') }}</span>
        <span>Gastos: ${{ number_format($analisis['gastos'], 2, ',', '.') }}</span>
        <strong>Balance: ${{ number_format($analisis['balance'], 2, ',', '.') }}</strong>
      </div>
    </x-card>
  </div>

  <div style="display:grid; grid-template-columns: 1fr 1fr; gap:16px; margin-bottom:16px;">

    {{-- SEMÁFORO FINANCIERO (RF-025) --}}
    <x-card titulo="Semáforo financiero">
      <div style="display:flex; align-items:center; gap:12px;">
        <span class="semaforo-punto semaforo-{{ $semaforo['color'] }}"
          style="width:28px;height:28px;{{ $semaforo['color'] === 'indeterminado' ? 'background:#94a3b8;' : '' }}"></span>
        <div>
          <p style="margin:0; font-weight:600; text-transform:capitalize;">{{ $semaforo['color'] }}</p>
          <p style="margin:0; font-size:13px; color:var(--texto-secundario);">{{ $semaforo['mensaje'] }}</p>
          <small>Referencia: {{ $semaforo['inicio'] }} a {{ $semaforo['fin'] }}</small>
        </div>
      </div>
    </x-card>

    {{-- PLANTA DE AHORRO (RF-026) --}}
    <x-card titulo="Planta de ahorro">
      <div class="planta-card">
        <div class="planta-emoji">{{ $planta->emoji }}</div>
        <p class="planta-estado-{{ $planta->estado_planta }}" style="font-weight:600; margin:8px 0 4px 0;">
          {{ $planta->mensaje }}
        </p>
        @if ($planta->estado_planta !== 'floreciendo' && $metas->isNotEmpty())
          <button type="button" class="btn-primario" disabled
            style="display:inline-block; margin-top:6px; opacity:.65; cursor:not-allowed;"
            title="Metas de ahorro en migración">Cuidar planta (en migración)</button>
        @endif
      </div>
    </x-card>
  </div>

  <div style="display:grid; grid-template-columns: 2fr 1fr; gap:16px; margin-bottom:16px;">

    {{-- METAS ACTIVAS --}}
    <x-card titulo="Tus metas activas">
      <x-slot:acciones>
        <span role="link" aria-disabled="true" style="font-size:13px; color:var(--texto-secundario); cursor:not-allowed;"
          title="Metas de ahorro en migración">Ver todas (en migración)</span>
      </x-slot:acciones>

      @if ($metas->isEmpty())
        <p style="color:var(--texto-secundario); margin:0;">Aún no tienes metas activas. <span role="link"
            aria-disabled="true" style="cursor:not-allowed;" title="Metas de ahorro en migración">Crea una cuando el módulo
            esté disponible</span>.</p>
      @else
        @foreach ($metas as $meta)
          <div style="margin-bottom:14px;">
            <div style="display:flex; justify-content:space-between; font-size:14px;">
              <span>{{ $meta->nombre_meta }}</span>
              <span style="color:var(--texto-secundario);">{{ $meta->progreso }}%</span>
            </div>
            <x-progress-bar :porcentaje="$meta->progreso" />
          </div>
        @endforeach
      @endif
    </x-card>

    {{-- RECOMENDACIÓN (Recomendación determinista) --}}
    <x-card titulo="💡 Recomendación para ti (reglas)">
      <p style="margin:0; font-size:14px;">{{ $recomendacion }}</p>
    </x-card>
  </div>

  {{-- ÚLTIMOS MOVIMIENTOS --}}
  <x-card titulo="Últimos movimientos">
    @if ($movimientos->isEmpty())
      <p style="color:var(--texto-secundario); margin:0;">Sin movimientos recientes.</p>
    @else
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
              <td>{{ \Illuminate\Support\Carbon::parse($m['fecha'])->format('d/m/Y') }}</td>
              <td><x-badge :tipo="$m['tipo'] === 'Ingreso' ? 'cumplida' : 'variable'">{{ $m['tipo'] }}</x-badge></td>
              <td>{{ $m['descripcion'] ?: '—' }}</td>
              <td
                style="color: {{ $m['tipo'] === 'Ingreso' ? 'var(--semaforo-verde)' : 'var(--semaforo-rojo)' }}; font-weight:600;">
                {{ $m['tipo'] === 'Ingreso' ? '+' : '-' }} ${{ number_format($m['monto'], 2, ',', '.') }}
              </td>
            </tr>
          @endforeach
        </tbody>
      </table>
    @endif
  </x-card>

@endsection