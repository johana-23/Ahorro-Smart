@extends('errors.layout')

@section('codigo', (string) $exception->getStatusCode())
@section('titulo', 'Servicio temporalmente no disponible')
@section('mensaje', 'No fue posible completar la solicitud. Comprueba el estado de la operación antes de repetirla.')
