@extends('layouts.app')
@section('title', 'Notificaciones - Smart Ahorro')
@section('page-title', 'Notificaciones')
@section('page-subtitle', 'Tus recordatorios, avances y alertas de ahorro.')
@section('content')
  @if ($errors->any())
    <x-alerta tipo="error">@foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach</x-alerta>
  @endif
  @php
    $activacion = old('habilitado', (int)$preferencias['habilitado']);
    $activacion = in_array($activacion, [0, 1, '0', '1'], true) ? (string)$activacion : (string)(int)$preferencias['habilitado'];
    $hora = old('horaPreferida', $preferencias['horaPreferida']);
    $hora = is_string($hora) ? $hora : $preferencias['horaPreferida'];
  @endphp
  <x-card titulo="Preferencias de recordatorios">
    <form method="POST" action="{{ route('notificaciones.preferencias') }}">
      @csrf
      <div class="campo">
        <label for="habilitado">Recordatorios financieros</label>
        <select id="habilitado" name="habilitado" required @error('habilitado') aria-invalid="true" aria-describedby="error-habilitado" @enderror>
          <option value="0" @selected($activacion === '0')>Desactivados</option>
          <option value="1" @selected($activacion === '1')>Activados</option>
        </select>
        @error('habilitado')<p class="campo-error" id="error-habilitado">{{ $message }}</p>@enderror
      </div>
      <div class="campo">
        <label for="frecuencia">Frecuencia</label>
        <select id="frecuencia" name="frecuencia" required @error('frecuencia') aria-invalid="true" aria-describedby="error-frecuencia" @enderror>
          @foreach (['diaria'=>'Diaria','semanal'=>'Semanal (lunes)','mensual'=>'Mensual (primer día)'] as $valor=>$etiqueta)
            <option value="{{ $valor }}" @selected(old('frecuencia', $preferencias['frecuencia']) === $valor)>{{ $etiqueta }}</option>
          @endforeach
        </select>
        @error('frecuencia')<p class="campo-error" id="error-frecuencia">{{ $message }}</p>@enderror
      </div>
      <div class="campo">
        <label for="horaPreferida">Hora preferida (Colombia)</label>
        <input id="horaPreferida" type="time" name="horaPreferida" required step="60" value="{{ $hora }}" @error('horaPreferida') aria-invalid="true" aria-describedby="error-horaPreferida" @enderror />
        @error('horaPreferida')<p class="campo-error" id="error-horaPreferida">{{ $message }}</p>@enderror
      </div>
      <p style="color:var(--texto-secundario);">Desactivar recordatorios no desactiva las alertas de avance ni de incumplimiento.</p>
      @if (!$preferencias['configurada'])
        <p>Aún no has configurado tus recordatorios.</p>
      @endif
      <p style="color:var(--texto-secundario);">Última generación: {{ $preferencias['fechaUltimaGeneracion'] === null ? 'Sin recordatorios generados' : str_replace('T', ' ', substr($preferencias['fechaUltimaGeneracion'], 0, 16)) }}</p>
      <button type="submit" class="btn-gradiente">Guardar preferencias</button>
    </form>
  </x-card>
  <div class="finanzas-seccion">
    <x-card titulo="Bandeja de notificaciones">
      <p>{{ $notificacionesNuevas }} sin leer</p>
      <nav class="finanzas-acciones" aria-label="Filtros de notificaciones">
        @foreach ([''=>'Todas','no_leida'=>'Sin leer','leida'=>'Leídas'] as $valor=>$etiqueta)
          <a class="{{ ($estado ?? '') === $valor ? 'btn-gradiente' : 'btn-secundario' }}" href="{{ route('notificaciones.index', $valor === '' ? [] : ['estado'=>$valor]) }}" @if (($estado ?? '') === $valor) aria-current="page" @endif>{{ $etiqueta }}</a>
        @endforeach
      </nav>
      @forelse ($notificaciones as $notificacion)
        <article class="notificacion-fila{{ $notificacion['estado'] === 'no_leida' ? ' notificacion-nueva' : '' }}">
          <div class="notificacion-texto">
            <p style="margin:0 0 4px;{{ $notificacion['estado'] === 'no_leida' ? 'font-weight:600;' : '' }}">{{ $notificacion['mensaje'] }}</p>
            <small style="color:var(--texto-secundario);">{{ ['recordatorio'=>'Recordatorio','progreso'=>'Progreso','alerta'=>'Alerta','meta_alcanzada'=>'Meta alcanzada'][$notificacion['tipoNotificacion']] }} · {{ str_replace('T',' ',substr($notificacion['fechaEnvio'],0,16)) }}</small>
            <x-badge :tipo="$notificacion['estado'] === 'leida' ? 'neutro' : 'progreso'">{{ $notificacion['estado'] === 'leida' ? 'Leída' : 'Sin leer' }}</x-badge>
          </div>
          @if ($notificacion['estado'] === 'no_leida')
            <form action="{{ route('notificaciones.leida', $notificacion['id']) }}" method="POST">
              @csrf
              <button type="submit" class="btn-secundario">Marcar leída</button>
            </form>
          @endif
        </article>
      @empty
        <p style="color:var(--texto-secundario);">No hay notificaciones en esta página.</p>
      @endforelse
      @include('partials.paginacion-movimientos', ['paginador' => $notificaciones, 'etiquetaPaginacion' => 'Paginación de notificaciones'])
    </x-card>
  </div>
@endsection
