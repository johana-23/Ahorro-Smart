@extends('layouts.app')
@section('title', 'Metas - Smart Ahorro')
@section('page-title', 'Metas de ahorro')
@section('page-subtitle', 'No fue posible completar la operación.')
@section('content')
  <x-card>
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    <a href="{{ route('metas.index') }}" class="btn-secundario">Volver a metas</a>
    <a href="{{ route('dashboard') }}" class="btn-secundario">Volver al Dashboard</a>
  </x-card>
@endsection
