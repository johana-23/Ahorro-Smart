@extends('layouts.app')

@section('title', 'Dashboard - Smart Ahorro')
@section('page-title')
  Hola, {{ \Illuminate\Support\Str::lower($nombreUsuario) === $nombreUsuario ? \Illuminate\Support\Str::title($nombreUsuario) : $nombreUsuario }} 👋
@endsection
@section('page-subtitle', 'Este es el resumen de tu salud financiera hoy.')

@section('content')
  @php
    // Las fechas ya fueron validadas por el controlador; se formatean solo para la vista.
    $estadosPlanta = [
      'sin_metas' => 'Sin metas activas',
      'sin_aportes' => 'Sin aportes nuevos',
      'floreciendo' => 'Floreciendo',
      'marchitandose' => 'Marchitándose',
      'necesita_agua' => 'Necesita agua',
    ];
    $meses = [
      1 => 'enero',
      'febrero',
      'marzo',
      'abril',
      'mayo',
      'junio',
      'julio',
      'agosto',
      'septiembre',
      'octubre',
      'noviembre',
      'diciembre'
    ];
    $fechaVisible = static function (string $valor) use ($meses): string {
      $fecha = \DateTimeImmutable::createFromFormat('!Y-m-d', $valor);
      return $fecha->format('j') . ' de ' . $meses[(int) $fecha->format('n')] . ' de ' . $fecha->format('Y');
    };
    $periodoVisible = static function (string $inicio, string $fin) use ($fechaVisible): string {
      if ($inicio === $fin) {
        return $fechaVisible($inicio);
      }
      if (substr($inicio, 0, 7) === substr($fin, 0, 7)) {
        return 'Del ' . (int) substr($inicio, 8, 2) . ' al ' . $fechaVisible($fin);
      }
      return 'Del ' . $fechaVisible($inicio) . ' al ' . $fechaVisible($fin);
    };
    $dinero = static fn($v) => $v === null ? 'No determinado' : '$'.number_format($v, 2, ',', '.').' COP';
    $fechaHoraVisible = static fn($v) => $v === null ? 'No registrado' : $fechaVisible(substr($v, 0, 10)).' · '.substr($v, 11, 5).' (Colombia)';
    $estadoDatos = ['SIN_MOVIMIENTOS'=>'Sin movimientos registrados','SOLO_INGRESOS'=>'Solo ingresos registrados','SOLO_GASTOS'=>'Solo gastos registrados','CON_MOVIMIENTOS'=>'Ingresos y gastos registrados'];
    $estadoCapacidad = ['INCOMPLETA'=>'Desconocida (perfil incompleto)','POSITIVA'=>'Positiva','CERO'=>'Igual a cero','NEGATIVA'=>'Negativa'];
    $prioridades = ['ALTA'=>'Alta','MEDIA'=>'Media','INFORMATIVA'=>'Informativa'];
  @endphp
  <div class="dashboard-consulta">
    <p class="dashboard-ayuda">Información consultada: {{ $fechaHoraVisible($planta->consultado_en) }}</p>
    <a class="btn-secundario dashboard-actualizar" href="{{ route('dashboard') }}" aria-label="Actualizar dashboard"><i class="fa-solid fa-rotate" aria-hidden="true"></i> Actualizar</a>
  </div>
  <div class="dashboard-indicadores dashboard-indicadores-principales">
    <x-card titulo="Saldo disponible">
      <x-slot:acciones><i class="fa-solid fa-wallet saldo-icono icono-verde" aria-hidden="true"></i>@if ($perfil->saldo_actual !== null)
        <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary>
          <div class="dashboard-info-panel"><p>Dinero libre según tus movimientos registrados.</p></div>
        </details>@endif</x-slot:acciones>
      @if ($perfil->saldo_actual === null)
        @if ($perfil->fecha_referencia === null)
          <p class="dashboard-estado-vacio">Sin saldo inicial disponible registrado.</p>
          @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_SALDO', 'FIN_PERFIL'))
            <small><a class="dashboard-chip dashboard-chip-aviso" href="{{ route('perfil.edit') }}">Configúralo desde Mi Perfil.</a></small>
          @elseif(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_SALDO'))
            <small><a class="dashboard-chip dashboard-chip-aviso" href="{{ route('perfil.saldo.edit') }}">Configura tu saldo inicial.</a></small>
          @endif
        @else
          <p class="dashboard-estado-vacio">Saldo disponible no calculable con la información actual.</p>
          @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_SALDO'))
            <small><a class="dashboard-chip dashboard-chip-aviso" href="{{ route('perfil.saldo.edit') }}">Consulta tu saldo inicial.</a></small>
          @endif
        @endif
      @else
        <h2 class="dashboard-monto {{ $perfil->saldo_actual < 0 ? 'monto-negativo' : '' }}">
          ${{ number_format($perfil->saldo_actual, 2, ',', '.') }}</h2>
        @if ($perfil->saldo_actual < 0)
          <x-alerta tipo="error">Tu saldo disponible es negativo. Revisa tu información financiera.</x-alerta>
        @endif
      @endif
    </x-card>
    <x-card titulo="Ahorro reservado en metas">
      <x-slot:acciones><i class="fa-solid fa-piggy-bank saldo-icono icono-verde" aria-hidden="true"></i>
        <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary>
          <div class="dashboard-info-panel">
            <p>Dinero destinado a tus metas de ahorro.</p>
            <small>No forma parte del saldo disponible.</small>
          </div>
        </details></x-slot:acciones>
      <h2 class="dashboard-monto">${{ number_format($perfil->ahorro_reservado, 2, ',', '.') }}</h2>
    </x-card>
    <x-card titulo="Capacidad mensual estimada de ahorro" class="dashboard-capacidad">
      <x-slot:acciones><i class="fa-solid fa-chart-line saldo-icono icono-azul" aria-hidden="true"></i>
        <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary>
          <div class="dashboard-info-panel"><p>Según los ingresos, gastos y compromisos de tu perfil. No equivale al saldo disponible.</p></div>
        </details></x-slot:acciones>
      <p class="dashboard-monto {{ $capacidad['estado'] === 'NEGATIVA' ? 'monto-negativo' : '' }}">{{ $dinero($capacidad['monto']) }}</p>
      <p class="dashboard-capacidad-estado dashboard-chip dashboard-capacidad-{{ strtolower($capacidad['estado']) }}">{{ $estadoCapacidad[$capacidad['estado']] }}</p>
      @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_PERFIL'))
        <small><a class="dashboard-chip" href="{{ route('perfil.edit') }}"><i class="fa-regular fa-pen-to-square" aria-hidden="true"></i> Consultar perfil financiero</a></small>
      @endif
    </x-card>
  </div>
  <div class="dashboard-seccion dashboard-resumen-mensual">
    <x-card titulo="Resumen financiero del mes">
      <x-slot:acciones>
        <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary>
          <div class="dashboard-info-panel">
            <p class="dashboard-resumen-estado"><strong>{{ $estadoDatos[$analisis['estado']] }}</strong> · {{ $analisis['cantidad_ingresos'] }} {{ $analisis['cantidad_ingresos'] === 1 ? 'ingreso' : 'ingresos' }} y {{ $analisis['cantidad_gastos'] }} {{ $analisis['cantidad_gastos'] === 1 ? 'gasto' : 'gastos' }}.</p>
            @if ($analisis['dia_en_curso'])<p class="dashboard-ayuda">Día en curso. Corte: {{ $fechaHoraVisible($analisis['corte']) }}.</p>@endif
            <p class="dashboard-resumen-nota">El resultado compara los ingresos y gastos registrados del período, antes de los aportes a metas. No es un saldo adicional.</p>
          </div>
        </details>
      </x-slot:acciones>
      <p class="dashboard-periodo">{{ $periodoVisible($analisis['inicio'], $analisis['fin']) }}</p>
      @php($escalaGrafica = max(1, $analisis['ingresos'], $analisis['gastos']))
      <div class="sa-visual-flujo" aria-hidden="true">
        <div><span>Ingresos</span><div class="sa-visual-pista"><span class="sa-visual-barra sa-visual-ingreso" style="--sa-ancho: {{ 100 * max(0, $analisis['ingresos']) / $escalaGrafica }}%"></span></div></div>
        <div><span>Gastos</span><div class="sa-visual-pista"><span class="sa-visual-barra sa-visual-gasto" style="--sa-ancho: {{ 100 * max(0, $analisis['gastos']) / $escalaGrafica }}%"></span></div></div>
      </div>
      <dl class="resumen-mensual-grid">
        <div class="resumen-mensual-dato">
          <dt><i class="fa-solid fa-arrow-down indicador-ingreso" aria-hidden="true"></i>Ingresos</dt>
          <dd class="indicador-ingreso">${{ number_format($analisis['ingresos'], 2, ',', '.') }}</dd>
        </div>
        <div class="resumen-mensual-dato">
          <dt><i class="fa-solid fa-arrow-up indicador-gasto" aria-hidden="true"></i>Gastos</dt>
          <dd class="indicador-gasto">${{ number_format($analisis['gastos'], 2, ',', '.') }}</dd>
        </div>
        <div class="resumen-mensual-dato">
          <dt><i class="fa-solid fa-chart-column indicador-neutro" aria-hidden="true"></i>Resultado del mes</dt>
          <dd
            class="{{ $analisis['balance'] < 0 ? 'indicador-gasto' : ($analisis['balance'] > 0 ? 'indicador-ingreso' : '') }}">
            ${{ number_format($analisis['balance'], 2, ',', '.') }}</dd>
        </div>
      </dl>
    </x-card>
  </div>

  <div class="dashboard-panel">
    <div class="dashboard-columna">
      <div class="dashboard-seccion dashboard-metas">
        <x-card titulo="Tus metas activas">
          <x-slot:acciones>@if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_METAS'))<a href="{{ route('metas.index') }}">Ver todas</a>@endif</x-slot:acciones>
          @if ($metas->isEmpty())
            <div class="dashboard-metas-vacio">
              <i class="fa-solid fa-bullseye" aria-hidden="true"></i>
              <p class="dashboard-ayuda">Aún no tienes metas activas. @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_METAS'))<a class="btn-primario" href="{{ route('metas.create') }}">Crea una meta</a>.@endif</p>
            </div>
          @else
            <div class="dashboard-metas-lista">
              @foreach ($metas as $meta)
                <div class="dashboard-meta-resumen">
                  <div class="meta-anillo" style="--progreso: {{ min(100, max(0, (float) $meta->progreso)) }}" aria-hidden="true"><span>{{ $meta->progreso }}%</span></div>
                  <div class="dashboard-meta-cuerpo">
                    <div class="dashboard-meta-encabezado">
                      <strong>{{ $meta->nombre_meta }}</strong>
                    </div>
                    <x-progress-bar :porcentaje="$meta->progreso" :etiqueta="'Progreso de '.$meta->nombre_meta" />
                    <p class="dashboard-meta-importes"><strong>{{ $dinero($meta->monto_actual) }}</strong> de {{ $dinero($meta->monto_objetivo) }}</p>
                  </div>
                </div>
              @endforeach
            </div>
          @endif
        </x-card>
      </div>

      <div class="dashboard-indicadores dashboard-estado-ahorro">
        {{-- PLANTA DE AHORRO (RF-026) --}}
        <x-card titulo="Planta de ahorro">
          <x-slot:acciones>
            <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary>
              <div class="dashboard-info-panel">
                <p>{{ $planta->mensaje }}</p>
                <p class="dashboard-ayuda">Último aporte válido: {{ $fechaHoraVisible($planta->ultimo_aporte) }}</p>
                @if ($planta->proximo_cambio !== null)
                  <p class="dashboard-ayuda">Próximo cambio previsto: {{ $fechaHoraVisible($planta->proximo_cambio) }}. La página se actualizará al alcanzar el cambio si está visible y JavaScript está habilitado.</p>
                @endif
                @if (\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_METAS') && $planta->estado_planta !== 'sin_metas' && $planta->metas_activas > 0)
                  <p class="dashboard-ayuda">El enlace abre tus metas. No registra aportes automáticamente.</p>
                @endif
                <p><strong>¿Cómo se cuida la planta?</strong></p>
                <p>El estado se basa en el último aporte nuevo válido a una meta activa, según la información del servidor.</p>
                <ul class="dashboard-leyenda">
                  <li>Floreciendo: antes de 48 horas.</li>
                  <li>Marchitándose: desde 48 y antes de 72 horas.</li>
                  <li>Necesita agua: desde 72 horas.</li>
                </ul>
                <p>El ahorro inicial no reinicia el contador. Aporta solo si es adecuado para tus finanzas.</p>
              </div>
            </details>
          </x-slot:acciones>
          <div class="planta-card" data-estado-planta="{{ $planta->estado_planta }}" @if ($planta->espera_ms !== null) data-planta-espera-ms="{{ $planta->espera_ms }}" @endif>
            <div class="planta-emoji" aria-hidden="true">{{ $planta->emoji }}</div>
            <p class="dashboard-estado dashboard-chip planta-estado-{{ $planta->estado_planta }}">{{ $estadosPlanta[$planta->estado_planta] }}</p>
            @if (\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_METAS') && $planta->estado_planta === 'sin_metas')
              <a class="btn-primario" href="{{ route('metas.create') }}"><i class="fa-solid fa-seedling" aria-hidden="true"></i> Crea una meta</a>
            @elseif (\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_METAS') && $planta->metas_activas > 0)
              <a class="btn-primario" href="{{ route('metas.index') }}"><i class="fa-solid fa-droplet" aria-hidden="true"></i> Cuidar planta</a>
            @endif
          </div>
        </x-card>

        {{-- SEMÁFORO FINANCIERO (RF-025) --}}
        <x-card titulo="Semáforo financiero">
          <x-slot:acciones>
            <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary>
              <div class="dashboard-info-panel">
                <small>Referencia: {{ $periodoVisible($semaforo['inicio'], $semaforo['fin']) }}</small>
                <dl class="dashboard-datos-explicativos">
                  <dt>Meses de cobertura</dt><dd>{{ $semaforo['cobertura'] === null ? 'No determinado' : number_format($semaforo['cobertura'], 4, ',', '.') }}</dd>
                  <dt>Gasto mensual promedio</dt><dd>{{ $dinero($semaforo['promedio']) }}</dd>
                  <dt>Meses con gastos positivos</dt><dd>{{ $semaforo['meses_con_gastos'] }} de 3</dd>
                </dl>
                <p><strong>¿Cómo se calcula el semáforo?</strong></p>
                <dl class="dashboard-datos-explicativos">
                  <dt>Reserva utilizada</dt><dd>{{ $dinero($semaforo['reserva']) }}</dd>
                  <dt>Total de gastos de referencia</dt><dd>{{ $dinero($semaforo['total']) }}</dd>
                  @foreach ($semaforo['meses'] as $mes)
                    <dt>{{ $periodoVisible($mes['inicio'], $mes['fin']) }}</dt><dd>{{ $dinero($mes['gastos']) }}</dd>
                  @endforeach
                </dl>
                <p>Se requiere gasto positivo registrado en cada uno de los tres meses. La cobertura se presenta truncada a cuatro decimales.</p>
                <p>Compara el ahorro reservado en metas, incluidos los fondos retenidos en metas canceladas, con el gasto mensual promedio de los tres meses calendario completos anteriores.</p>
                <ul class="dashboard-leyenda">
                  <li><span class="semaforo-punto semaforo-verde" aria-hidden="true"></span> Verde: tres meses o más de cobertura.</li>
                  <li><span class="semaforo-punto semaforo-amarillo" aria-hidden="true"></span> Amarillo: desde uno y menos de tres meses.</li>
                  <li><span class="semaforo-punto semaforo-rojo" aria-hidden="true"></span> Rojo: menos de un mes.</li>
                  <li><span class="semaforo-punto semaforo-indeterminado" aria-hidden="true"></span> Indeterminado: información insuficiente.</li>
                </ul>
                <p>La reserva no equivale al saldo disponible.</p>
              </div>
            </details>
          </x-slot:acciones>
          <div class="dashboard-semaforo">
            <div class="semaforo-visual semaforo-visual-{{ $semaforo['color'] }}" aria-hidden="true">
              <span class="semaforo-luz semaforo-luz-rojo"></span>
              <span class="semaforo-luz semaforo-luz-amarillo"></span>
              <span class="semaforo-luz semaforo-luz-verde"></span>
            </div>
            <div>
              <p class="dashboard-estado dashboard-chip"><span class="semaforo-punto semaforo-{{ $semaforo['color'] }}" aria-hidden="true"></span> Estado: {{ $semaforo['color'] }}</p>
              <p class="dashboard-semaforo-mensaje">{{ $semaforo['mensaje'] }}</p>
            </div>
          </div>
        </x-card>
      </div>
    </div>

    <div class="dashboard-columna">
      <div class="dashboard-seccion dashboard-recomendaciones">
        <x-card titulo="Recomendaciones para ti">
          <x-slot:acciones>
            @if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_ANALISIS'))
              <a href="{{ route('analisis.index') }}">Ver análisis completo</a>
            @endif
            <details class="dashboard-info"><summary aria-label="Más información"><i class="fa-solid fa-circle-info" aria-hidden="true"></i></summary>
              <div class="dashboard-info-panel">
                <p class="dashboard-ayuda">Sugerencias basadas en tus registros financieros y en las reglas internas de Smart Ahorro.</p>
                <p class="dashboard-ayuda">Se muestran hasta tres recomendaciones.@if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_ANALISIS')) Consulta el análisis para verlas todas.@endif</p>
              </div>
            </details>
          </x-slot:acciones>
          @if ($analisis['estado'] !== 'CON_MOVIMIENTOS')
            <p class="dashboard-contexto" role="status"><strong>Información insuficiente:</strong> no se puede concluir que exista un excedente o déficit real sin registros de ambos tipos de movimiento.</p>
          @endif
          <div class="dashboard-recomendaciones-lista">
            @forelse (array_slice($recomendaciones, 0, 3) as $rec)
              <article class="dashboard-recomendacion-resumen dashboard-recomendacion-{{ strtolower($rec['prioridad']) }}">
                <i class="fa-solid {{ $rec['prioridad'] === 'ALTA' ? 'fa-triangle-exclamation' : ($rec['prioridad'] === 'MEDIA' ? 'fa-lightbulb' : 'fa-circle-info') }} recomendacion-icono" aria-hidden="true"></i>
                <div class="finanzas-encabezado"><h4>{{ $rec['titulo'] }}</h4><x-badge :tipo="$rec['prioridad'] === 'ALTA' ? 'variable' : ($rec['prioridad'] === 'MEDIA' ? 'progreso' : 'neutro')">Prioridad {{ $prioridades[$rec['prioridad']] }}</x-badge></div>
                <p>{{ $rec['accion'] }}</p>
                <details class="ahorro-detalle dashboard-explicacion">
                  <summary>¿Por qué esta recomendación?</summary>
                  <p>{{ $rec['explicacion'] }}</p>
                  @if ($rec['evidencias'])
                    <p><strong>Indicadores de respaldo</strong></p>
                    <ul>
                      @foreach ($rec['evidencias'] as $e)
                        <li>{{ ucfirst(preg_replace('/(?<=[a-z])(?=[A-Z])/', ' ', $e['indicador'])) }}: {{ $e['unidad'] === 'COP' ? $dinero($e['valor']) : number_format($e['valor'], $e['unidad'] === '%' ? 2 : 0, ',', '.').' '.$e['unidad'] }}</li>
                      @endforeach
                    </ul>
                  @endif
                </details>
              </article>
            @empty
              <p>No hay recomendaciones disponibles para el período consultado.</p>
            @endforelse
          </div>
          @if ($advertencias)
            <details class="ahorro-detalle dashboard-contexto-detalle">
              <summary>Contexto y limitaciones del análisis ({{ count($advertencias) }})</summary>
              <ul>
                @foreach ($advertencias as $aviso)<li>{{ $aviso }}</li>@endforeach
              </ul>
            </details>
          @endif
        </x-card>
      </div>
    </div>
  </div>

  {{-- ÚLTIMOS MOVIMIENTOS --}}
  <x-card titulo="Últimos movimientos">
    <x-slot:acciones>@if(\App\Support\NavegacionRbac::permite(request()->attributes->get('spring_identity'), 'FIN_HISTORIAL'))<a href="{{ route('historial.index') }}">Ver historial</a>@endif</x-slot:acciones>
    @if ($movimientos->isEmpty())
      <p style="color:var(--texto-secundario); margin:0;">Sin movimientos recientes.</p>
    @else
      <div class="tabla-desplazable" role="region" aria-label="Últimos movimientos" tabindex="0">
      <table class="tabla-lista">
        <thead>
          <tr>
            <th scope="col">Fecha</th>
            <th scope="col">Tipo</th>
            <th scope="col">Descripción</th>
            <th scope="col">Monto</th>
          </tr>
        </thead>
        <tbody>
          @foreach ($movimientos as $m)
            <tr>
              <td>{{ $fechaVisible($m['fecha']) }}<br /><small>{{ $m['hora'] === null ? 'Hora desconocida' : substr($m['hora'], 0, 5) }}</small></td>
              <td><x-badge :tipo="$m['tipo'] === 'Ingreso' ? 'cumplida' : 'variable'">{{ $m['tipo'] }}</x-badge></td>
              <td>{{ $m['descripcion'] ?: '—' }}</td>
              <td class="{{ $m['tipo'] === 'Ingreso' ? 'movimiento-ingreso' : 'movimiento-gasto' }}">
                {{ $m['tipo'] === 'Ingreso' ? '+' : '-' }} ${{ number_format($m['monto'], 2, ',', '.') }}
              </td>
            </tr>
          @endforeach
        </tbody>
      </table>
      </div>
    @endif
  </x-card>

<script src="{{ asset('js/dashboard-refresh.js') }}" defer></script>
@endsection
