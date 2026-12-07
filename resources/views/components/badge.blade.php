@props(['tipo' => 'progreso'])
@php($tipo = in_array($tipo, ['fijo', 'variable', 'cumplida', 'progreso', 'cancelada', 'neutro'], true) ? $tipo : 'neutro')
<span {{ $attributes->class(['badge', 'badge-'.$tipo]) }}>{{ $slot }}</span>
