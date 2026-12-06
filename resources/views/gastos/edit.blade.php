@extends('layouts.app')
@section('title', 'Editar gasto - Smart Ahorro')
@section('page-title', 'Editar gasto')
@section('page-subtitle', 'Administra tus movimientos financieros.')
@section('content')
  @include('movimientos.formulario')
@endsection