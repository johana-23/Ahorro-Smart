@extends('layouts.app')

@section('title', 'Reportes - Smart Ahorro')
@section('page-title', 'Reportes')
@section('page-subtitle', 'Visualiza tus ingresos, gastos y hábitos de consumo.')

@section('extra-css')
  <script src="https://cdn.jsdelivr.net/npm/chart.js@4"></script>
  <style>
    .reportes-grid {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: 16px;
      margin-top: 16px;
    }
    .reportes-canvas-wrap {
      position: relative;
      width: 100%;
      min-width: 0;
    }
    @media (max-width: 900px) {
      .reportes-grid {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  </style>
@endsection

@section('content')

  <x-card titulo="Ingresos vs. Gastos (últimos 6 meses)">
    <div class="reportes-canvas-wrap">
      <canvas id="graficaMeses" height="90" aria-label="Gráfica de barras de ingresos frente a gastos en los últimos 6 meses" role="img"></canvas>
    </div>
  </x-card>

  <div class="reportes-grid">
    <x-card titulo="Gasto por categoría">
      @if ($gastoPorCategoria->isEmpty())
        <p style="color:var(--texto-secundario); margin:0;">Registra gastos para ver esta gráfica.</p>
      @else
        <div class="reportes-canvas-wrap">
          <canvas id="graficaCategorias" height="220" aria-label="Gráfica circular de gasto por categoría" role="img"></canvas>
        </div>
      @endif
    </x-card>

    <x-card titulo="Gasto fijo vs. variable">
      <div class="reportes-canvas-wrap">
        <canvas id="graficaTipoGasto" height="220" aria-label="Gráfica de anillo de gasto fijo frente a variable" role="img"></canvas>
      </div>
    </x-card>
  </div>

  <script>
    function obtenerColoresTema() {
      const estilos = getComputedStyle(document.documentElement);
      return {
        texto: estilos.getPropertyValue('--texto-secundario').trim() || '#64748B',
        grid: estilos.getPropertyValue('--borde').trim() || '#E2E8F0',
        bordePie: estilos.getPropertyValue('--superficie').trim() || '#FFFFFF',
      };
    }

    const coloresIniciales = obtenerColoresTema();
    const graficas = [];

    // ---- Gráfica 1: Ingresos vs Gastos por mes ----
    const chartMeses = new Chart(document.getElementById('graficaMeses'), {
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
    graficas.push(chartMeses);

    // ---- Gráfica 2: Gasto por categoría ----
    @if ($gastoPorCategoria->isNotEmpty())
    const chartCategorias = new Chart(document.getElementById('graficaCategorias'), {
      type: 'pie',
      data: {
        labels: @json($gastoPorCategoria->pluck('categoria')),
        datasets: [{
          data: @json($gastoPorCategoria->pluck('total')),
          backgroundColor: ['#00D084', '#6366F1', '#FBBF24', '#F87171', '#F97316', '#0EA5E9', '#A855F7', '#14B8A6'],
          borderWidth: 2,
          borderColor: coloresIniciales.bordePie,
        }],
      },
      options: {
        responsive: true,
        plugins: { legend: { position: 'bottom', labels: { color: coloresIniciales.texto } } },
      },
    });
    graficas.push(chartCategorias);
    @endif

    // ---- Gráfica 3: Gasto fijo vs variable ----
    const chartTipoGasto = new Chart(document.getElementById('graficaTipoGasto'), {
      type: 'doughnut',
      data: {
        labels: ['Fijo', 'Variable'],
        datasets: [{
          data: [{{ $gastoFijoVsVariable['fijo'] }}, {{ $gastoFijoVsVariable['variable'] }}],
          backgroundColor: ['#6366F1', '#F97316'],
          borderWidth: 2,
          borderColor: coloresIniciales.bordePie,
        }],
      },
      options: {
        responsive: true,
        plugins: { legend: { position: 'bottom', labels: { color: coloresIniciales.texto } } },
      },
    });
    graficas.push(chartTipoGasto);

    window.addEventListener('smart-ahorro-theme-changed', () => {
      const nuevosColores = obtenerColoresTema();
      graficas.forEach((chart) => {
        if (chart.options.scales?.x) {
          chart.options.scales.x.ticks.color = nuevosColores.texto;
          chart.options.scales.x.grid.color = nuevosColores.grid;
        }
        if (chart.options.scales?.y) {
          chart.options.scales.y.ticks.color = nuevosColores.texto;
          chart.options.scales.y.grid.color = nuevosColores.grid;
        }
        if (chart.options.plugins?.legend?.labels) {
          chart.options.plugins.legend.labels.color = nuevosColores.texto;
        }
        if (chart.config.type === 'pie' || chart.config.type === 'doughnut') {
          chart.data.datasets.forEach((ds) => {
            ds.borderColor = nuevosColores.bordePie;
          });
        }
        chart.update('none');
      });
    });
  </script>
@endsection