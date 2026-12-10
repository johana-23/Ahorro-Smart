@extends('layouts.app')
@section('title', 'Reportes financieros - Smart Ahorro')
@section('page-title', 'Reportes financieros')
@section('page-subtitle', 'No fue posible consultar los reportes.')
@section('content')
  <x-card>
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    <div class="finanzas-acciones">
    <a class="btn-secundario" href="{{ route('reportes.index') }}">Volver a los últimos seis meses</a>
    @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_DASHBOARD'))
      <a class="btn-secundario" href="{{ route('dashboard') }}">Volver al Dashboard</a>
    @endif
    </div>
  </x-card>
@endsection
