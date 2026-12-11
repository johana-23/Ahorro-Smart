@extends('layouts.app')
@section('title', $titulo.' | Smart Ahorro')
@section('page-title', $titulo)
@section('page-subtitle', 'Acceso a una meta propia por su identificador')
@section('content')
    <x-card titulo="Seleccionar meta">
        <p>Introduce el identificador de una meta propia que ya conozcas. No se consulta el catálogo de metas desde esta pantalla.</p>
        <p>Spring Boot verificará que la meta te pertenezca y que tengas autorización para realizar la operación.</p>
        @if($modulo === 'aportes')
            <p>Si no tienes acceso al detalle de metas, podrás consultar el historial y recuperar confirmaciones pendientes; los nuevos formularios que necesitan conocer su estado no estarán disponibles.</p>
        @endif
        @if($errorMeta !== null)
            <x-alerta tipo="error"><p id="error-meta">{{ $errorMeta }}</p></x-alerta>
        @endif
        <form method="GET" action="{{ route('metas.acceso.'.$modulo) }}">
            <div class="campo">
                <label for="meta">Identificador de la meta</label>
                <input id="meta" name="meta" type="text" inputmode="numeric" pattern="[1-9][0-9]{0,9}" maxlength="10" required
                    @if($errorMeta !== null) aria-invalid="true" aria-describedby="error-meta" @endif>
            </div>
            <button class="btn-primario" type="submit">Consultar</button>
        </form>
        @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_METAS'))
            <p><a class="btn-secundario" href="{{ route('metas.index') }}">Ver mis metas</a></p>
        @endif
    </x-card>
@endsection
