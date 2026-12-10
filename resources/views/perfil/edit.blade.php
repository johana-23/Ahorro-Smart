@extends('layouts.app')

@section('title', 'Mi Perfil - Smart Ahorro')
@section('page-title', 'Mi Perfil')
@section('page-subtitle', 'Administra tu información personal y financiera.')

@section('extra-css')
  <style>
    .perfil-grid {
      display: grid;
      grid-template-columns: minmax(0, 1fr) minmax(0, 2fr);
      gap: 20px;
      align-items: start;
    }

    .perfil-lateral {
      display: grid;
      gap: 20px;
      min-width: 0;
    }

    .perfil-lateral .tarjeta {
      overflow-wrap: anywhere;
    }

    @media (max-width:1100px) {
      .perfil-grid {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  </style>
@endsection

@section('content')
  @if ($errors->any())
    <x-alerta tipo="error">
      @foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach
    </x-alerta>
  @endif
  <div class="perfil-grid">

    <div class="perfil-lateral">
      <x-card>
        <div style="text-align:center;">
          <i class="fa-solid fa-circle-user" style="font-size:64px; color:var(--texto-marca);"></i>
          <h3 style="margin:12px 0 4px 0;">{{ $nombreUsuario }}</h3>
          <p style="font-size:13px; color:var(--texto-secundario); margin:0;">
            Organiza tus finanzas hoy para cumplir tus sueños mañana.
          </p>
        </div>
      </x-card>

      @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_SALDO'))
      <x-card titulo="Saldo inicial disponible">
        @if ($perfil->fecha_referencia === null)
          <p>¿Cuánto dinero tienes disponible actualmente para administrar tus finanzas?</p>
          <p>Regístralo una sola vez, sin incluir dinero reservado para tus metas. Puedes comenzar con $0.</p>
          <form method="POST" action="{{ route('perfil.saldo.registrar') }}">
            @csrf
            <div class="campo">
              <label for="monto">Saldo inicial (COP)</label>
              <div class="currency-field">
                <span class="currency-prefix">$ COP</span>
                <input id="monto" @error('monto') aria-invalid="true" aria-describedby="error-monto" @enderror name="monto" type="number" data-currency-input inputmode="decimal" min="0" max="9999999999.99" step="0.01"
                  required value="{{ is_scalar(old('monto')) ? old('monto') : '' }}" />
              </div>
          @error('monto')<small class="campo-error" id="error-monto">{{ $message }}</small>@enderror
              <small>Sin separador de miles. La fecha y hora se fijarán automáticamente al registrar el saldo.</small>
            </div>
            <button type="submit" class="btn-primario">Registrar saldo inicial</button>
          </form>
        @else
          <p><strong>Saldo inicial configurado</strong></p>
          <p>Tu saldo disponible se calcula automáticamente con tus movimientos financieros.@if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_DASHBOARD')) Puedes consultarlo en el <a
              href="{{ route('dashboard') }}">Dashboard</a>.@endif</p>
          <p><a href="{{ route('perfil.saldo.edit') }}">Consultar o corregir saldo inicial</a></p>
          @if ($perfil->saldo_actual === null)
            <x-alerta tipo="error">No es posible calcular el saldo disponible con la información actual. Consulta tu saldo
              inicial.</x-alerta>
          @endif
        @endif
        @if ($perfil->saldo_actual !== null && $perfil->saldo_actual < 0)
          <x-alerta tipo="error">Tu saldo disponible es negativo. Revisa tu información financiera antes de registrar nuevos
            gastos.</x-alerta>
        @endif
      </x-card>
      @endif
    </div>

    <x-card titulo="Información personal y financiera">
      <form method="POST" action="{{ route('perfil.update') }}">
        @csrf

        <div class="campo">
          <label for="nombre">Nombre completo</label>
          <input type="text" name="nombre" id="nombre" @error('nombre') aria-invalid="true" aria-describedby="error-nombre" @enderror required minlength="4" maxlength="100"
            value="{{ old('nombre', $nombreUsuario) }}" autocomplete="name" />
          @error('nombre')<small class="campo-error" id="error-nombre">{{ $message }}</small>@enderror
        </div>
        <div class="campo">
          <label for="correo">Correo electrónico</label>
          <input type="email" id="correo" value="{{ $emailUsuario }}" readonly />
          <small>Correo de acceso (solo lectura).</small>
        </div>

        <h3 style="margin:24px 0 8px; font-size:16px;">Planificación financiera</h3>
        <p style="font-size:13px; color:var(--texto-secundario); margin:0 0 16px;">
          Utilizaremos estos valores para personalizar tus planes de ahorro y recomendaciones financieras.
          No modifican tu saldo disponible. Actualízalos solo cuando cambie tu situación financiera habitual.
        </p>

        <div class="campo">
          <label for="ingresos_aproximados">Ingresos mensuales aproximados</label>
          <small>Total que recibes aproximadamente al mes (sin separador de miles)</small>
          <div class="currency-field">
            <span class="currency-prefix">$ COP</span>
            <input type="number" data-currency-input inputmode="decimal" min="0" max="9999999999.99" step="0.01" required placeholder="0"
              name="ingresos_aproximados" id="ingresos_aproximados" @error('ingresos_aproximados') aria-invalid="true" aria-describedby="error-ingresos_aproximados" @enderror
              value="{{ old('ingresos_aproximados', $perfil->ingresos_aproximados ?? '') }}" />
          </div>
          @error('ingresos_aproximados')<small class="campo-error" id="error-ingresos_aproximados">{{ $message }}</small>@enderror
        </div>

        <div class="campo">
          <label for="gastos_mensuales">Gastos mensuales aproximados</label>
          <small>Total que gastas aproximadamente al mes (sin separador de miles)</small>
          <div class="currency-field">
            <span class="currency-prefix">$ COP</span>
            <input type="number" data-currency-input inputmode="decimal" min="0" max="9999999999.99" step="0.01" required placeholder="0"
              name="gastos_mensuales" id="gastos_mensuales" @error('gastos_mensuales') aria-invalid="true" aria-describedby="error-gastos_mensuales" @enderror
              value="{{ old('gastos_mensuales', $perfil->gastos_mensuales ?? '') }}" />
          </div>
          @error('gastos_mensuales')<small class="campo-error" id="error-gastos_mensuales">{{ $message }}</small>@enderror
        </div>

        <div class="campo">
          <label for="compromisos_mensuales">Compromisos financieros adicionales al mes</label>
          <small id="ayuda-compromisos">Incluye solo obligaciones que no estén en los gastos anteriores. Si no tienes compromisos adicionales, escribe 0. Si dejas el campo vacío, se conserva el valor previo, si existe.</small>
          <div class="currency-field">
            <span class="currency-prefix">$ COP</span>
            <input type="number" data-currency-input inputmode="decimal" min="0" max="9999999999.99" step="0.01"
              name="compromisos_mensuales" id="compromisos_mensuales" @error('compromisos_mensuales') aria-invalid="true" @enderror aria-describedby="ayuda-compromisos @error('compromisos_mensuales') error-compromisos_mensuales @enderror"
              value="{{ is_scalar(old('compromisos_mensuales', $perfil->compromisos_mensuales)) ? old('compromisos_mensuales', $perfil->compromisos_mensuales) : '' }}" />
          </div>
          @error('compromisos_mensuales')<small class="campo-error" id="error-compromisos_mensuales">{{ $message }}</small>@enderror
        </div>

        <div class="campo perfil-indicador">
          <h3 style="font-size:16px; margin:8px 0;">Capacidad mensual estimada de ahorro</h3>
          @if ($perfil->estado_capacidad === 'INCOMPLETA')
            <p>Estimación incompleta. Registra tus ingresos, gastos y compromisos adicionales.</p>
          @elseif ($perfil->estado_capacidad === 'POSITIVA')
            <p><strong>${{ number_format((float) $perfil->capacidad_mensual, 2, ',', '.') }} COP</strong></p>
            <p>Existe un excedente mensual estimado para planificar el ahorro.</p>
          @elseif ($perfil->estado_capacidad === 'CERO')
            <p>No se estima un excedente mensual (0 COP).</p>
          @else
            <p>Los gastos y compromisos superan los ingresos estimados.</p>
            <p>Resultado estimado: <strong>{{ number_format((float) $perfil->capacidad_mensual, 2, ',', '.') }} COP</strong></p>
          @endif
          <small>Calculado con los últimos datos guardados. No es dinero disponible ni una reserva de ahorro.</small>
        </div>

        <button type="submit" class="btn-primario">Guardar cambios</button>
      </form>
    </x-card>

  </div>

@endsection
