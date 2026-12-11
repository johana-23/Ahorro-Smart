@extends('layouts.app')

@section('title', 'Metas de Ahorro - Smart Ahorro')
@section('page-title', 'Metas de Ahorro')
@section('page-subtitle', 'Define y sigue el progreso de tus objetivos financieros.')

@section('content')
  @php
    // Resumen visual calculado solo con las metas que esta página ya recibe.
    $metasPagina = collect($metas->items());
    $metasActivas = $metasPagina->where('estadoMeta', 'en_progreso');
    $totalActivas = $metasActivas->count();
    $progresoGeneral = $totalActivas > 0 ? round($metasActivas->avg(fn($m) => min(100, max(0, (float) $m['progreso'])))) : 0;
    $proporcionActivas = $metasPagina->count() > 0 ? round($totalActivas * 100 / $metasPagina->count()) : 0;
  @endphp
  <div class="metas-barra">
    <div class="metas-resumen">
      <div class="metas-resumen-tarjeta">
        <span class="metas-resumen-icono" aria-hidden="true"><i class="fa-solid fa-seedling"></i></span>
        <div>
          <p class="metas-resumen-etiqueta">Metas activas en esta página:</p>
          <p class="metas-resumen-valor">{{ $totalActivas }}</p>
          <div class="barra-progreso" aria-hidden="true"><div class="barra-progreso-relleno" style="width: {{ $proporcionActivas }}%;"></div></div>
        </div>
      </div>
      <div class="metas-resumen-tarjeta">
        <div class="meta-anillo metas-resumen-anillo" style="--progreso: {{ $progresoGeneral }}" aria-hidden="true"><span></span></div>
        <div>
          <p class="metas-resumen-etiqueta">Progreso medio de metas activas en esta página:</p>
          <p class="metas-resumen-valor">{{ $totalActivas > 0 ? $progresoGeneral.'%' : 'No aplica' }}</p>
        </div>
      </div>
    </div>
    <a href="{{ route('metas.create') }}" class="btn-gradiente metas-nueva"><i class="fa-solid fa-plus" aria-hidden="true"></i> Nueva meta</a>
  </div>

  @if ($errors->any())
    <x-alerta tipo="error">@foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach</x-alerta>
  @endif
  @if ($pendiente)
    <x-alerta tipo="error">Hay una creación sin confirmar. <a href="{{ route('metas.create') }}">Reintentar con los datos originales</a>.</x-alerta>
  @endif
  @if ($metas->isEmpty())
    <x-card class="metas-vacio">
      <span class="metas-vacio-ilustracion" aria-hidden="true">
        <i class="fa-solid fa-seedling metas-vacio-planta"></i>
        <i class="fa-solid fa-piggy-bank metas-vacio-cerdito"></i>
        <i class="fa-solid fa-flag metas-vacio-bandera"></i>
        <i class="fa-solid fa-coins metas-vacio-monedas"></i>
      </span>
      <h2 class="metas-vacio-titulo">{{ $metas->total() === 0 ? 'Sin metas registradas' : 'No hay metas en esta página' }}</h2>
      <p class="metas-vacio-texto"><i class="fa-solid fa-circle-info" aria-hidden="true"></i> {{ $metas->total() === 0 ? 'Crea tu primera meta de ahorro para alcanzar tus sueños.' : 'Consulta otra página o crea una nueva meta.' }}</p>
      <p class="metas-vacio-detalle">No hay metas en esta página.</p>
      <div class="meta-anillo metas-vacio-anillo" style="--progreso: 0" aria-hidden="true"><span><strong>0%</strong><small>0 metas</small></span></div>
      <a href="{{ route('metas.create') }}" class="btn-primario metas-crear-primera"><i class="fa-solid fa-plus" aria-hidden="true"></i> {{ $metas->total() === 0 ? 'Crear mi primera meta' : 'Crear nueva meta' }}</a>
      <nav class="metas-atajos" aria-label="Ideas de metas">
        <a href="{{ route('metas.create') }}" class="metas-atajo"><span aria-hidden="true">🏠</span> Casa</a>
        <a href="{{ route('metas.create') }}" class="metas-atajo"><span aria-hidden="true">🚗</span> Vehículo</a>
        <a href="{{ route('metas.create') }}" class="metas-atajo"><span aria-hidden="true">✈️</span> Viaje</a>
        <a href="{{ route('metas.create') }}" class="metas-atajo"><span aria-hidden="true">🎓</span> Estudio</a>
        <a href="{{ route('metas.create') }}" class="metas-atajo"><span aria-hidden="true">🌱</span> Emergencias</a>
      </nav>
    </x-card>
  @else
    <div class="metas-grid">
      @foreach ($metas as $meta)
        <a href="{{ route('metas.show', $meta['id']) }}" class="meta-enlace">
          <x-card class="meta-tarjeta meta-tarjeta-{{ $meta['estadoMeta'] }}">
            @if ($meta['tieneImagen'])
              <img src="{{ route('metas.imagen', $meta['id']) }}" alt="{{ $meta['nombreMeta'] }}" class="meta-imagen" />
            @endif
            <div class="meta-encabezado">
              <h4>{{ $meta['nombreMeta'] }}</h4>
              @if ($meta['estadoMeta'] === 'cumplida')
                <x-badge tipo="cumplida">Cumplida 🎉</x-badge>
              @elseif ($meta['estadoMeta'] === 'cancelada')
                <x-badge tipo="cancelada">Cancelada</x-badge>
              @else
                <x-badge tipo="progreso">En progreso</x-badge>
              @endif
            </div>
            <div class="meta-resumen">
              <div class="meta-anillo" style="--progreso: {{ min(100, max(0, (float) $meta['progreso'])) }}" aria-hidden="true"><span><i class="fa-solid fa-bullseye"></i></span></div>
              <div class="meta-resumen-datos">
                <p class="meta-montos">
                  ${{ number_format($meta['montoActual'], 2, ',', '.') }} de ${{ number_format($meta['montoObjetivo'], 2, ',', '.') }}
                </p>
                <x-progress-bar :porcentaje="$meta['progreso']" :etiqueta="'Progreso de '.$meta['nombreMeta']" />
                <p class="meta-porcentaje">{{ $meta['progreso'] }}% completado</p>
              </div>
            </div>
          </x-card>
        </a>
      @endforeach
    </div>
  @endif
  @include('partials.paginacion-movimientos', ['paginador' => $metas, 'etiquetaPaginacion' => 'Paginación de metas'])
@endsection
