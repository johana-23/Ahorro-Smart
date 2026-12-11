<?php

namespace App\Http\Controllers;

use App\Services\Api\SpringBootApiClient;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Log;
use Illuminate\Support\Facades\Validator;
use RuntimeException;

final class CuentaController extends Controller
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    public function edit(Request $request)
    {
        return $this->procesar($request);
    }

    public function update(Request $request)
    {
        // El correo, los roles y los permisos nunca forman parte del payload.
        $validator = Validator::make($request->only('nombre'), [
            'nombre' => ['required', 'string', 'min:4', 'max:100'],
        ], [], ['nombre' => 'nombre completo']);
        if ($validator->fails()) {
            return redirect()->route('cuenta.edit')->withErrors($validator)
                ->withInput(is_string($request->input('nombre')) ? $request->only('nombre') : [])
                ->header('Cache-Control', 'no-store');
        }
        return $this->procesar($request, ['nombre' => $validator->validated()['nombre']]);
    }

    private function procesar(Request $request, ?array $datos = null)
    {
        $token = $request->session()->get('spring_auth.access_token');
        $identidad = $request->attributes->get('spring_identity');
        if (!is_string($token) || $token === '' || !is_array($identidad)) return $this->sesionInvalida($request);
        try {
            $respuesta = $datos === null
                ? $this->api->get('/api/v1/cuenta/perfil', $token)
                : $this->api->patch('/api/v1/cuenta/perfil', $datos, $token);
        } catch (RuntimeException $e) {
            Log::warning('Cuenta: API no disponible', ['exception' => get_class($e)]);
            return $this->error(503, $datos === null ? 'El servicio de cuenta no está disponible.' : 'No fue posible confirmar el cambio. Consulta tu cuenta antes de reintentar.');
        }
        $status = $respuesta->status();
        if ($status === 401) return $this->sesionInvalida($request);
        if ($status === 403) return $this->error(403, 'No tienes autorización para acceder a esta cuenta.');
        if ($status === 429) return $this->error(429, 'Demasiadas solicitudes. Intenta más tarde.');
        if ($datos !== null && in_array($status, [400, 409, 422], true)) {
            return redirect()->route('cuenta.edit')->withInput($datos)
                ->withErrors(['cuenta' => 'No se pudo actualizar el nombre. Revisa los datos.'])->header('Cache-Control', 'no-store');
        }
        if ($status !== 200) return $this->error($status === 503 ? 503 : 502, 'No fue posible confirmar la operación. Consulta tu cuenta antes de reintentar.');
        $perfil = $respuesta->json();
        if (!is_array($perfil) || ($perfil['userId'] ?? null) !== $identidad['userId']
            || !is_string($perfil['nombre'] ?? null) || trim($perfil['nombre']) === ''
            || !is_string($perfil['email'] ?? null) || $perfil['email'] !== $identidad['email']) {
            return $this->error(502, 'La respuesta del servicio de cuenta no es válida.');
        }
        if ($datos !== null) {
            return redirect()->route('cuenta.edit')->with('status', 'Nombre actualizado correctamente.')->header('Cache-Control', 'no-store');
        }
        return response()->view('cuenta.edit', ['nombreUsuario' => $perfil['nombre'], 'emailUsuario' => $perfil['email'],
            'rolesCuenta' => $identidad['roles']])->header('Cache-Control', 'no-store');
    }

    private function sesionInvalida(Request $request)
    {
        $request->session()->invalidate();
        $request->session()->regenerateToken();
        return redirect()->route('login')->withErrors(['email' => 'Tu sesión expiró o no es válida.'])->header('Cache-Control', 'no-store');
    }

    private function error(int $status, string $mensaje)
    {
        return response()->view('cuenta.error', ['mensaje' => $mensaje], $status)->header('Cache-Control', 'no-store');
    }
}
