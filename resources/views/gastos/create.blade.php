@extends('layouts.app')
@section('title', 'Nuevo gasto - Smart Ahorro')
@section('page-title', 'Nuevo gasto')
@section('page-subtitle', 'Administra tus movimientos financieros.')
@section('content')
  @include('movimientos.formulario')
@endsection