@extends('layouts.app')

@section('title', 'Movimientos - Smart Ahorro')
@section('page-title', 'Movimientos')
@section('page-subtitle', 'Administra tus ingresos y gastos desde un mismo lugar.')

@section('content')
  <nav class="movimientos-tabs" aria-label="Secciones de movimientos">
    @if (\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_INGRESOS'))
    <a href="{{ route('movimientos.index', ['tab' => 'ingresos']) }}"
       @if ($tab === 'ingresos') aria-current="page" @endif
       class="movimientos-tab movimientos-tab-ingresos {{ $tab === 'ingresos' ? 'active' : '' }}">
      <i class="fa-solid fa-circle-arrow-up" aria-hidden="true"></i> Ingresos
    </a>
    @endif
    @if (\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_GASTOS'))
    <a href="{{ route('movimientos.index', ['tab' => 'gastos']) }}"
       @if ($tab === 'gastos') aria-current="page" @endif
       class="movimientos-tab movimientos-tab-gastos {{ $tab === 'gastos' ? 'active' : '' }}">
      <i class="fa-solid fa-circle-arrow-down" aria-hidden="true"></i> Gastos
    </a>
    @endif
  </nav>

  @include('movimientos.saldo')
  @if ($errors->any())
    <x-alerta tipo="error">@foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach</x-alerta>
  @endif
  <x-card :titulo="$tab === 'ingresos' ? 'Historial de ingresos' : 'Historial de gastos'" class="movimientos-historial movimientos-historial-{{ $tab }}">
    <x-slot:acciones>
      @if ($tab === 'ingresos' || $saldo === null || $saldo['montoInicialVigente'] !== null)
        <a href="{{ route($tab.'.create') }}" class="btn-primario"><i class="fa-solid fa-plus" aria-hidden="true"></i> {{ $tab === 'ingresos' ? 'Nuevo ingreso' : 'Nuevo gasto' }}</a>
      @else
        <span class="dashboard-chip dashboard-chip-aviso">Configura primero tu saldo inicial.</span>
      @endif
    </x-slot:acciones>
    <div class="movimientos-cuerpo">
    @if ($movimientos->isEmpty())
      <div class="movimientos-vacio">
        <span class="movimientos-vacio-icono" aria-hidden="true"><i class="fa-solid fa-file-invoice-dollar"></i><i class="fa-solid fa-magnifying-glass"></i></span>
        <p>No hay movimientos en esta página.</p>
      </div>
    @else
      <div class="tabla-desplazable" role="region" aria-label="Lista de movimientos" tabindex="0">
      <table class="tabla-lista">
        <thead><tr><th scope="col">Fecha y hora</th><th scope="col">Descripción</th>
          @if ($tab === 'ingresos')<th scope="col">Origen</th>@else<th scope="col">Categoría</th><th scope="col">Tipo</th>@endif
          <th scope="col">Monto</th><th scope="col">Acciones</th></tr></thead>
        <tbody>
          @foreach ($movimientos as $m)
            <tr>
              <td>{{ \Illuminate\Support\Carbon::parse($m[$tab === 'ingresos' ? 'fechaIngreso' : 'fechaGasto'])->format('d/m/Y') }}<br /><small>{{ $m[$tab === 'ingresos' ? 'horaIngreso' : 'horaGasto'] ?? 'Hora desconocida' }}</small></td>
              <td>{{ $m['descripcion'] ?: '—' }}</td>
              @if ($tab === 'ingresos')<td>{{ $m['origenIngreso'] ?? '—' }}</td>
              @else<td>{{ $m['categoriaNombre'] }}</td><td><x-badge :tipo="$m['tipoGasto']">{{ ucfirst($m['tipoGasto']) }}</x-badge></td>@endif
              <td class="movimiento-monto {{ $tab === 'ingresos' ? 'ingreso' : 'gasto' }}">{{ $tab === 'ingresos' ? '+' : '-' }} ${{ number_format($m['monto'], 2, ',', '.') }}</td>
              <td><div class="movimiento-acciones">
                <a href="{{ route($tab.'.edit', $m['id']) }}" class="btn-secundario" title="Editar" aria-label="Editar movimiento"><i class="fa-regular fa-pen-to-square" aria-hidden="true"></i><span>Editar</span></a>
                <form action="{{ route($tab.'.destroy', $m['id']) }}" method="POST" style="display:inline;" onsubmit="return confirm('¿Eliminar este movimiento? Se recalculará el saldo disponible.');">
                  @csrf @method('DELETE')
                  <button type="submit" class="btn-secundario" title="Eliminar" aria-label="Eliminar movimiento"><i class="fa-regular fa-trash-can" aria-hidden="true"></i><span>Eliminar</span></button>
                </form>
              </div></td>
            </tr>
          @endforeach
        </tbody>
      </table>
      </div>
    @endif
    @include('partials.paginacion-movimientos', ['paginador' => $movimientos])
    </div>
  </x-card>
@endsection
