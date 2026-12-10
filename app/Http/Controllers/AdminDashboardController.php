<?php

namespace App\Http\Controllers;

use App\Services\Api\SpringBootApiClient;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Log;
use RuntimeException;

final class AdminDashboardController extends Controller
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    public function index(Request $request)
    {
        $token = $request->session()->get('spring_auth.access_token');
        if (!is_string($token) || $token === '') {
            return $this->sesionInvalida($request);
        }

        try {
            $respuesta = $this->api->get('/api/v1/admin/estadisticas', $token);
        } catch (RuntimeException $e) {
            Log::warning('Estadísticas administrativas: API no disponible', ['exception' => get_class($e)]);
            return $this->mostrar(null, 503, 'El servicio de estadísticas no está disponible. Intenta más tarde.');
        }

        $status = $respuesta->status();
        if ($status === 401) return $this->sesionInvalida($request);
        if ($status === 403) return $this->mostrar(null, 403, 'No tienes autorización para consultar las estadísticas.');
        if ($status === 429) return $this->mostrar(null, 429, 'Demasiadas solicitudes. Intenta más tarde.');
        if ($status === 503) return $this->mostrar(null, 503, 'El servicio de estadísticas no está disponible. Intenta más tarde.');
        if ($status !== 200) return $this->mostrar(null, 502, 'No fue posible consultar las estadísticas.');

        $datos = $respuesta->json();
        $estadisticas = [];
        foreach (['usuarios', 'roles'] as $grupo) {
            foreach (['Total', 'Activos', 'Inactivos'] as $tipo) {
                $clave = $grupo.$tipo;
                $valor = is_array($datos) ? ($datos[$clave] ?? null) : null;
                if (!is_int($valor) || $valor < 0) {
                    return $this->mostrar(null, 502, 'La respuesta de estadísticas no es válida.');
                }
                $estadisticas[$clave] = $valor;
            }
            // Restar evita desbordamiento al sumar contadores de tipo long.
            if ($estadisticas[$grupo.'Activos'] > $estadisticas[$grupo.'Total']
                || $estadisticas[$grupo.'Total'] - $estadisticas[$grupo.'Activos'] !== $estadisticas[$grupo.'Inactivos']) {
                return $this->mostrar(null, 502, 'La respuesta de estadísticas no es válida.');
            }
        }

        return $this->mostrar($estadisticas, 200);
    }

    private function mostrar(?array $estadisticas, int $status, ?string $mensaje = null)
    {
        return response()->view('admin.index', compact('estadisticas', 'mensaje'), $status)
            ->header('Cache-Control', 'no-store');
    }

    private function sesionInvalida(Request $request)
    {
        $request->session()->invalidate();
        $request->session()->regenerateToken();
        return redirect()->route('login')->withErrors(['email' => 'Tu sesión expiró o no es válida.'])
            ->header('Cache-Control', 'no-store');
    }
}
