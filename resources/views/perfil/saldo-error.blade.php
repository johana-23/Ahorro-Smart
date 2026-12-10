@extends('layouts.app')
@section('title', 'Saldo inicial no disponible - Smart Ahorro')
@section('page-title', 'Saldo inicial no disponible')
@section('page-subtitle', 'Mi Perfil')
@section('content')
  <x-card titulo="No fue posible completar la solicitud">
    <p role="alert">{{ $mensaje }}</p>
    <a href="{{ route('perfil.saldo.edit') }}">Consultar saldo inicial</a>
    @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_PERFIL'))
      <p><a href="{{ route('perfil.edit') }}">Volver a Mi Perfil</a></p>
    @endif
  </x-card>
@endsection
