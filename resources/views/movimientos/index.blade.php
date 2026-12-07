@extends('layouts.app')

@section('title', 'Movimientos - Smart Ahorro')
@section('page-title', 'Movimientos')
@section('page-subtitle', 'Administra tus ingresos y gastos desde un mismo lugar.')

@section('content')
  <div class="movimientos-tabs" role="tablist" aria-label="Secciones de movimientos">
    <a href="{{ route('movimientos.index', ['tab' => 'ingresos']) }}"
       role="tab"
       aria-selected="{{ $tab === 'ingresos' ? 'true' : 'false' }}"
       class="movimientos-tab {{ $tab === 'ingresos' ? 'active' : '' }}">
      <i class="fa-solid fa-circle-arrow-up" aria-hidden="true"></i> Ingresos
    </a>
    <a href="{{ route('movimientos.index', ['tab' => 'gastos']) }}"
       role="tab"
       aria-selected="{{ $tab === 'gastos' ? 'true' : 'false' }}"
       class="movimientos-tab {{ $tab === 'gastos' ? 'active' : '' }}">
      <i class="fa-solid fa-circle-arrow-down" aria-hidden="true"></i> Gastos
    </a>
  </div>

  @include('movimientos.saldo')
  @if ($errors->any())
    <x-alerta tipo="error">@foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach</x-alerta>
  @endif
  <x-card :titulo="$tab === 'ingresos' ? 'Historial de ingresos' : 'Historial de gastos'">
    <x-slot:acciones>
      @if ($tab === 'ingresos' || $saldo['montoInicialVigente'] !== null)
        <a href="{{ route($tab.'.create') }}" class="btn-primario"><i class="fa-solid fa-plus" aria-hidden="true"></i> {{ $tab === 'ingresos' ? 'Nuevo ingreso' : 'Nuevo gasto' }}</a>
      @else
        <span>Configura primero tu saldo inicial.</span>
      @endif
    </x-slot:acciones>
    @if ($movimientos->isEmpty())
      <p style="color:var(--texto-secundario);">No hay movimientos en esta página.</p>
    @else
      <div style="overflow-x:auto; -webkit-overflow-scrolling:touch;">
        <table class="tabla-lista">
          <thead>
            <tr>
              <th>Fecha y hora</th>
              <th>Descripción</th>
              @if ($tab === 'ingresos')<th>Origen</th>@else<th>Categoría</th><th>Tipo</th>@endif
              <th>Monto</th>
              <th>Acciones</th>
            </tr>
          </thead>
          <tbody>
            @foreach ($movimientos as $m)
              <tr>
                <td>{{ \Illuminate\Support\Carbon::parse($m[$tab === 'ingresos' ? 'fechaIngreso' : 'fechaGasto'])->format('d/m/Y') }}<br /><small>{{ $m[$tab === 'ingresos' ? 'horaIngreso' : 'horaGasto'] ?? 'Hora desconocida' }}</small></td>
                <td>{{ $m['descripcion'] ?: '—' }}</td>
                @if ($tab === 'ingresos')
                  <td>{{ $m['origenIngreso'] ?? '—' }}</td>
                @else
                  <td>{{ $m['categoriaNombre'] }}</td>
                  <td><x-badge :tipo="$m['tipoGasto']">{{ ucfirst($m['tipoGasto']) }}</x-badge></td>
                @endif
                <td style="color:var(--semaforo-{{ $tab === 'ingresos' ? 'verde' : 'rojo' }});font-weight:600;white-space:nowrap;">{{ $tab === 'ingresos' ? '+' : '-' }} ${{ number_format($m['monto'], 2, ',', '.') }}</td>
                <td style="text-align:right;white-space:nowrap;">
                  <a href="{{ route($tab.'.edit', $m['id']) }}" title="Editar" aria-label="Editar movimiento"><i class="fa-regular fa-pen-to-square" aria-hidden="true"></i></a>
                  <form action="{{ route($tab.'.destroy', $m['id']) }}" method="POST" style="display:inline;" onsubmit="return confirm('¿Eliminar este movimiento? Se recalculará el saldo disponible.');">
                    @csrf @method('DELETE')
                    <button type="submit" style="border:none;background:none;cursor:pointer;color:var(--peligro-fondo);" title="Eliminar" aria-label="Eliminar movimiento"><i class="fa-regular fa-trash-can" aria-hidden="true"></i></button>
                  </form>
                </td>
              </tr>
            @endforeach
          </tbody>
        </table>
      </div>
    @endif
    <div style="margin-top:16px;">{{ $movimientos->links() }}</div>
  </x-card>
@endsection