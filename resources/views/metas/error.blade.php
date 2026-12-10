@extends('layouts.app')
@section('title', 'Metas - Smart Ahorro')
@section('page-title', 'Metas de ahorro')
@section('page-subtitle', 'No fue posible completar la operación.')
@section('content')
  <x-card>
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_METAS'))
      <a href="{{ route('metas.index') }}" class="btn-secundario">Volver a metas</a>
    @endif
    @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_DASHBOARD'))
      <a href="{{ route('dashboard') }}" class="btn-secundario">Volver al Dashboard</a>
    @endif
  </x-card>
@endsection
