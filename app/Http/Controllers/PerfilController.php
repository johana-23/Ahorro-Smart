<?php

namespace App\Http\Controllers;

use App\Http\Requests\PerfilRequest;
use App\Services\Api\SpringBootApiClient;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Log;
use Illuminate\Support\Fluent;
use RuntimeException;

class PerfilController extends Controller
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    public function edit(Request $request)
    {
        return $this->procesar($request);
    }

    public function update(PerfilRequest $request)
    {
        $datos = $request->validated();
        $payload = [
            'nombre' => $datos['nombre'],
            'ingresosAproximados' => (string) $datos['ingresos_aproximados'],
            'gastosMensuales' => (string) $datos['gastos_mensuales'],
        ];
        if (isset($datos['compromisos_mensuales'])) {
            $payload['compromisosMensuales'] = (string) $datos['compromisos_mensuales'];
        }
        return $this->procesar($request, $payload);
    }

    private function procesar(Request $request, ?array $datos = null)
    {
        $token = $request->session()->get('spring_auth.access_token');
        if (!is_string($token) || $token === '') return $this->sesionInvalida($request);
        try {
            $respuesta = $datos === null
                ? $this->api->get('/api/v1/perfil', $token)
                : $this->api->post('/api/v1/perfil', $datos, $token);
        } catch (RuntimeException $e) {
            Log::warning('Perfil: API no disponible', ['exception' => get_class($e)]);
            return $this->error(503, $datos === null ? 'El servicio de Perfil no está disponible.' : 'No fue posible confirmar si los cambios se guardaron. Consulta tu perfil antes de reintentar.');
        }
        $status = $respuesta->status();
        if ($status === 401) return $this->sesionInvalida($request);
        if ($status === 403) return $this->error(403, 'No tienes permiso para acceder a este perfil.');
        if ($status === 429) return $this->error(429, 'Demasiadas solicitudes. Intenta más tarde.');
        if ($datos !== null && in_array($status, [400, 409, 422], true)) {
            return redirect()->route('perfil.edit')->withInput($request->only('nombre', 'ingresos_aproximados', 'gastos_mensuales', 'compromisos_mensuales'))
                ->withErrors(['perfil' => 'No se pudieron guardar los cambios. Revisa los datos e intenta nuevamente.'])->header('Cache-Control', 'no-store');
        }
        if ($status !== 200) {
            Log::warning('Perfil: respuesta inesperada', ['status' => $status]);
            return $this->error(502, $datos === null ? 'No fue posible consultar el perfil.' : 'No fue posible confirmar los cambios. Consulta tu perfil antes de reintentar.');
        }
        try {
            $vista = $this->adaptar($respuesta->json(), $request->session()->get('spring_auth.user_id'));
        } catch (RuntimeException $e) {
            Log::warning('Perfil: contrato de respuesta inválido');
            return $this->error(502, 'La respuesta del servicio de Perfil no es válida. Consulta tu perfil antes de reintentar.');
        }
        if ($datos !== null) {
            return redirect()->route('perfil.edit')->with('status', 'Perfil actualizado correctamente.')->header('Cache-Control', 'no-store');
        }
        return response()->view('perfil.edit', $vista)->header('Cache-Control', 'no-store');
    }

    private function adaptar(mixed $data, mixed $usuarioId): array
    {
        if (!is_array($data) || !is_int($usuarioId) || ($data['usuarioId'] ?? null) !== $usuarioId
            || !is_string($data['nombreUsuario'] ?? null) || trim($data['nombreUsuario']) === ''
            || !is_string($data['email'] ?? null) || trim($data['email']) === '') {
            throw new RuntimeException('Identidad inválida');
        }
        $ingresos = $this->numero($data, 'ingresosAproximados');
        $gastos = $this->numero($data, 'gastosMensuales');
        $bolsillo = $this->numero($data, 'dineroBolsilloEstimado');
        $saldo = $this->numero($data, 'saldoActual');
        $compromisos = $this->numero($data, 'compromisosMensuales');
        $estimacion = $data['capacidadAhorro'] ?? null;
        if (!is_array($estimacion)) throw new RuntimeException('Estimación ausente');
        $capacidad = $this->numero($estimacion, 'capacidadMensual');
        $estado = $estimacion['estado'] ?? null;
        // Validar la coherencia del contrato sin recalcular la fórmula financiera en PHP.
        $incompleta = $ingresos === null || $gastos === null || $compromisos === null;
        if (($compromisos !== null && ($compromisos < 0 || $compromisos > 9999999999.99))
            || ($ingresos === null && $compromisos !== null)
            || !match ($estado) {
                'INCOMPLETA' => $incompleta && $capacidad === null,
                'POSITIVA' => !$incompleta && $capacidad !== null && $capacidad > 0,
                'CERO' => !$incompleta && $capacidad !== null && $capacidad == 0,
                'NEGATIVA' => !$incompleta && $capacidad !== null && $capacidad < 0,
                default => false,
            }) throw new RuntimeException('Capacidad de ahorro inválida');
        if (($ingresos === null) !== ($gastos === null) || ($ingresos === null) !== ($bolsillo === null)
            || ($ingresos !== null && ($ingresos < 0 || $gastos < 0))) throw new RuntimeException('Estimaciones inválidas');
        if (!array_key_exists('fechaReferencia', $data)) throw new RuntimeException('Fecha ausente');
        $fecha = $data['fechaReferencia'];
        if ($fecha !== null && (!is_string($fecha) || !preg_match('/\A(\d{4})-(\d{2})-(\d{2})\z/', $fecha, $m)
            || !checkdate((int)$m[2], (int)$m[3], (int)$m[1]))) throw new RuntimeException('Fecha inválida');
        if ($saldo !== null && $fecha === null) throw new RuntimeException('Saldo sin referencia');
        return [
            'nombreUsuario' => $data['nombreUsuario'],
            'emailUsuario' => $data['email'],
            'perfil' => new Fluent([
                'ingresos_aproximados' => $ingresos, 'gastos_mensuales' => $gastos,
                'dinero_bolsillo_estimado' => $bolsillo, 'saldo_actual' => $saldo, 'fecha_referencia' => $fecha,
                'compromisos_mensuales' => $compromisos, 'capacidad_mensual' => $capacidad,
                'estado_capacidad' => $estado,
            ]),
        ];
    }

    private function numero(array $data, string $campo): int|float|string|null
    {
        if (!array_key_exists($campo, $data)) throw new RuntimeException('Importe ausente');
        $valor = $data[$campo];
        if ($valor !== null && (!is_numeric($valor) || !is_finite((float)$valor))) throw new RuntimeException('Importe inválido');
        return $valor;
    }

    private function sesionInvalida(Request $request)
    {
        $request->session()->invalidate();
        $request->session()->regenerateToken();
        return redirect()->route('login')->withErrors(['email' => 'Tu sesión expiró o no es válida.'])->header('Cache-Control', 'no-store');
    }

    private function error(int $status, string $mensaje)
    {
        return response()->view('perfil.error', ['mensaje' => $mensaje], $status)->header('Cache-Control', 'no-store');
    }
}
