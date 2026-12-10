@extends('layouts.app')
@section('title', 'Gestión de acceso | Smart Ahorro')
@section('page-title', 'Gestión de acceso')
@section('content')
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    <p><a class="btn-secundario" href="{{ route('cuenta.edit') }}">Volver a mi cuenta</a></p>
@endsection
