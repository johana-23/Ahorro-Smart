@extends('layouts.app')
@section('title', 'Confirmación pendiente - Smart Ahorro')
@section('page-title', 'Confirmación pendiente')
@section('page-subtitle', 'Recuperación de una operación financiera')
@section('content')
  <x-card titulo="Solicitud pendiente">
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    <p>No se pudo consultar la meta o su historial. No registres otra operación.</p>
    @php
      $id=$pendiente['meta'];
      $dinero=fn($v)=>'$'.number_format($v,2,',','.').' COP';
    @endphp
    @include('metas.aportes.reintento')
    <p><a class="btn-secundario" href="{{ route('metas.aportes.index',$id) }}">Volver a consultar historial</a></p>
  </x-card>
@endsection
