@extends('layouts.app')

@section('title', 'Reportes - Smart Ahorro')
@section('page-title', 'Reportes')
@section('page-subtitle', 'Visualiza tus ingresos, gastos y hábitos de consumo.')

@section('extra-css')
  <script src="https://cdn.jsdelivr.net/npm/chart.js@4"></script>
@endsection

@section('content')

  <x-card titulo="Ingresos vs. Gastos (últimos 6 meses)">
    <canvas id="graficaMeses" height="90"></canvas>
  </x-card>

  <div style="display:grid; grid-template-columns: 1fr 1fr; gap:16px; margin-top:16px;">
    <x-card titulo="Gasto por categoría">
      @if ($gastoPorCategoria->isEmpty())
        <p style="color:var(--texto-secundario); margin:0;">Registra gastos para ver esta gráfica.</p>
      @else
        <canvas id="graficaCategorias" height="220"></canvas>
      @endif
    </x-card>

    <x-card titulo="Gasto fijo vs. variable">
      <canvas id="graficaTipoGasto" height="220"></canvas>
    </x-card>
  </div>

  <script>
    const obtenerColoresTema = () => {
      const estilos = getComputedStyle(document.documentElement);
      return {
        texto: estilos.getPropertyValue('--texto-secundario').trim() || '#64748B',
        grid: estilos.getPropertyValue('--borde').trim() || '#E2E8F0',
        bordePie: estilos.getPropertyValue('--superficie').trim() || '#FFFFFF',
      };
    };

    const coloresIniciales = obtenerColoresTema();
    const graficas = [];

    // ---- Gráfica 1: Ingresos vs Gastos por mes ----
    const graficaMeses = new Chart(document.getElementById('graficaMeses'), {
      type: 'bar',
      data: {
        labels: @json($labels),
        datasets: [
          { label: 'Ingresos', data: @json($ingresosPorMes), backgroundColor: '#00D084' },
          { label: 'Gastos', data: @json($gastosPorMes), backgroundColor: '#F87171' },
        ],
      },
      options: {
        responsive: true,
        scales: {
          x: { ticks: { color: coloresIniciales.texto }, grid: { color: coloresIniciales.grid } },
          y: { ticks: { color: coloresIniciales.texto }, grid: { color: coloresIniciales.grid } },
        },
        plugins: { legend: { labels: { color: coloresIniciales.texto } } },
      },
    });
    graficas.push(graficaMeses);

    // ---- Gráfica 2: Gasto por categoría ----
    @if ($gastoPorCategoria->isNotEmpty())
    const graficaCategorias = new Chart(document.getElementById('graficaCategorias'), {
      type: 'pie',
      data: {
        labels: @json($gastoPorCategoria->pluck('categoria')),
        datasets: [{
          data: @json($gastoPorCategoria->pluck('total')),
          borderColor: coloresIniciales.bordePie,
          backgroundColor: ['#00D084', '#6366F1', '#FBBF24', '#F87171', '#F97316', '#0EA5E9', '#A855F7', '#14B8A6'],
        }],
      },
      options: {
        responsive: true,
        plugins: { legend: { position: 'bottom', labels: { color: coloresIniciales.texto } } },
      },
    });
    graficas.push(graficaCategorias);
    @endif

    // ---- Gráfica 3: Gasto fijo vs variable ----
    const graficaTipoGasto = new Chart(document.getElementById('graficaTipoGasto'), {
      type: 'doughnut',
      data: {
        labels: ['Fijo', 'Variable'],
        datasets: [{
          data: [{{ $gastoFijoVsVariable['fijo'] }}, {{ $gastoFijoVsVariable['variable'] }}],
          borderColor: coloresIniciales.bordePie,
          backgroundColor: ['#6366F1', '#F97316'],
        }],
      },
      options: {
        responsive: true,
        plugins: { legend: { position: 'bottom', labels: { color: coloresIniciales.texto } } },
      },
    });
    graficas.push(graficaTipoGasto);

    window.addEventListener('smart-ahorro-theme-changed', () => {
      const colores = obtenerColoresTema();
      graficas.forEach((chart) => {
        if (chart.options.scales?.x) {
          chart.options.scales.x.ticks.color = colores.texto;
          chart.options.scales.x.grid.color = colores.grid;
        }
        if (chart.options.scales?.y) {
          chart.options.scales.y.ticks.color = colores.texto;
          chart.options.scales.y.grid.color = colores.grid;
        }
        if (chart.options.plugins?.legend?.labels) {
          chart.options.plugins.legend.labels.color = colores.texto;
        }
        chart.data.datasets.forEach((ds) => {
          if (ds.borderColor) ds.borderColor = colores.bordePie;
        });
        chart.update('none');
      });
    });
  </script>
@endsection