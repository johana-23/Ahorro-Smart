@extends('layouts.app')
@section('title', 'Perfil no disponible - Smart Ahorro')
@section('page-title', 'Perfil no disponible')
@section('page-subtitle', 'Consulta y actualización de tu perfil.')
@section('content')
  <x-card titulo="No fue posible completar la solicitud">
    <p role="alert">{{ $mensaje }}</p>
    <a href="{{ route('perfil.edit') }}">Consultar mi perfil</a>
  </x-card>
@endsection
