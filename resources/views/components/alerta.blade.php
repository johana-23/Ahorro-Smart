@props(['tipo' => 'exito'])
@php($tipo = in_array($tipo, ['exito', 'error', 'aviso', 'info'], true) ? $tipo : 'info')
<div {{ $attributes->class(['alerta', 'alerta-'.$tipo])->merge(['role' => $tipo === 'error' ? 'alert' : 'status']) }}>{{ $slot }}</div>
