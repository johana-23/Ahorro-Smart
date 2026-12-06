<?php

namespace App\Providers;

use App\Models\Notificacion;
use Illuminate\Support\Facades\Auth;
use Illuminate\Support\Facades\View;
use Illuminate\Support\ServiceProvider;

class AppServiceProvider extends ServiceProvider
{
    public function register(): void
    {
        //
    }

    public function boot(): void
    {
        View::composer('layouts.app', function ($view) {
            $data = $view->getData();
            $user = Auth::user();

            if (!isset($data['nombreUsuario']) && $user) {
                $view->with('nombreUsuario', $user->name ?? $user->email ?? 'Usuario');
            }

            if (!isset($data['notificacionesNuevas']) && $user) {
                $pendientes = Notificacion::where('usuario_idusuario', $user->id)
                    ->where('estado', '!=', 'leida')
                    ->count();
                $view->with('notificacionesNuevas', $pendientes);
            }
        });
    }
}