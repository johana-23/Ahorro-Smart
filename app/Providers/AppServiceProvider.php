<?php

namespace App\Providers;

use App\Services\Api\SpringBootApiClient;
use Illuminate\Support\Facades\Log;
use Illuminate\Support\Facades\View;
use Illuminate\Support\ServiceProvider;
use Illuminate\View\View as BladeView;
use RuntimeException;

class AppServiceProvider extends ServiceProvider
{
    /**
     * Register any application services.
     */
    public function register(): void
    {
        // Laravel 13 combina las conexiones/almacenes con los valores del framework.
        // Limitar explícitamente las colecciones después de esa combinación.
        $config = $this->app['config'];
        $config->set('database.default', 'disabled');
        $config->set('database.connections', []);
        $config->set('database.redis', []);
        // Impedir que la configuración combinada restaure el proveedor Eloquent
        // o el broker SQL de contraseñas. No autenticar localmente.
        $config->set('auth.defaults', ['guard' => 'web', 'passwords' => 'disabled']);
        $config->set('auth.guards', ['web' => ['driver' => 'presentation-only']]);
        $config->set('auth.providers', []);
        $config->set('auth.passwords', []);
        $this->app->make('auth')->viaRequest('presentation-only', static fn () => null);
        $config->set('cache.stores', array_intersect_key(
            $config->get('cache.stores', []), array_flip(['array', 'file'])
        ));
        $config->set('queue.connections', array_intersect_key(
            $config->get('queue.connections', []), array_flip(['sync'])
        ));
    }

    /**
     * Bootstrap any application services.
     */
    public function boot(): void
    {
        View::composer('layouts.app', function (BladeView $view): void {
            $request = request();
            $nombre = $view->getData()['nombreUsuario'] ?? null;
            // Conservar los nombres que ya proporcionan otros controladores.
            if ((is_string($nombre) && trim($nombre) !== '')
                || !$request->routeIs('metas.*', 'planes.*', 'notificaciones.*', 'analisis.*', 'historial.*', 'reportes.*')
                || !\App\Support\NavegacionRbac::permite($request->attributes->get('spring_identity'), 'FIN_PERFIL')
                || !$request->hasSession()) {
                return;
            }

            $usuarioId = $request->session()->get('spring_auth.user_id');
            $token = $request->session()->get('spring_auth.access_token');
            if (!is_int($usuarioId) || $usuarioId <= 0 || !is_string($token) || $token === '') {
                return;
            }

            try {
                $respuesta = app(SpringBootApiClient::class)->get('/api/v1/perfil', $token);
                if ($respuesta->status() !== 200) {
                    return;
                }
                $datos = $respuesta->json();
                if (is_array($datos) && ($datos['usuarioId'] ?? null) === $usuarioId
                    && is_string($datos['nombreUsuario'] ?? null)
                    && trim($datos['nombreUsuario']) !== '') {
                    $view->with('nombreUsuario', $datos['nombreUsuario']);
                }
            } catch (RuntimeException $e) {
                // El encabezado es auxiliar: un fallo de lectura no oculta la vista financiera.
                Log::warning('Encabezado compartido: no se pudo consultar el nombre', [
                    'exception' => get_class($e),
                ]);
            }
        });
    }
}
