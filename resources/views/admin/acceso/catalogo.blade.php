@extends('layouts.app')
@section('title', 'Catálogo de permisos | Smart Ahorro')
@section('page-title', 'Catálogo de permisos')
@section('page-subtitle', 'Permisos disponibles en Spring Boot · Solo consulta')
@section('content')
    <x-card titulo="Permisos registrados">
        <p>Total: {{ count($permisos) }}</p>
        @forelse(collect($permisos)->groupBy('modulo') as $modulo => $grupo)
            <h3>{{ $modulo }}</h3>
            <dl>
                @foreach($grupo as $permiso)
                    <dt><strong>{{ $permiso['codigo'] }}</strong> — {{ $permiso['nombre'] }}</dt>
                    <dd>{{ $permiso['descripcion'] ?? 'Sin descripción' }}</dd>
                @endforeach
            </dl>
        @empty
            <p>No se encontraron permisos.</p>
        @endforelse
    </x-card>
@endsection
