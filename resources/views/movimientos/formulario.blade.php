@php
  $esIngreso = $tipo === 'ingresos';
  $sufijo = $esIngreso ? 'Ingreso' : 'Gasto';
  $campoFecha = 'fecha_'.strtolower($sufijo);
  $campoHora = 'hora_'.strtolower($sufijo);
  $editando = $movimiento !== null;
  $bloqueado = !$esIngreso && !$editando && $saldo !== null && $saldo['montoInicialVigente'] === null;
  $reintento = !$editando && $pendiente !== [];
  $valor = fn($campo, $inicial = '') => $reintento ? ($pendiente[$campo] ?? $inicial) : old($campo, $inicial);
@endphp
@include('movimientos.saldo')
@if ($errors->any())
  <x-alerta tipo="error">@foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach</x-alerta>
@endif
@if ($editando && $movimiento['hora'.$sufijo] === null)
  <x-card titulo="Aclarar hora histórica">
    <p>Este movimiento no tiene hora registrada. Si conoces la hora real, puedes completarla sin modificar los demás datos. No inventes una hora.</p>
    <form method="POST" action="{{ route($tipo.'.update', $movimiento['id']) }}">
      @csrf @method('PUT')
      <input type="hidden" name="aclarar_hora" value="1" />
      <div class="campo"><label for="hora_historica">Hora real en Colombia (HH:mm:ss)</label>
        <input type="text" id="hora_historica" name="{{ $campoHora }}" value="{{ old('aclarar_hora') === '1' ? old($campoHora) : '' }}" placeholder="08:30:00" maxlength="15" required />
      </div>
      <button type="submit" class="btn-primario">Confirmar hora histórica</button>
    </form>
  </x-card>
@endif
<x-card class="movimientos-formulario movimientos-formulario-{{ $tipo }}">
  @if ($reintento)
    <x-alerta tipo="error">Hay un registro pendiente de confirmación. Reintenta con los mismos datos y la misma clave. Si ya se guardó, no se duplicará.</x-alerta>
  @endif
  @if ($bloqueado && !$reintento)
    <p class="movimientos-saldo-aviso">Debes configurar el saldo inicial antes de registrar gastos.</p>
  @else
  <form method="POST" action="{{ $editando ? route($tipo.'.update', $movimiento['id']) : route($tipo.'.store') }}" class="movimientos-form">
    @csrf
    @if ($editando) @method('PUT') @else
      <input type="hidden" name="clave_idempotencia" value="{{ $reintento ? $clave : old('clave_idempotencia', $clave) }}" />
    @endif
    <div class="campo campo-monto">
      <div class="campo-etiqueta"><label for="monto"><i class="fa-solid fa-money-bill-wave" aria-hidden="true"></i> Monto</label>
      <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
      <small>Sin separadores de miles. Máximo dos decimales.</small>
      </div></details></div>
      <div class="currency-field"><span class="currency-prefix">$ COP</span>
        <input type="text" inputmode="decimal" data-currency-input pattern="[0-9]{1,10}([.,][0-9]{1,2})?" id="monto" @error('monto') aria-invalid="true" aria-describedby="error-monto" @enderror name="monto" value="{{ $valor('monto', $movimiento['monto'] ?? '') }}" placeholder="100000,50" required @readonly($reintento) />
      </div>
          @error('monto')<small class="campo-error" id="error-monto">{{ $message }}</small>@enderror
    </div>
    <div class="movimientos-form-fila">
    <div class="campo"><label for="{{ $campoFecha }}"><i class="fa-regular fa-calendar" aria-hidden="true"></i> Fecha efectiva</label>
      <input type="date" id="{{ $campoFecha }}" name="{{ $campoFecha }}" value="{{ $valor($campoFecha, $movimiento['fecha'.$sufijo] ?? now('America/Bogota')->format('Y-m-d')) }}" max="{{ now('America/Bogota')->format('Y-m-d') }}" required @readonly($reintento) />
    </div>
    <div class="campo"><div class="campo-etiqueta"><label for="{{ $campoHora }}"><i class="fa-regular fa-clock" aria-hidden="true"></i> Hora efectiva en Colombia (HH:mm:ss)</label>
      <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
      <small>Indica cuándo ocurrió el movimiento. No se aceptan fechas u horas futuras.</small>
      </div></details></div>
      <div class="campo-con-icono"><i class="fa-regular fa-clock" aria-hidden="true"></i>
      <input type="text" id="{{ $campoHora }}" name="{{ $campoHora }}" value="{{ $valor($campoHora, $movimiento['hora'.$sufijo] ?? '') }}" placeholder="08:30:00" maxlength="15" required @readonly($reintento) />
      </div>
    </div>
    </div>
    @if ($esIngreso)
      <div class="campo"><label for="origen_ingreso"><i class="fa-solid fa-bullseye" aria-hidden="true"></i> Origen del ingreso</label>
        <div class="campo-con-icono"><i class="fa-solid fa-briefcase" aria-hidden="true"></i>
        <input type="text" name="origen_ingreso" id="origen_ingreso" @error('origen_ingreso') aria-invalid="true" aria-describedby="error-origen_ingreso" @enderror value="{{ $valor('origen_ingreso', $movimiento['origenIngreso'] ?? '') }}" maxlength="100" placeholder="Ej. Salario" required @readonly($reintento) />
        </div>
          @error('origen_ingreso')<small class="campo-error" id="error-origen_ingreso">{{ $message }}</small>@enderror
      </div>
    @else
      @php
        $tipoElegido = $valor('tipo_gasto', $movimiento['tipoGasto'] ?? '');
        $categoriaElegida = $valor('categoria_idcategoria', $movimiento['categoriaId'] ?? '');
        $categoriaOriginal = $movimiento['categoriaId'] ?? null;
        $categoriaHistorica = $editando && $categoriaOriginal !== null
            && !in_array($categoriaOriginal, array_column($categorias, 'id'), true);
      @endphp
      <div class="movimientos-form-fila">
      <div class="campo"><div class="campo-etiqueta"><label for="tipo_gasto"><i class="fa-solid fa-tags" aria-hidden="true"></i> Tipo de gasto</label>
        <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary><div class="dashboard-info-panel">
        <small>Fijo: recurrente y predecible. Variable: cambia cada mes o no está planeado.</small>
        </div></details></div>
        <select name="tipo_gasto" id="tipo_gasto" required @disabled($reintento)>
          <option value="">Selecciona...</option>
          @foreach (['fijo','variable'] as $opcion)<option value="{{ $opcion }}" @selected($tipoElegido === $opcion)>{{ ucfirst($opcion) }}</option>@endforeach
        </select>
        @if ($reintento)<input type="hidden" name="tipo_gasto" value="{{ $tipoElegido }}" />@endif
      </div>
      <div class="campo"><label for="categoria_idcategoria"><i class="fa-solid fa-layer-group" aria-hidden="true"></i> Categoría</label>
        <select name="categoria_idcategoria" id="categoria_idcategoria" required @disabled($reintento)>
          <option value="">Selecciona una categoría</option>
          @if ($categoriaHistorica)
            <option value="{{ $categoriaOriginal }}" @selected((string)$categoriaElegida === (string)$categoriaOriginal)>{{ $movimiento['categoriaNombre'] }} (histórica, no disponible para nuevos gastos)</option>
          @endif
          @if ($reintento && $categoriaElegida !== '' && !in_array((string)$categoriaElegida, array_map('strval', array_column($categorias, 'id')), true))
            <option value="{{ $categoriaElegida }}" selected>Categoría de la solicitud pendiente (no disponible actualmente)</option>
          @endif
          @foreach ($categorias as $c)<option value="{{ $c['id'] }}" @selected((string)$categoriaElegida === (string)$c['id'])>{{ $c['nombreCategoria'] }}</option>@endforeach
        </select>
        @if ($reintento)<input type="hidden" name="categoria_idcategoria" value="{{ $categoriaElegida }}" />@endif
      </div>
      </div>
    @endif
    <div class="campo"><label for="descripcion"><i class="fa-regular fa-pen-to-square" aria-hidden="true"></i> Descripción</label>
      <input type="text" id="descripcion" @error('descripcion') aria-invalid="true" aria-describedby="error-descripcion" @enderror name="descripcion" value="{{ $valor('descripcion', $movimiento['descripcion'] ?? '') }}" maxlength="200" required @readonly($reintento) />
          @error('descripcion')<small class="campo-error" id="error-descripcion">{{ $message }}</small>@enderror
    </div>
    <div class="movimientos-form-acciones">
    <button type="submit" class="btn-primario"><i class="fa-regular fa-floppy-disk" aria-hidden="true"></i> {{ $reintento ? 'Reintentar registro' : ($editando ? 'Guardar cambios' : ($esIngreso ? 'Guardar ingreso' : 'Guardar gasto')) }}</button>
    <a href="{{ route('movimientos.index', ['tab' => $tipo]) }}" class="btn-secundario"><i class="fa-solid fa-xmark" aria-hidden="true"></i> Cancelar</a>
    </div>
  </form>
  @endif
</x-card>
