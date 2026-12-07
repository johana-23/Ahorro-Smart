@extends('layouts.app')
@section('title', 'Editar meta - Smart Ahorro')
@section('page-title', 'Editar meta')
@section('page-subtitle', 'Actualiza las condiciones sin alterar tu historial de ahorro.')
@section('content')
  <x-card>
    <p>La fecha de inicio y el dinero reservado no se modifican mediante este formulario.</p>
    <form method="POST" action="{{ route('metas.update', $meta['id']) }}">
      @csrf @method('PUT')
      @include('metas.campos', ['meta' => $meta, 'pendiente' => []])
      @if ($errors->any())
        <x-alerta tipo="error">@foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach</x-alerta>
      @endif
      <button type="submit" class="btn-gradiente">Guardar cambios</button>
      <a href="{{ route('metas.show', $meta['id']) }}" class="btn-secundario">Cancelar</a>
    </form>
  </x-card>
@endsection
