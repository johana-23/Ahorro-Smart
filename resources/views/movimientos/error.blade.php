@extends('layouts.app')
@section('title', 'Movimientos - Smart Ahorro')
@section('page-title', 'Movimientos')
@section('page-subtitle', 'No fue posible completar la operación.')
@section('content')
  <x-card>
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    <a href="{{ route('movimientos.index', ['tab' => $tipo]) }}" class="btn-secundario">Volver a Movimientos</a>
    <a href="{{ route('dashboard') }}" class="btn-secundario">Volver al Dashboard</a>
  </x-card>
@endsection
