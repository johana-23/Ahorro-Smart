@extends('layouts.app')

@section('title', 'Ingresos - Smart Ahorro')
@section('page-title', 'Ingresos')
@section('page-subtitle', 'Lleva el control de tus entradas de dinero.')

@section('content')
  <x-card titulo="Historial de ingresos">
    <x-slot:acciones>
      <a href="{{ route('ingresos.create') }}" class="btn-primario"><i class="fa-solid fa-plus"></i> Nuevo ingreso</a>
    </x-slot:acciones>

    @if ($ingresos->isEmpty())
      <p style="color:var(--texto-secundario);">Todavía no has registrado ningún ingreso.</p>
    @else
      <div class="tabla-desplazable" role="region" aria-label="Lista de ingresos" tabindex="0">
      <table class="tabla-lista">
        <thead>
          <tr><th scope="col">Fecha</th><th scope="col">Descripción</th><th scope="col">Monto</th><th scope="col">Acciones</th></tr>
        </thead>
        <tbody>
          @foreach ($ingresos as $ingreso)
            <tr>
              <td>{{ $ingreso->fecha_ingreso->format('d/m/Y') }}</td>
              <td>{{ $ingreso->descripcion ?: '—' }}</td>
              <td class="movimiento-monto ingreso">+ ${{ number_format($ingreso->monto, 2, ',', '.') }}</td>
              <td><div class="movimiento-acciones">
                <a href="{{ route('ingresos.edit', $ingreso) }}" class="btn-secundario" title="Editar" aria-label="Editar movimiento"><i class="fa-regular fa-pen-to-square" aria-hidden="true"></i><span>Editar</span></a>
                &nbsp;
                <form action="{{ route('ingresos.destroy', $ingreso) }}" method="POST" style="display:inline;" onsubmit="return confirm('¿Eliminar este ingreso?');">
                  @csrf @method('DELETE')
                  <button type="submit" class="btn-secundario" title="Eliminar" aria-label="Eliminar movimiento"><i class="fa-regular fa-trash-can" aria-hidden="true"></i><span>Eliminar</span></button>
                </form>
              </div></td>
            </tr>
          @endforeach
        </tbody>
      </table>
      </div>
      @include('partials.paginacion-movimientos', ['paginador' => $ingresos])
    @endif
  </x-card>
@endsection
