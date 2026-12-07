@extends('layouts.app')
@section('title', 'Dashboard no disponible - Smart Ahorro')
@section('page-title', 'Dashboard no disponible')
@section('page-subtitle', 'No se muestran saldos estimados como si fueran reales.')
@section('content')
    <x-card titulo="No fue posible cargar el Dashboard">
        <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
        <div class="finanzas-acciones">
            <a class="btn-primario" href="{{ route('dashboard') }}">Volver a intentar</a>
        </div>
    </x-card>
@endsection
