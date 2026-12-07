@if ($evaluacion === null)
  <p>Sin cuotas futuras evaluables para determinar la viabilidad.</p>
@else
  <p><strong>Viabilidad:</strong> {{ $viabilidades[$evaluacion['viabilidad']] }}</p>
  <details class="ahorro-detalle">
    <summary>Evaluación mensual de compromisos</summary>
    <div class="tabla-desplazable tabla-ahorro" role="region" aria-label="Evaluación mensual de compromisos" tabindex="0"><table class="tabla-lista" aria-label="Evaluación mensual de compromisos">
        <thead><tr><th scope="col">Mes</th><th scope="col">Otros planes</th><th scope="col">Capacidad restante</th><th scope="col">Aporte evaluado</th></tr></thead>
        <tbody>@foreach ($evaluacion['meses'] as $m)
          <tr><td>{{ $m['periodo'] }}</td><td>{{ $dinero($m['otrosPlanes']) }}</td><td>{{ $dinero($m['capacidadRestante']) }}</td><td>{{ $dinero($m['aporteEvaluado']) }}</td></tr>
        @endforeach</tbody>
      </table>
    </div>
  </details>
@endif
