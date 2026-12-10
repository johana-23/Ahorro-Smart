@extends('layouts.app')

@section('title', 'Mi Perfil - Smart Ahorro')
@section('page-title', 'Mi Perfil')
@section('page-subtitle', 'Administra tu información personal y financiera.')

@section('extra-css')
  <style>
    /* Mi Perfil: solo presentación. Reutiliza las variables de theme.css y la
       ventana de información (.dashboard-info) definida en layout.css. */
    .perfil-grid {
      display: grid;
      grid-template-columns: minmax(0, 1fr) minmax(0, 1.75fr);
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
      border-radius: 16px;
      box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04), 0 4px 14px rgba(15, 23, 42, 0.05);
    }

    /* Tarjeta del usuario */
    .perfil-tarjeta-usuario {
      background: linear-gradient(160deg, var(--icono-verde-fondo) 0%, var(--superficie) 55%, var(--icono-azul-fondo) 140%);
      border-color: color-mix(in srgb, var(--icono-verde) 25%, var(--borde));
    }
    .perfil-usuario { text-align: center; padding: 8px 0; }
    .perfil-avatar {
      width: 96px; height: 96px; margin: 0 auto; border-radius: 50%;
      display: grid; place-items: center; font-size: 42px; color: #fff;
      background: linear-gradient(145deg, #10B981, #047857);
      box-shadow: 0 0 0 5px var(--superficie), 0 8px 20px rgba(4, 120, 87, 0.3);
    }
    .perfil-usuario h3 { margin: 16px 0 6px; font-size: 24px; font-weight: 700; color: var(--texto-principal); }
    .perfil-usuario p { margin: 0; font-size: 13px; color: var(--texto-secundario); }
    .perfil-usuario p i { margin-right: 6px; }

    /* Tarjeta del saldo inicial */
    .perfil-tarjeta-saldo {
      background: linear-gradient(170deg, var(--fondo-aviso) 0%, var(--superficie) 70%);
      border-color: color-mix(in srgb, var(--texto-aviso) 25%, var(--borde));
      text-align: center;
    }
    .perfil-tarjeta-saldo .tarjeta-encabezado { justify-content: center; position: relative; }
    .perfil-tarjeta-saldo .tarjeta-encabezado h3 { font-size: 18px; }
    .perfil-tarjeta-saldo .tarjeta-encabezado .dashboard-info { margin-left: 0; }
    .perfil-tarjeta-saldo .tarjeta-encabezado { order: 2; }
    .perfil-tarjeta-saldo { display: flex; flex-direction: column; }
    .perfil-tarjeta-saldo > * { order: 3; }
    .perfil-saldo-icono {
      order: 1; width: 76px; height: 76px; margin: 0 auto 12px; border-radius: 20px;
      display: grid; place-items: center; font-size: 36px;
      background: var(--fondo-aviso); color: var(--texto-aviso);
      box-shadow: 0 6px 16px rgba(146, 64, 14, 0.15);
    }
    .perfil-tarjeta-saldo .campo label { text-align: left; }
    .perfil-tarjeta-saldo .campo small { text-align: left; }
    .perfil-tarjeta-saldo .btn-primario,
    .perfil-form-tarjeta .btn-primario { display: inline-flex; align-items: center; justify-content: center; gap: 8px; border-radius: 10px; }
    .perfil-saldo-estado strong { display: inline-flex; align-items: center; gap: 8px; padding: 6px 12px; border-radius: 999px; background: var(--fondo-exito); color: var(--texto-exito); }
    .perfil-tarjeta-saldo p { font-size: 14px; line-height: 1.5; }
    .perfil-saldo-enlace { display: inline-flex; align-items: center; gap: 8px; background: var(--superficie); color: var(--texto-principal); border-color: var(--borde); border-radius: 10px; font-weight: 600; font-size: 14px; }

    /* Columna del formulario: tres tarjetas */
    .perfil-form-tarjeta { background: none; border: 0; box-shadow: none; padding: 0; }
    .perfil-formulario { display: grid; gap: 20px; }
    .perfil-seccion {
      margin: 0; padding: 20px; border: 1px solid var(--borde); border-radius: 16px;
      background: var(--superficie);
      box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04), 0 4px 14px rgba(15, 23, 42, 0.05);
      min-width: 0;
    }
    .perfil-seccion h3 { margin: 0 0 14px; font-size: 18px; font-weight: 700; color: var(--texto-principal); }
    .perfil-seccion-encabezado { display: flex; align-items: center; gap: 8px; margin-bottom: 14px; }
    .perfil-seccion-encabezado h3 { margin: 0; }
    .perfil-seccion-encabezado .dashboard-info { margin-left: 0; }
    .perfil-seccion-info { background: linear-gradient(170deg, var(--icono-azul-fondo) 0%, var(--superficie) 60%); }

    /* Nombre y correo con iconos */
    .perfil-campos-identidad { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
    .perfil-campos-identidad .campo { margin: 0; }
    .perfil-campos-identidad label { font-size: 12px; color: var(--texto-secundario); }
    .perfil-input-icono { position: relative; }
    .perfil-input-icono > i { position: absolute; top: 50%; transform: translateY(-50%); color: var(--texto-secundario); pointer-events: none; }
    .perfil-input-icono > i:first-child { left: 14px; }
    .perfil-input-icono .perfil-candado { right: 14px; }
    .perfil-input-icono input { padding-left: 40px; border-radius: 10px; }
    .perfil-input-bloqueado input { padding-right: 40px; }
    .perfil-campos-identidad .campo > small { margin-top: 6px; }

    /* Filas de planificación de color */
    .perfil-fila {
      display: grid; grid-template-columns: 40px minmax(0, 1fr) auto minmax(150px, 220px);
      align-items: center; gap: 4px 12px; margin: 0 0 10px; padding: 10px 14px; border-radius: 12px;
    }
    .perfil-fila:last-of-type { margin-bottom: 0; }
    .perfil-fila > label { margin: 0; font-size: 15px; }
    .perfil-fila .dashboard-info { margin-left: 0; }
    .perfil-fila .currency-field { grid-column: 4; }
    .perfil-fila .currency-field .currency-prefix { background: var(--superficie); }
    .perfil-fila .currency-preview, .perfil-fila .campo-error { grid-column: 2 / -1; text-align: right; }
    .perfil-fila-icono { width: 40px; height: 40px; border-radius: 50%; display: grid; place-items: center; color: #fff; font-size: 16px; }
    .perfil-fila-ingresos { background: var(--fondo-exito); }
    .perfil-fila-ingresos .perfil-fila-icono { background: #16A34A; }
    .perfil-fila-gastos { background: var(--fondo-peligro); }
    .perfil-fila-gastos .perfil-fila-icono { background: #DC2626; }
    .perfil-fila-compromisos { background: color-mix(in srgb, #8B5CF6 16%, var(--superficie)); }
    .perfil-fila-compromisos .perfil-fila-icono { background: #7C3AED; }
    .perfil-fila .dashboard-info-panel small { color: var(--texto-principal); font-size: 13px; margin: 0; }

    /* Capacidad de ahorro según estado */
    .perfil-indicador.perfil-seccion { background: var(--superficie); }
    .perfil-capacidad-estado {
      display: flex; align-items: center; gap: 14px; padding: 14px 16px; border-radius: 12px;
      border: 1px solid var(--borde); background: var(--fondo);
    }
    .perfil-capacidad-estado p { margin: 2px 0; font-size: 14px; }
    .perfil-capacidad-estado strong { font-size: 20px; }
    .perfil-capacidad-icono { flex: none; width: 48px; height: 48px; border-radius: 12px; display: grid; place-items: center; font-size: 22px; background: var(--fondo-neutro); color: var(--texto-principal); }
    .perfil-capacidad-incompleta .perfil-capacidad-estado { background: var(--fondo-aviso); color: var(--texto-aviso); border-color: color-mix(in srgb, var(--texto-aviso) 35%, transparent); }
    .perfil-capacidad-incompleta .perfil-capacidad-icono { background: var(--superficie); color: var(--texto-aviso); }
    .perfil-capacidad-positiva .perfil-capacidad-estado { background: var(--fondo-exito); color: var(--texto-exito); border-color: color-mix(in srgb, var(--texto-exito) 35%, transparent); }
    .perfil-capacidad-positiva .perfil-capacidad-icono { background: var(--superficie); color: var(--texto-exito); }
    .perfil-capacidad-negativa .perfil-capacidad-estado { background: var(--fondo-peligro); color: var(--texto-peligro); border-color: color-mix(in srgb, var(--texto-peligro) 35%, transparent); }
    .perfil-capacidad-negativa .perfil-capacidad-icono { background: var(--superficie); color: var(--texto-peligro); }
    .perfil-acciones { display: flex; justify-content: flex-end; margin-top: 16px; }
    .perfil-acciones .btn-primario { padding: 11px 22px; }

    @media (max-width:1100px) {
      .perfil-grid {
        grid-template-columns: minmax(0, 1fr);
      }
    }
    @media (max-width: 700px) {
      .perfil-campos-identidad { grid-template-columns: minmax(0, 1fr); }
      .perfil-fila { grid-template-columns: 40px minmax(0, 1fr) auto; }
      .perfil-fila .currency-field { grid-column: 1 / -1; }
      .perfil-fila .currency-preview, .perfil-fila .campo-error { grid-column: 1 / -1; text-align: left; }
      .perfil-acciones .btn-primario { width: 100%; }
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
