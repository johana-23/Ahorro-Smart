@extends('layouts.app')
@section('title', 'Roles | Smart Ahorro')
@section('page-title', 'Gestión de roles')
@section('content')
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'),'ADM_ROLES_LEER'))
        <p><a class="btn-secundario" href="{{ route('admin.roles.index') }}">Volver a roles</a></p>
    @else
        <p><a class="btn-secundario" href="{{ route('cuenta.edit') }}">Volver a mi cuenta</a></p>
    @endif
@endsection
