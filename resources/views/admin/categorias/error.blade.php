@extends('layouts.app')
@section('title', 'Categorías | Smart Ahorro')
@section('page-title', 'Administración de categorías')
@section('content')
    <x-alerta tipo="error">{{ $mensaje }}</x-alerta>
    <p><a class="btn-secundario" href="{{ route('admin.categorias.index') }}">Volver a categorías</a></p>
@endsection
