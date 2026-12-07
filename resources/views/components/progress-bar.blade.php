{{--
  Uso: <x-progress-bar :porcentaje="$meta->progreso" />
--}}
@props(['porcentaje' => 0])
@php($valor = min(100, max(0, (int) round((float) $porcentaje))))
<div class="barra-progreso" role="progressbar" aria-valuenow="{{ $valor }}" aria-valuemin="0" aria-valuemax="100">
  <div class="barra-progreso-relleno" style="width: {{ $valor }}%;"></div>
</div>