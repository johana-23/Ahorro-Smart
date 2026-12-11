@extends('layouts.app')
@section('title', 'Aportes - Smart Ahorro')
@section('page-title', 'Aportes e historial: '.$meta['nombreMeta'])
@section('page-subtitle', 'Transferencias internas y correcciones auditables')
@section('content')
  @if ($errors->any()) <x-alerta tipo="error">@foreach ($errors->all() as $error)<p>{{ $error }}</p>@endforeach</x-alerta> @endif
  @php
    $id = $meta['id'];
    $activo = $meta['estadoMeta'] === 'en_progreso';
    $cancelada = $meta['estadoMeta'] === 'cancelada';
    $permitir = $meta['estadoMeta'] !== null && !$pendiente && $historial['reservaConciliada'];
    $dinero = fn($v) => $v === null ? 'No calculable' : '$'.number_format($v,2,',','.').' COP';
    $tipos = ['saldo_inicial'=>'Ahorro inicial','normal'=>'Aporte real','devolucion'=>'Devolución','reversion_aporte'=>'Reversión de aporte','compensacion_devolucion'=>'Compensación de devolución','ajuste_inicial_aumento'=>'Ajuste inicial: aumento','ajuste_inicial_disminucion'=>'Ajuste inicial: disminución'];
  @endphp
  <x-card titulo="Resumen de la meta">
    @if ($meta['estadoMeta'] !== null)
    <p><strong>Estado:</strong> <x-badge :tipo="($meta['estadoMeta'] === 'cumplida' ? 'cumplida' : ($meta['estadoMeta'] === 'cancelada' ? 'cancelada' : 'progreso'))">{{ ucfirst(str_replace('_',' ',$meta['estadoMeta'])) }}</x-badge></p>
    <p><strong>Objetivo:</strong> {{ $dinero($meta['montoObjetivo']) }} · <strong>Reserva:</strong> {{ $dinero($meta['montoActual']) }}</p>
    @else
      <p>Detalle de la meta no autorizado. Se permite consultar el historial y recuperar confirmaciones pendientes, pero no iniciar operaciones desde este formulario sin conocer el estado de la meta.</p>
    @endif
    <p><strong>Ahorro inicial vigente:</strong> {{ $dinero($historial['ahorroInicial']) }}</p>
    <p><strong>Aportes nuevos netos:</strong> {{ $dinero($historial['aportesNetos']) }}</p>
    <p><strong>Disponible estimado al consultar:</strong> {{ $dinero($historial['disponible']) }}</p>
    <p>El servidor comprueba los fondos, estados y corte financiero de nuevo al confirmar cada operación.</p>
    @if (!$historial['reservaConciliada'])
      <x-alerta tipo="error">La reserva no coincide con el historial o contiene registros inválidos. Las escrituras están bloqueadas hasta revisar los datos.</x-alerta>
    @endif
  </x-card>
  @if ($pendiente)
    <div style="margin-top:16px"><x-card titulo="Confirmación pendiente">
      <p>No inicies otra operación hasta aclarar el resultado de la solicitud anterior.</p>
      @if ($pendiente['meta'] === $id)
        @include('metas.aportes.reintento')
      @else
        <a class="btn-secundario" href="{{ route('metas.aportes.index',$pendiente['meta']) }}">Consultar solicitud pendiente</a>
      @endif
    </x-card></div>
  @endif
  @if ($permitir)
    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,300px),1fr));gap:16px;margin-top:16px">
      @if ($activo)
        <x-card titulo="Registrar aporte libre">
          <p>Transfiere dinero del disponible a esta meta. Para pagar una cuota específica, entra al calendario del plan.</p>
          <form method="POST" action="{{ route('metas.aportar',$id) }}">
            @csrf
            <input type="hidden" name="clave_idempotencia" value="{{ \Illuminate\Support\Str::uuid() }}" />
            <div class="campo"><label for="libre-monto">Monto (COP)</label><input id="libre-monto" name="monto" type="number" data-currency-input min="0.01" max="9999999999.99" step="0.01" required /></div>
            <div class="campo"><label for="libre-descripcion">Descripción (opcional)</label><input id="libre-descripcion" name="descripcion" maxlength="200" /></div>
            <label class="ahorro-confirmacion"><input type="checkbox" name="confirmar" value="1" required /> Confirmo el descuento del disponible.</label>
            <p><button type="submit" class="btn-gradiente">Registrar aporte</button></p>
          </form>
        </x-card>
        <x-card titulo="Cancelar meta">
          <p>Se finalizará el plan activo. El ahorro inicial declarado permanece reservado; solo pueden devolverse los aportes nuevos netos. No se elimina el historial.</p>
          <form method="POST" action="{{ route('metas.cancelar',$id) }}">
            @csrf
            <input type="hidden" name="clave_idempotencia" value="{{ \Illuminate\Support\Str::uuid() }}" />
            <div class="campo"><label for="cancelar-opcion">Destino de los aportes nuevos netos</label><select id="cancelar-opcion" name="devolver_aportes" required><option value="">Selecciona una opción</option><option value="0">Conservar en la meta</option><option value="1">Devolver al disponible</option></select></div>
            <label class="ahorro-confirmacion"><input type="checkbox" name="confirmar" value="1" required /> Confirmo la cancelación con la opción elegida.</label>
            <p><button type="submit" class="btn-peligro">Cancelar meta</button></p>
          </form>
        </x-card>
      @elseif ($cancelada && $historial['aportesNetos'] !== null && (float)$historial['aportesNetos'] > 0)
        <x-card titulo="Devolver aportes retenidos">
          <p>Se devolverán los aportes nuevos netos conciliados al disponible. La meta seguirá cancelada.</p>
          <form method="POST" action="{{ route('metas.aportes.devolver',$id) }}">
            @csrf
            <input type="hidden" name="clave_idempotencia" value="{{ \Illuminate\Support\Str::uuid() }}" />
            <div class="campo"><label for="devolver-motivo">Motivo</label><textarea id="devolver-motivo" name="motivo" required maxlength="255"></textarea></div>
            <label class="ahorro-confirmacion"><input type="checkbox" name="confirmar" value="1" required /> Confirmo la devolución de los aportes retenidos.</label>
            <p><button class="btn-gradiente" type="submit">Devolver fondos</button></p>
          </form>
        </x-card>
      @endif
      <x-card titulo="Corregir ahorro inicial declarado">
        <p>Solo para corregir la declaración del dinero que ya estaba reservado. No modifica el saldo disponible ni su corte.</p>
        <form method="POST" action="{{ route('metas.aportes.ajustar',$id) }}">
          @csrf
          <input type="hidden" name="clave_idempotencia" value="{{ \Illuminate\Support\Str::uuid() }}" />
          <div class="campo"><label for="ajuste-operacion">Tipo de ajuste</label><select id="ajuste-operacion" name="operacion" required><option value="">Selecciona una opción</option><option value="aumento">Aumentar</option><option value="disminucion">Disminuir</option></select></div>
          <div class="campo"><label for="ajuste-monto">Diferencia (COP)</label><input id="ajuste-monto" name="monto" type="number" data-currency-input min="0.01" max="9999999999.99" step="0.01" required /></div>
          <div class="campo"><label for="ajuste-motivo">Motivo</label><textarea id="ajuste-motivo" name="motivo" maxlength="255" required></textarea></div>
          <label class="ahorro-confirmacion"><input type="checkbox" name="confirmar" value="1" required /> Confirmo la corrección del ahorro declarado.</label>
          <p><button class="btn-secundario" type="submit">Registrar ajuste</button></p>
        </form>
      </x-card>
    </div>
  @endif
  <div style="margin-top:16px"><x-card titulo="Historial de aportes">
    <p>Los importes se muestran positivos; el tipo indica su efecto. Una corrección agrega un registro nuevo con la referencia original.</p>
    <div class="tabla-desplazable tabla-ahorro" role="region" aria-label="Historial de aportes" tabindex="0"><table class="tabla-lista" aria-label="Historial de aportes">
      <thead><tr><th scope="col">Fecha (Colombia)</th><th scope="col">Tipo / ID</th><th scope="col">Importe</th><th scope="col">Cuota / origen</th><th scope="col">Detalle</th><th scope="col">Corrección</th></tr></thead>
      <tbody>@forelse($historial['contenido'] as $a)
        <tr>
          <td>{{ str_replace('T',' ',$a['fecha']) }}</td><td>{{ $tipos[$a['tipo']] }} #{{ $a['id'] }}</td><td>{{ $dinero($a['monto']) }}</td>
          <td>@if($a['cuotaId'] !== null) Cuota #{{ $a['cuotaId'] }} @endif @if($a['origenId'] !== null) Origen #{{ $a['origenId'] }} @endif</td>
          <td>{{ $a['descripcion'] }} @if($a['motivo']) <p>{{ $a['motivo'] }}</p> @endif</td>
          <td>@if($permitir && ($a['tipo'] === 'normal' || ($cancelada && $a['tipo'] === 'devolucion')))
            <details class="ahorro-detalle"><summary>{{ $a['tipo'] === 'normal' ? 'Revertir aporte' : 'Compensar devolución' }}</summary>
              <form method="POST" action="{{ route($a['tipo'] === 'normal' ? 'metas.aportes.revertir' : 'metas.aportes.compensar', ['id'=>$id,'aporte'=>$a['id']]) }}">
                @csrf
                <input type="hidden" name="clave_idempotencia" value="{{ \Illuminate\Support\Str::uuid() }}" />
                <div class="campo"><label for="monto-{{ $a['id'] }}">Importe a corregir (COP)</label><input id="monto-{{ $a['id'] }}" name="monto" type="number" data-currency-input min="0.01" max="{{ $a['monto'] }}" step="0.01" required /></div>
                <div class="campo"><label for="motivo-{{ $a['id'] }}">Motivo</label><textarea id="motivo-{{ $a['id'] }}" name="motivo" maxlength="255" required></textarea></div>
                <p>El servidor verificará el importe aún corregible y los fondos.</p>
                <label class="ahorro-confirmacion"><input type="checkbox" name="confirmar" value="1" required /> Confirmo la corrección.</label>
                <button class="btn-secundario" type="submit">Registrar corrección</button>
              </form>
            </details>
          @else — @endif</td>
        </tr>
      @empty <tr><td colspan="6">No hay movimientos en esta página.</td></tr> @endforelse</tbody>
    </table></div>
    <nav class="paginacion-simple" aria-label="Paginación de aportes">
      @if($historial['pagina'] > 0)<a class="btn-secundario" href="{{ route('metas.aportes.index',['id'=>$id,'page'=>$historial['pagina']]) }}" rel="prev">Anterior</a>@endif
      <span class="pagina-actual">Página {{ $historial['pagina']+1 }} · {{ $historial['totalElementos'] }} movimientos</span>
      @if($historial['pagina']+1 < $historial['totalPaginas'])<a class="btn-secundario" href="{{ route('metas.aportes.index',['id'=>$id,'page'=>$historial['pagina']+2]) }}" rel="next">Siguiente</a>@endif
    </nav>
  </x-card></div>
  @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_METAS'))
    <p><a class="btn-secundario" href="{{ route('metas.show',$id) }}">Volver a la meta</a></p>
  @endif
@endsection
