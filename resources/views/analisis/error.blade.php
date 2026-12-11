@extends('layouts.app')
@section('title', 'Análisis financiero - Smart Ahorro')
@section('page-title', 'Análisis financiero')
@section('page-subtitle', 'No fue posible consultar el análisis.')
@section('content')
  <x-card>
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    <div class="finanzas-acciones">
    <a class="btn-secundario" href="{{ route('analisis.index') }}">Volver al mes actual</a>
    @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_DASHBOARD'))
      <a class="btn-secundario" href="{{ route('dashboard') }}">Volver al Dashboard</a>
    @endif
    </div>
  </x-card>
@endsection
