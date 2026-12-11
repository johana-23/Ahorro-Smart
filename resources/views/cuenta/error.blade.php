@extends('layouts.app')
@section('title', 'Mi cuenta | Smart Ahorro')
@section('page-title', 'Mi cuenta')
@section('content')
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    <p><a href="{{ route('cuenta.edit') }}">Consultar mi cuenta</a></p>
@endsection
