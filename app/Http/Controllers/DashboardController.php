<?php

namespace App\Http\Controllers;

use App\Models\MetaAhorro;
use App\Services\Api\SpringBootApiClient;
use Illuminate\Http\Request;
use Illuminate\Support\Fluent;
use Illuminate\Support\Facades\Log;
use RuntimeException;

class DashboardController extends Controller
{
    public function index(
        Request $request,
        SpringBootApiClient $apiClient
    ) {
        // Obtener el token JWT guardado durante el inicio de sesión.
        $token = $request->session()->get('spring_auth.access_token');

        if (!is_string($token) || trim($token) === '') {
            abort(401, 'No se encontró una sesión autenticada.');
        }

        // Consultar el Dashboard en Spring Boot.
        try {
            $response = $apiClient->get('/api/v1/dashboard', $token);
        } catch (RuntimeException $e) {
            Log::error('Error al consultar el Dashboard de Spring Boot.', [
                'error' => $e->getMessage(),
            ]);

            abort(502, 'No fue posible obtener la información del Dashboard.');
        }

        if ($response->status() === 401) {
            abort(401, 'La sesión no está autorizada para consultar el Dashboard.');
        }

        if (!$response->successful()) {
            Log::error('Spring Boot devolvió un error al consultar el Dashboard.', [
                'status' => $response->status(),
            ]);

            abort(502, 'La API no pudo obtener la información del Dashboard.');
        }

        $datos = $response->json();

        if (!is_array($datos)) {
            abort(502, 'La API devolvió una respuesta inválida.');
        }

        // Validar el nombre del usuario recibido desde Spring Boot.
        $nombreUsuario = $datos['nombreUsuario'] ?? null;

        if (!is_string($nombreUsuario) || trim($nombreUsuario) === '') {
            abort(502, 'La API no devolvió el nombre del usuario.');
        }

        // Adaptar el perfil al formato utilizado por Laravel.
        $perfilApi = $datos['perfil'] ?? [];

        if (!is_array($perfilApi)) {
            $perfilApi = [];
        }

        $perfil = new Fluent([
            'ingresos_aproximados' => $perfilApi['ingresosAproximados'] ?? 0,
            'gastos_mensuales' => $perfilApi['gastosMensuales'] ?? 0,
            'saldo_actual' => $perfilApi['saldoActual'] ?? 0,
        ]);

        // Adaptar el semáforo financiero.
        $semaforoApi = $datos['semaforo'] ?? [];

        if (!is_array($semaforoApi)) {
            $semaforoApi = [];
        }

        $semaforo = [
            'color' => $semaforoApi['color'] ?? 'gris',
            'mensaje' => $semaforoApi['mensaje'] ?? 'Sin información disponible.',
        ];

        // Adaptar la planta de ahorro.
        $plantaApi = $datos['planta'] ?? [];

        if (!is_array($plantaApi)) {
            $plantaApi = [];
        }

        $planta = new Fluent([
            'emoji' => $plantaApi['emoji'] ?? '🌱',
            'estado_planta' => $plantaApi['estadoPlanta'] ?? 'creciendo',
            'mensaje' => $plantaApi['mensaje'] ?? 'Sigue trabajando en tus ahorros.',
        ]);

        // Adaptar las metas recibidas desde Spring Boot.
        $metasApi = $datos['metas'] ?? [];

        if (!is_array($metasApi)) {
            $metasApi = [];
        }

        $metas = collect($metasApi)
            ->filter(fn ($meta) => is_array($meta))
            ->map(function ($meta) {
                $modelo = new MetaAhorro();

                $modelo->forceFill([
                    'idmeta_ahorro' => $meta['id'] ?? null,
                    'nombre_meta' => $meta['nombreMeta'] ?? '',
                    'monto_actual' => $meta['montoActual'] ?? 0,
                    'monto_objetivo' => $meta['montoObjetivo'] ?? 0,
                    'progreso' => $meta['progreso'] ?? 0,
                    'estado_meta' => $meta['estadoMeta'] ?? 'en_progreso',
                ]);

                // El objeto representa un registro existente recibido de la API.
                $modelo->exists = true;

                return $modelo;
            })
            ->values();

        // Adaptar los movimientos al formato esperado por Blade.
        $movimientosApi = $datos['movimientos'] ?? [];

        if (!is_array($movimientosApi)) {
            $movimientosApi = [];
        }

        $movimientos = collect($movimientosApi)
            ->filter(fn ($movimiento) => is_array($movimiento))
            ->map(fn ($movimiento) => [
                'tipo' => $movimiento['tipo'] ?? '',
                'descripcion' => $movimiento['descripcion'] ?? '',
                'monto' => $movimiento['monto'] ?? 0,
                'fecha' => $movimiento['fecha'] ?? null,
            ])
            ->values();

        // Entregar a Blade los datos con la estructura original.
        return view('dashboard.index', [
            'nombreUsuario' => $nombreUsuario,
            'perfil' => $perfil,
            'semaforo' => $semaforo,
            'planta' => $planta,
            'metas' => $metas,
            'movimientos' => $movimientos,
            'recomendacion' => $datos['recomendacion'] ?? 'No hay recomendaciones disponibles.',
            'notificacionesNuevas' => $datos['notificacionesNuevas'] ?? 0,
        ]);
    }
}
