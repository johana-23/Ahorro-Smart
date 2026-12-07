@extends('layouts.app')
@section('title', 'Notificaciones - Smart Ahorro')
@section('page-title', 'Notificaciones')
@section('page-subtitle', 'No fue posible completar la operación.')
@section('content')
  <x-card>
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    <div class="finanzas-acciones">
    <a href="{{ route('notificaciones.index') }}" class="btn-secundario">Volver a notificaciones</a>
    <a href="{{ route('dashboard') }}" class="btn-secundario">Volver al Dashboard</a>
    </div>
  </x-card>
@endsection
