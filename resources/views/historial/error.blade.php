@extends('layouts.app')
@section('title', 'Historial financiero - Smart Ahorro')
@section('page-title', 'Historial financiero')
@section('page-subtitle', 'No fue posible consultar el historial.')
@section('content')
  <x-card class="historial-error">
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    <div class="finanzas-acciones">
    <a class="btn-secundario" href="{{ route('historial.index') }}"><i class="fa-regular fa-calendar" aria-hidden="true"></i> Volver al mes actual</a>
    @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_DASHBOARD'))
      <a class="btn-secundario" href="{{ route('dashboard') }}"><i class="fa-solid fa-house" aria-hidden="true"></i> Volver al Dashboard</a>
    @endif
    </div>
  </x-card>
@endsection
