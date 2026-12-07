@props(['porcentaje' => 0, 'etiqueta' => 'Progreso de ahorro'])
@php($valor = min(100, max(0, is_numeric($porcentaje) ? (float) $porcentaje : 0)))
<div {{ $attributes->class(['barra-progreso'])->merge(['role' => 'progressbar', 'aria-label' => $etiqueta, 'aria-valuemin' => 0, 'aria-valuemax' => 100, 'aria-valuenow' => $valor]) }}>
  <div class="barra-progreso-relleno" style="width: {{ $valor }}%;" aria-hidden="true"></div>
</div>
