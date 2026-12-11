@extends('layouts.app')
@section('title', 'Movimientos - Smart Ahorro')
@section('page-title', 'Movimientos')
@section('page-subtitle', 'No fue posible completar la operación.')
@section('content')
  <x-card>
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    @if (\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), $tipo === 'gastos' ? 'FIN_GASTOS' : 'FIN_INGRESOS'))
      <a href="{{ route('movimientos.index', ['tab' => $tipo]) }}" class="btn-secundario">Volver a Movimientos</a>
    @endif
    <a href="{{ route(\App\Support\NavegacionRbac::inicio(request()->attributes->get('spring_identity'))) }}" class="btn-secundario">Volver al inicio autorizado</a>
  </x-card>
@endsection
