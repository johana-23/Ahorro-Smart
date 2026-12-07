@extends('layouts.app')

@section('title', 'Gastos - Smart Ahorro')
@section('page-title', 'Gastos')
@section('page-subtitle', 'Controla tus egresos, fijos y variables.')

@section('content')
  <x-card titulo="Historial de gastos">
    <x-slot:acciones>
      <a href="{{ route('gastos.create') }}" class="btn-primario"><i class="fa-solid fa-plus"></i> Nuevo gasto</a>
    </x-slot:acciones>

    @if ($gastos->isEmpty())
      <p style="color:var(--texto-secundario);">Todavía no has registrado ningún gasto.</p>
    @else
      <div class="tabla-desplazable" role="region" aria-label="Lista de gastos" tabindex="0">
      <table class="tabla-lista">
        <thead>
          <tr><th scope="col">Fecha</th><th scope="col">Descripción</th><th scope="col">Categoría</th><th scope="col">Tipo</th><th scope="col">Monto</th><th scope="col">Acciones</th></tr>
        </thead>
        <tbody>
          @foreach ($gastos as $gasto)
            <tr>
              <td>{{ $gasto->fecha_gasto->format('d/m/Y') }}</td>
              <td>{{ $gasto->descripcion ?: '—' }}</td>
              <td>{{ $gasto->categoria->nombre_categoria ?? '—' }}</td>
              <td><x-badge :tipo="$gasto->tipo_gasto">{{ ucfirst($gasto->tipo_gasto) }}</x-badge></td>
              <td class="movimiento-monto gasto">- ${{ number_format($gasto->monto, 2, ',', '.') }}</td>
              <td><div class="movimiento-acciones">
                <a href="{{ route('gastos.edit', $gasto) }}" class="btn-secundario" title="Editar" aria-label="Editar movimiento"><i class="fa-regular fa-pen-to-square" aria-hidden="true"></i><span>Editar</span></a>
                &nbsp;
                <form action="{{ route('gastos.destroy', $gasto) }}" method="POST" style="display:inline;" onsubmit="return confirm('¿Eliminar este gasto?');">
                  @csrf @method('DELETE')
                  <button type="submit" class="btn-secundario" title="Eliminar" aria-label="Eliminar movimiento"><i class="fa-regular fa-trash-can" aria-hidden="true"></i><span>Eliminar</span></button>
                </form>
              </div></td>
            </tr>
          @endforeach
        </tbody>
      </table>
      </div>
      @include('partials.paginacion-movimientos', ['paginador' => $gastos])
    @endif
  </x-card>
@endsection
