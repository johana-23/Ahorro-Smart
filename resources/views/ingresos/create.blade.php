@extends('layouts.app')
@section('title', 'Nuevo ingreso - Smart Ahorro')
@section('page-title', 'Nuevo ingreso')
@section('page-subtitle', 'Administra tus movimientos financieros.')
@section('content')
  @include('movimientos.formulario')
@endsection