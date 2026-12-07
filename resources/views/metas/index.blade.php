@extends('layouts.app')

@section('title', 'Metas de Ahorro - Smart Ahorro')
@section('page-title', 'Metas de Ahorro')
@section('page-subtitle', 'Define y sigue el progreso de tus objetivos financieros.')

@section('content')
  <div style="display:flex; justify-content:flex-end; margin-bottom:16px;">
    <a href="{{ route('metas.create') }}" class="btn-gradiente"><i class="fa-solid fa-plus"></i> Nueva meta</a>
  </div>

  @if ($errors->any())
    <x-alerta tipo="error">@foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach</x-alerta>
  @endif
  @if ($pendiente)
    <x-alerta tipo="error">Hay una creación sin confirmar. <a href="{{ route('metas.create') }}">Reintentar con los datos originales</a>.</x-alerta>
  @endif
  @if ($metas->isEmpty())
    <x-card>
      <p style="color:var(--texto-secundario); margin:0;">No hay metas en esta página.</p>
    </x-card>
  @else
    <div style="display:grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 280px), 1fr)); gap:16px;">
      @foreach ($metas as $meta)
        <a href="{{ route('metas.show', $meta['id']) }}" class="meta-enlace">
          <x-card>
            @if ($meta['tieneImagen'])
              <img src="{{ route('metas.imagen', $meta['id']) }}" alt="{{ $meta['nombreMeta'] }}" style="width:100%; height:120px; object-fit:contain;  background:var(--fondo); border-radius:8px; margin-bottom:12px;" />
            @endif
            <div class="meta-encabezado">
              <h4 style="margin:0;">{{ $meta['nombreMeta'] }}</h4>
              @if ($meta['estadoMeta'] === 'cumplida')
                <x-badge tipo="cumplida">Cumplida 🎉</x-badge>
              @elseif ($meta['estadoMeta'] === 'cancelada')
                <x-badge tipo="cancelada">Cancelada</x-badge>
              @else
                <x-badge tipo="progreso">En progreso</x-badge>
              @endif
            </div>
            <p style="font-size:13px; color:var(--texto-secundario); margin:0 0 10px 0;">
              ${{ number_format($meta['montoActual'], 2, ',', '.') }} de ${{ number_format($meta['montoObjetivo'], 2, ',', '.') }}
            </p>
            <x-progress-bar :porcentaje="$meta['progreso']" :etiqueta="'Progreso de '.$meta['nombreMeta']" />
            <p style="font-size:12px; color:var(--texto-secundario); margin-top:6px;">{{ $meta['progreso'] }}% completado</p>
          </x-card>
        </a>
      @endforeach
    </div>
  @endif
  @include('partials.paginacion-movimientos', ['paginador' => $metas, 'etiquetaPaginacion' => 'Paginación de metas'])
@endsection
