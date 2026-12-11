@extends('layouts.app')
@section('title', 'Auditoría | Smart Ahorro')
@section('page-title', 'Auditoría administrativa')
@section('content')
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    <p><a class="btn-secundario" href="{{ route('admin.auditoria.index') }}">Volver a auditoría</a></p>
@endsection
