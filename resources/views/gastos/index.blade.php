@extends('layouts.app')

@section('title', 'Gastos - Smart Ahorro')
@section('page-title', 'Gastos')
@section('page-subtitle', 'Controla tus egresos, fijos y variables.')

@section('content')
  <x-card titulo="Historial de gastos">
    <x-slot:acciones>
      <a href="{{ route('gastos.create') }}" class="btn-primario"><i class="fa-solid fa-plus" aria-hidden="true"></i> Nuevo gasto</a>
    </x-slot:acciones>

    @if ($gastos->isEmpty())
      <p style="color:var(--texto-secundario); margin:0;">Todavía no has registrado ningún gasto.</p>
    @else
      <div style="overflow-x:auto; -webkit-overflow-scrolling:touch;">
        <table class="tabla-lista">
          <thead>
            <tr><th>Fecha</th><th>Descripción</th><th>Categoría</th><th>Tipo</th><th>Monto</th><th></th></tr>
          </thead>
          <tbody>
            @foreach ($gastos as $gasto)
              <tr>
                <td style="white-space:nowrap;">{{ $gasto->fecha_gasto->format('d/m/Y') }}</td>
                <td>{{ $gasto->descripcion ?: '—' }}</td>
                <td>{{ $gasto->categoria->nombre_categoria ?? '—' }}</td>
                <td><x-badge :tipo="$gasto->tipo_gasto">{{ ucfirst($gasto->tipo_gasto) }}</x-badge></td>
                <td style="color: var(--semaforo-rojo); font-weight:600; white-space:nowrap;">- ${{ number_format($gasto->monto, 0, ',', '.') }}</td>
                <td style="text-align:right; white-space:nowrap;">
                  <a href="{{ route('gastos.edit', $gasto) }}" title="Editar" aria-label="Editar gasto"><i class="fa-regular fa-pen-to-square" aria-hidden="true"></i></a>
                  &nbsp;
                  <form action="{{ route('gastos.destroy', $gasto) }}" method="POST" style="display:inline;" onsubmit="return confirm('¿Eliminar este gasto?');">
                    @csrf @method('DELETE')
                    <button type="submit" style="border:none;background:none;cursor:pointer;color:var(--semaforo-rojo);border-radius:4px;" title="Eliminar" aria-label="Eliminar gasto"><i class="fa-regular fa-trash-can" aria-hidden="true"></i></button>
                  </form>
                </td>
              </tr>
            @endforeach
          </tbody>
        </table>
      </div>
      <div style="margin-top:16px;">{{ $gastos->links() }}</div>
    @endif
  </x-card>
@endsection