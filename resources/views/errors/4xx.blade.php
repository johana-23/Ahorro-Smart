@extends('errors.layout')

@section('codigo', (string) $exception->getStatusCode())
@section('titulo', 'No fue posible atender la solicitud')
@section('mensaje', 'Revisa la solicitud o vuelve al inicio.')
