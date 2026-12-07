<?php

namespace App\Http\Controllers;

use App\Services\Api\SpringBootApiClient;
use Illuminate\Http\Request;
use Illuminate\Support\Fluent;
use Illuminate\Support\Facades\Log;
use RuntimeException;

class DashboardController extends Controller
{
    public function index(Request $request, SpringBootApiClient $apiClient)
    {
        $token = $request->session()->get('spring_auth.access_token');
        if (!is_string($token) || $token === '') {
            return $this->invalidSession($request);
        }
        try {
            $response = $apiClient->get('/api/v1/dashboard', $token);
        } catch (RuntimeException $e) {
            Log::warning('Dashboard: API no disponible', ['exception' => get_class($e)]);
            return $this->error(503, 'El servicio financiero no está disponible. Intenta nuevamente.');
        }
        if ($response->status() === 401) {
            return $this->invalidSession($request);
        }
        if ($response->status() === 403) {
            return $this->error(403, 'No tienes permiso para consultar el Dashboard.');
        }
        if ($response->status() === 429) {
            return $this->error(429, 'Demasiadas solicitudes. Intenta más tarde.');
        }
        if ($response->status() !== 200) {
            Log::warning('Dashboard: respuesta HTTP inesperada', ['status' => $response->status()]);
            return $this->error(502, 'No fue posible obtener la información financiera.');
        }
        try {
            $data = $this->adaptar($response->json(), $request->session()->get('spring_auth.user_id'));
        } catch (RuntimeException $e) {
            Log::warning('Dashboard: contrato de respuesta inválido');
            return $this->error(502, 'La información financiera recibida no es válida.');
        }
        return response()->view('dashboard.index', $data)->header('Cache-Control', 'no-store');
    }

    private function invalidSession(Request $request)
    {
        $request->session()->invalidate();
        $request->session()->regenerateToken();
        return redirect()->route('login')->withErrors(['email' => 'Tu sesión expiró o no es válida.'])->header('Cache-Control', 'no-store');
    }

    private function error(int $status, string $mensaje)
    {
        return response()->view('dashboard.error', ['mensaje' => $mensaje], $status)->header('Cache-Control', 'no-store');
    }

    /** Adaptación de presentación: no se utilizan modelos Eloquent ni cálculos financieros. */
    private function adaptar(mixed $data, mixed $usuarioId): array
    {
        if (!is_array($data))
            throw new RuntimeException('Contrato inválido');
        $perfil = $this->objeto($data, 'perfil');
        $semaforo = $this->objeto($data, 'semaforo');
        $planta = $this->objeto($data, 'planta');
        $analisis = $this->objeto($data, 'resumenMensual');
        $contexto = $this->objeto($analisis, 'contextoActual');
        $capacidad = $this->objeto($contexto, 'capacidadAhorro');
        $recomendaciones = $this->objeto($data, 'recomendaciones');
        if (!is_int($usuarioId) || $usuarioId <= 0 || ($analisis['usuarioId'] ?? null) !== $usuarioId
            || ($analisis['moneda'] ?? null) !== 'COP' || ($analisis['zonaHoraria'] ?? null) !== 'America/Bogota'
            || ($planta['zonaHoraria'] ?? null) !== 'America/Bogota'
            || ($recomendaciones['fuente'] ?? null) !== 'REGLAS_INTERNAS'
            || ($recomendaciones['moneda'] ?? null) !== 'COP') {
            throw new RuntimeException('Contexto inválido');
        }
        $corte = $this->fechaHora($analisis, 'cortePeriodo');
        $inicio = $this->fecha($analisis, 'inicio');
        $fin = $this->fecha($analisis, 'fin');
        if ($inicio > $fin || !is_bool($analisis['incluyeDiaEnCurso'] ?? null)
            || $this->fecha($recomendaciones, 'inicio') !== $inicio
            || $this->fecha($recomendaciones, 'fin') !== $fin
            || $this->fechaHora($recomendaciones, 'cortePeriodo') !== $corte
            || $this->fechaHora($planta, 'consultadoEn') !== $this->fechaHora($contexto, 'consultadoEn')) {
            throw new RuntimeException('Período inválido');
        }
        $estadoDatos = $this->texto($analisis, 'estadoDatos');
        $estadoCapacidad = $this->texto($capacidad, 'estado');
        $montoCapacidad = $this->numero($capacidad, 'capacidadMensual', true);
        if (!in_array($estadoDatos, ['SIN_MOVIMIENTOS', 'SOLO_INGRESOS', 'SOLO_GASTOS', 'CON_MOVIMIENTOS'], true)
            || !in_array($estadoCapacidad, ['INCOMPLETA', 'POSITIVA', 'CERO', 'NEGATIVA'], true)
            || (($estadoCapacidad === 'INCOMPLETA') !== ($montoCapacidad === null))) {
            throw new RuntimeException('Estado de indicadores inválido');
        }
        $color = $this->texto($semaforo, 'color');
        $estado = $this->texto($planta, 'estadoPlanta');
        if (
            !in_array($color, ['verde', 'amarillo', 'rojo', 'indeterminado'], true) ||
            !in_array($estado, ['sin_metas', 'sin_aportes', 'floreciendo', 'marchitandose', 'necesita_agua'], true)
        ) {
            throw new RuntimeException('Estado inválido');
        }
        $meses = $this->lista($semaforo, 'mesesReferencia');
        if (count($meses) !== 3) throw new RuntimeException('Meses de referencia inválidos');
        $meses = array_map(function ($mes) {
            if (!is_array($mes)) throw new RuntimeException('Mes inválido');
            return ['inicio' => $this->fecha($mes, 'inicio'), 'fin' => $this->fecha($mes, 'fin'),
                'gastos' => $this->numero($mes, 'gastos')];
        }, $meses);
        $mesesConGastos = $this->entero($semaforo, 'mesesConGastos', 3);
        $cobertura = $this->numero($semaforo, 'mesesCubiertos', true);
        $promedio = $this->numero($semaforo, 'gastoMensualPromedio', true);
        if (($color === 'indeterminado') !== ($cobertura === null)
            || ($cobertura === null) !== ($promedio === null)) {
            throw new RuntimeException('Cobertura inválida');
        }
        $ultimo = $this->fechaHora($planta, 'ultimoAporteValido', true);
        $proximo = $this->fechaHora($planta, 'proximoCambioEn', true);
        $espera = $this->entero($planta, 'milisegundosHastaProximoCambio', 172800000, true);
        $metasActivas = $this->entero($planta, 'metasActivas');
        if (($proximo === null) !== ($espera === null) || ($espera !== null && $espera < 1)
            || in_array($estado, ['floreciendo', 'marchitandose'], true) !== ($proximo !== null)
            || in_array($estado, ['sin_metas', 'sin_aportes'], true) !== ($ultimo === null)
            || ($estado === 'sin_metas') !== ($metasActivas === 0)) {
            throw new RuntimeException('Datos temporales inválidos');
        }
        $advertencias = $this->lista($recomendaciones, 'advertencias');
        foreach ($advertencias as $aviso) {
            if (!is_string($aviso) || trim($aviso) === '') throw new RuntimeException('Advertencia inválida');
        }
        $items = array_map(function ($rec) {
            if (!is_array($rec)) throw new RuntimeException('Recomendación inválida');
            $prioridad = $this->texto($rec, 'prioridad');
            if (!in_array($prioridad, ['ALTA', 'MEDIA', 'INFORMATIVA'], true)) throw new RuntimeException('Prioridad inválida');
            $evidencias = array_map(function ($e) {
                if (!is_array($e)) throw new RuntimeException('Evidencia inválida');
                return ['indicador' => $this->texto($e, 'indicador'), 'valor' => $this->numero($e, 'valor'), 'unidad' => $this->texto($e, 'unidad')];
            }, $this->lista($rec, 'evidencias'));
            return ['codigo' => $this->texto($rec, 'codigo'), 'prioridad' => $prioridad,
                'titulo' => $this->texto($rec, 'titulo'), 'accion' => $this->texto($rec, 'accion'),
                'explicacion' => $this->texto($rec, 'explicacion'), 'evidencias' => $evidencias];
        }, $this->lista($recomendaciones, 'recomendaciones'));
        $metas = collect($this->lista($data, 'metas'))->map(function ($meta) {
            if (!is_array($meta) || ($meta['estadoMeta'] ?? null) !== 'en_progreso')
                throw new RuntimeException('Meta inválida');
            return new Fluent([
                'nombre_meta' => $this->texto($meta, 'nombreMeta'),
                'monto_actual' => $this->numero($meta, 'montoActual'),
                'monto_objetivo' => $this->numero($meta, 'montoObjetivo'),
                'progreso' => $this->numero($meta, 'progreso'),
            ]);
        });
        $movimientos = collect($this->lista($data, 'movimientos'))->map(function ($m) {
            if (!is_array($m) || !in_array($m['tipo'] ?? null, ['Ingreso', 'Gasto'], true))
                throw new RuntimeException('Movimiento inválido');
            if (isset($m['descripcion']) && !is_string($m['descripcion']))
                throw new RuntimeException('Descripción inválida');
            $hora = $m['hora'] ?? null;
            if ($hora !== null && (!is_string($hora) || !preg_match('/\A(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,6})?)?\z/', $hora)))
                throw new RuntimeException('Hora inválida');
            return ['tipo' => $m['tipo'], 'descripcion' => $m['descripcion'] ?? '', 'monto' => $this->numero($m, 'monto'), 'fecha' => $this->fecha($m, 'fecha'), 'hora' => $hora];
        });
        $notificaciones = $data['notificacionesNuevas'] ?? null;
        if (!is_int($notificaciones) || $notificaciones < 0)
            throw new RuntimeException('Notificaciones inválidas');
        return [
            'nombreUsuario' => $this->texto($data, 'nombreUsuario'),
            'perfil' => new Fluent([
                'saldo_actual' => $this->numero($contexto, 'saldoDisponible', true),
                'fecha_referencia' => $this->fecha($contexto, 'fechaReferenciaSaldo', true),
                'ahorro_reservado' => $this->numero($perfil, 'ahorroReservado'),
            ]),
            'capacidad' => ['estado' => $estadoCapacidad, 'monto' => $montoCapacidad],
            'semaforo' => ['color' => $color, 'mensaje' => $this->texto($semaforo, 'mensaje'),
                'inicio' => $this->fecha($semaforo, 'inicio'), 'fin' => $this->fecha($semaforo, 'fin'),
                'reserva' => $this->numero($semaforo, 'reserva'), 'total' => $this->numero($semaforo, 'gastoTotalReferencia'),
                'promedio' => $promedio, 'cobertura' => $cobertura, 'meses_con_gastos' => $mesesConGastos, 'meses' => $meses],
            'planta' => new Fluent(['emoji' => $this->texto($planta, 'emoji'), 'estado_planta' => $estado,
                'mensaje' => $this->texto($planta, 'mensaje'), 'ultimo_aporte' => $ultimo, 'proximo_cambio' => $proximo,
                'espera_ms' => $espera, 'consultado_en' => $this->fechaHora($planta, 'consultadoEn'), 'metas_activas' => $metasActivas]),
            'analisis' => ['inicio' => $inicio, 'fin' => $fin, 'corte' => $corte, 'dia_en_curso' => $analisis['incluyeDiaEnCurso'],
                'estado' => $estadoDatos, 'ingresos' => $this->numero($analisis, 'ingresos'),
                'gastos' => $this->numero($analisis, 'gastos'), 'balance' => $this->numero($analisis, 'balance'),
                'cantidad_ingresos' => $this->entero($analisis, 'cantidadIngresos'), 'cantidad_gastos' => $this->entero($analisis, 'cantidadGastos')],
            'metas' => $metas,
            'movimientos' => $movimientos,
            'recomendaciones' => $items,
            'advertencias' => $advertencias,
            'notificacionesNuevas' => $notificaciones,
        ];
    }
    private function objeto(array $a, string $k): array
    {
        if (!isset($a[$k]) || !is_array($a[$k]))
            throw new RuntimeException('Objeto inválido');
        return $a[$k];
    }
    private function lista(array $a, string $k): array
    {
        $v = $this->objeto($a, $k);
        if (!array_is_list($v))
            throw new RuntimeException('Lista inválida');
        return $v;
    }
    private function texto(array $a, string $k): string
    {
        if (!is_string($a[$k] ?? null) || trim($a[$k]) === '')
            throw new RuntimeException('Texto inválido');
        return $a[$k];
    }
    private function numero(array $a, string $k, bool $nullable = false): int|float|string|null
    {
        if (!array_key_exists($k, $a))
            throw new RuntimeException('Importe ausente');
        $v = $a[$k];
        if ($nullable && $v === null)
            return null;
        if (!is_numeric($v) || !is_finite((float) $v))
            throw new RuntimeException('Importe inválido');
        return $v;
    }
    private function entero(array $a, string $k, int $max = PHP_INT_MAX, bool $nullable = false): ?int
    {
        if ($nullable && array_key_exists($k, $a) && $a[$k] === null) return null;
        $v = $a[$k] ?? null;
        if (!is_int($v) || $v < 0 || $v > $max) throw new RuntimeException('Entero inválido');
        return $v;
    }
    private function fechaHora(array $a, string $k, bool $nullable = false): ?string
    {
        if ($nullable && array_key_exists($k, $a) && $a[$k] === null) return null;
        $v = $this->texto($a, $k);
        if (!preg_match('/\A(\d{4}-\d{2}-\d{2})T(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,6})?)?\z/', $v, $m)) {
            throw new RuntimeException('Fecha y hora inválidas');
        }
        $this->fecha(['fecha' => $m[1]], 'fecha');
        return $v;
    }
    private function fecha(array $a, string $k, bool $nullable = false): ?string
    {
        if ($nullable && array_key_exists($k, $a) && $a[$k] === null)
            return null;
        $v = $this->texto($a, $k);
        if (!preg_match('/\A(\d{4})-(\d{2})-(\d{2})\z/', $v, $m) || !checkdate((int) $m[2], (int) $m[3], (int) $m[1]))
            throw new RuntimeException('Fecha inválida');
        return $v;
    }
}
