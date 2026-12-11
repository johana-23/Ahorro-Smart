@extends('layouts.app')

@section('title', 'Mi Perfil - Smart Ahorro')
@section('page-title', 'Mi Perfil')
@section('page-subtitle', 'Administra tu información personal y financiera.')



@section('content')
  @if ($errors->any())
    <x-alerta tipo="error">
      @foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach
    </x-alerta>
  @endif
  <div class="perfil-grid">

    <div class="perfil-lateral">
      <x-card class="perfil-tarjeta-usuario">
        <div class="perfil-usuario">
          <span class="perfil-avatar" aria-hidden="true"><i class="fa-solid fa-user"></i></span>
          <h3>{{ $nombreUsuario }}</h3>
          <p>
            <i class="fa-regular fa-calendar-check" aria-hidden="true"></i>
            Organiza tus finanzas hoy para cumplir tus sueños mañana.
          </p>
        </div>
      </x-card>

      @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_SALDO'))
      <x-card titulo="Saldo inicial disponible" class="perfil-tarjeta-saldo">
        @if ($perfil->fecha_referencia === null)
          <x-slot:acciones>
            <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary>
              <div class="dashboard-info-panel">
                <p>¿Cuánto dinero tienes disponible actualmente para administrar tus finanzas?</p>
                <p>Regístralo una sola vez, sin incluir dinero reservado para tus metas. Puedes comenzar con $0.</p>
              </div>
            </details>
          </x-slot:acciones>
        @endif
        <span class="perfil-saldo-icono" aria-hidden="true"><i class="fa-solid fa-wallet"></i></span>
        @if ($perfil->fecha_referencia === null)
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
            <button type="submit" class="btn-primario"><i class="fa-regular fa-floppy-disk" aria-hidden="true"></i> Registrar saldo inicial</button>
          </form>
        @else
          <p class="perfil-saldo-estado"><strong><i class="fa-solid fa-circle-check" aria-hidden="true"></i> Saldo inicial configurado</strong></p>
          <p>Tu saldo disponible se calcula automáticamente con tus movimientos financieros.@if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_DASHBOARD')) Puedes consultarlo en el <a
              href="{{ route('dashboard') }}">Dashboard</a>.@endif</p>
          <p><a class="btn-secundario perfil-saldo-enlace" href="{{ route('perfil.saldo.edit') }}"><i class="fa-regular fa-pen-to-square" aria-hidden="true"></i> Consultar o corregir saldo inicial</a></p>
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

    <x-card class="perfil-form-tarjeta">
      <form method="POST" action="{{ route('perfil.update') }}" class="perfil-formulario">
        @csrf

        <section class="perfil-seccion perfil-seccion-info">
        <h3>Información personal y financiera</h3>
        <div class="perfil-campos-identidad">

        <div class="campo">
          <label for="nombre">Nombre completo</label>
          <div class="perfil-input-icono"><i class="fa-regular fa-user" aria-hidden="true"></i>
          <input type="text" name="nombre" id="nombre" @error('nombre') aria-invalid="true" aria-describedby="error-nombre" @enderror required minlength="4" maxlength="100"
            value="{{ old('nombre', $nombreUsuario) }}" autocomplete="name" />
          </div>
          @error('nombre')<small class="campo-error" id="error-nombre">{{ $message }}</small>@enderror
        </div>
        <div class="campo">
          <label for="correo">Correo electrónico</label>
          <div class="perfil-input-icono perfil-input-bloqueado"><i class="fa-regular fa-envelope" aria-hidden="true"></i>
          <input type="email" id="correo" value="{{ $emailUsuario }}" readonly />
          <i class="fa-solid fa-lock perfil-candado" aria-hidden="true"></i>
          </div>
          <small>Correo de acceso (solo lectura).</small>
        </div>

        </div>
        </section>

        <section class="perfil-seccion perfil-seccion-planificacion">
        <div class="perfil-seccion-encabezado">
        <h3>Planificación financiera</h3>
        <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary>
        <div class="dashboard-info-panel">
        <p>
          Utilizaremos estos valores para personalizar tus planes de ahorro y recomendaciones financieras.
          No modifican tu saldo disponible. Actualízalos solo cuando cambie tu situación financiera habitual.
        </p>
        </div>
        </details>
        </div>

        <div class="campo perfil-fila perfil-fila-ingresos">
          <span class="perfil-fila-icono" aria-hidden="true"><i class="fa-solid fa-arrow-trend-up"></i></span>
          <label for="ingresos_aproximados">Ingresos mensuales aproximados</label>
          <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
            <small>Total que recibes aproximadamente al mes (sin separador de miles)</small>
          </div></details>
          <div class="currency-field">
            <span class="currency-prefix">$ COP</span>
            <input type="number" data-currency-input inputmode="decimal" min="0" max="9999999999.99" step="0.01" required placeholder="0"
              name="ingresos_aproximados" id="ingresos_aproximados" @error('ingresos_aproximados') aria-invalid="true" aria-describedby="error-ingresos_aproximados" @enderror
              value="{{ old('ingresos_aproximados', $perfil->ingresos_aproximados ?? '') }}" />
          </div>
          @error('ingresos_aproximados')<small class="campo-error" id="error-ingresos_aproximados">{{ $message }}</small>@enderror
        </div>

        <div class="campo perfil-fila perfil-fila-gastos">
          <span class="perfil-fila-icono" aria-hidden="true"><i class="fa-solid fa-receipt"></i></span>
          <label for="gastos_mensuales">Gastos mensuales aproximados</label>
          <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
            <small>Total que gastas aproximadamente al mes (sin separador de miles)</small>
          </div></details>
          <div class="currency-field">
            <span class="currency-prefix">$ COP</span>
            <input type="number" data-currency-input inputmode="decimal" min="0" max="9999999999.99" step="0.01" required placeholder="0"
              name="gastos_mensuales" id="gastos_mensuales" @error('gastos_mensuales') aria-invalid="true" aria-describedby="error-gastos_mensuales" @enderror
              value="{{ old('gastos_mensuales', $perfil->gastos_mensuales ?? '') }}" />
          </div>
          @error('gastos_mensuales')<small class="campo-error" id="error-gastos_mensuales">{{ $message }}</small>@enderror
        </div>

        <div class="campo perfil-fila perfil-fila-compromisos">
          <span class="perfil-fila-icono" aria-hidden="true"><i class="fa-solid fa-credit-card"></i></span>
          <label for="compromisos_mensuales">Compromisos financieros adicionales al mes</label>
          <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
            <small id="ayuda-compromisos">Incluye solo obligaciones que no estén en los gastos anteriores. Si no tienes compromisos adicionales, escribe 0. Si dejas el campo vacío, se conserva el valor previo, si existe.</small>
          </div></details>
          <div class="currency-field">
            <span class="currency-prefix">$ COP</span>
            <input type="number" data-currency-input inputmode="decimal" min="0" max="9999999999.99" step="0.01"
              name="compromisos_mensuales" id="compromisos_mensuales" @error('compromisos_mensuales') aria-invalid="true" @enderror aria-describedby="ayuda-compromisos @error('compromisos_mensuales') error-compromisos_mensuales @enderror"
              value="{{ is_scalar(old('compromisos_mensuales', $perfil->compromisos_mensuales)) ? old('compromisos_mensuales', $perfil->compromisos_mensuales) : '' }}" />
          </div>
          @error('compromisos_mensuales')<small class="campo-error" id="error-compromisos_mensuales">{{ $message }}</small>@enderror
        </div>

        </section>

        <section class="perfil-seccion campo perfil-indicador perfil-capacidad-{{ strtolower((string) $perfil->estado_capacidad) }}">
          <div class="perfil-seccion-encabezado">
          <h3>Capacidad mensual estimada de ahorro</h3>
          <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
          <small>Calculado con los últimos datos guardados. No es dinero disponible ni una reserva de ahorro.</small>
          </div></details>
          </div>
          <div class="perfil-capacidad-estado">
          <span class="perfil-capacidad-icono" aria-hidden="true"><i class="fa-solid {{ $perfil->estado_capacidad === 'INCOMPLETA' ? 'fa-triangle-exclamation' : ($perfil->estado_capacidad === 'POSITIVA' ? 'fa-piggy-bank' : ($perfil->estado_capacidad === 'CERO' ? 'fa-scale-balanced' : 'fa-arrow-trend-down')) }}"></i></span>
          <div>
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
          </div>
          </div>
          <div class="perfil-acciones">
            <button type="submit" class="btn-primario"><i class="fa-regular fa-floppy-disk" aria-hidden="true"></i> Guardar cambios</button>
          </div>
        </section>
      </form>
    </x-card>

  </div>

@endsection
