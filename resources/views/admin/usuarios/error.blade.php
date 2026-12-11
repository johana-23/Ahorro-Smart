@extends('layouts.app')
@section('title', 'Administración de usuarios | Smart Ahorro')
@section('page-title', 'Administración de usuarios')
@section('content')
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'ADM_USUARIOS_LEER'))
        <p><a class="btn-secundario" href="{{ route('admin.usuarios.index') }}">Volver a usuarios</a></p>
    @else
        <p><a class="btn-secundario" href="{{ route('cuenta.edit') }}">Volver a mi cuenta</a></p>
    @endif
@endsection
