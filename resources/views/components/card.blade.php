@props(['titulo' => null, 'class' => ''])
<div {{ $attributes->class(['tarjeta', $class]) }}>
  @if ($titulo !== null)
    <div class="tarjeta-encabezado">
      <h3>{{ $titulo }}</h3>
      {{ $acciones ?? '' }}
    </div>
  @endif
  {{ $slot }}
</div>
