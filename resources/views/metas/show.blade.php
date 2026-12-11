@extends('layouts.app')
@section('title', $meta['nombreMeta'] . ' - Smart Ahorro')
@section('page-title', $meta['nombreMeta'])
@section('page-subtitle', 'Detalle y seguimiento de tu meta.')
@section('content')
  @if ($errors->any())
    <x-alerta tipo="error">@foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach</x-alerta>
  @endif
  <div style="display:grid; grid-template-columns:repeat(auto-fit,minmax(min(100%,300px),1fr)); gap:20px;">
    <x-card>
      @if ($meta['tieneImagen'])
        <img src="{{ route('metas.imagen', $meta['id']) }}" alt="Imagen motivacional: {{ $meta['nombreMeta'] }}" style="width:100%; max-height:220px; object-fit:contain; background:var(--fondo); border-radius:8px; margin-bottom:16px;" />
      @endif
      <p><strong>Ahorrado:</strong> ${{ number_format($meta['montoActual'], 2, ',', '.') }} de ${{ number_format($meta['montoObjetivo'], 2, ',', '.') }}</p>
      <x-progress-bar :porcentaje="$meta['progreso']" :etiqueta="'Progreso de '.$meta['nombreMeta']" />
      <p style="font-size:13px; color:var(--texto-secundario);">{{ $meta['progreso'] }}% completado</p>
      <hr style="border:none; border-top:1px solid var(--borde); margin:16px 0;" />
      <p><strong>Monto pendiente:</strong> ${{ number_format($meta['montoPendiente'], 2, ',', '.') }}</p>
      <p><strong>Fecha de inicio:</strong> {{ \Illuminate\Support\Carbon::parse($meta['fechaInicio'])->format('d/m/Y') }}</p>
      <p><strong>Fecha límite estimada:</strong> {{ \Illuminate\Support\Carbon::parse($meta['fechaLimite'])->format('d/m/Y') }}</p>
      <p><strong>Estado:</strong> <x-badge :tipo="$meta['estadoMeta'] === 'cumplida' ? 'cumplida' : ($meta['estadoMeta'] === 'cancelada' ? 'cancelada' : 'progreso')">{{ ucfirst(str_replace('_', ' ', $meta['estadoMeta'])) }}</x-badge></p>
      @if ($meta['estadoMeta'] === 'en_progreso')
        <a href="{{ route('metas.edit', $meta['id']) }}" class="btn-secundario">Editar meta</a>
      @endif
    </x-card>
    <x-card titulo="Seguimiento de ahorro">
      @if ($meta['estadoMeta'] === 'cumplida')
        <p style="color:var(--texto-exito); font-weight:600;">¡Meta cumplida!</p>
      @elseif ($meta['estadoMeta'] === 'cancelada')
        <p>Meta cancelada. Se conserva el historial.</p>
      @endif
      @if ($meta['estadoMeta'] !== 'cancelada')
        @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_SIMULACIONES'))
          <p><a href="{{ route('metas.simulacion.index', $meta['id']) }}" class="btn-secundario">Proyecciones y simulaciones</a></p>
        @endif
      @endif
      @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_PLANES'))
        <p><a href="{{ route('metas.planes.index', $meta['id']) }}" class="btn-secundario">Planes de ahorro y cuotas</a></p>
      @endif
      @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_APORTES'))
        <p><a href="{{ route('metas.aportes.index', $meta['id']) }}" class="btn-gradiente">Aportes, historial y cancelación</a></p>
      @endif
      <hr style="border:none; border-top:1px solid var(--borde); margin:16px 0;" />
      <form method="POST" action="{{ route('metas.imagen.guardar', $meta['id']) }}" enctype="multipart/form-data">
        @csrf
        <div class="campo">
          <label for="imagen">{{ $meta['tieneImagen'] ? 'Reemplazar imagen motivacional' : 'Agregar imagen motivacional' }}</label>
          <small>JPG, PNG o WEBP, máximo 2 MB.</small>
          <input type="file" name="imagen" id="imagen" accept="image/jpeg,image/png,image/webp" required />
        </div>
        <button type="submit" class="btn-gradiente">Guardar imagen</button>
      </form>
    </x-card>
  </div>
  <div style="margin-top:16px;"><a href="{{ route('metas.index') }}" class="btn-secundario">← Volver a metas</a></div>
@endsection
