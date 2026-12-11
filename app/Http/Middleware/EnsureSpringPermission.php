<?php

namespace App\Http\Middleware;

use App\Support\NavegacionRbac;
use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

final class EnsureSpringPermission
{
    public function handle(Request $request, Closure $next, string ...$permisos): Response
    {
        // La pestaña autorizada se resuelve igual que en el controlador.
        $permisos = array_map(static fn (string $p) => $p === 'MOVIMIENTO_TAB'
            ? (NavegacionRbac::pestanaMovimientos($request->attributes->get('spring_identity'), $request->query('tab')) === 'gastos'
                ? 'FIN_GASTOS' : 'FIN_INGRESOS') : $p, $permisos);
        if (!$permisos || !NavegacionRbac::permite($request->attributes->get('spring_identity'), ...$permisos)) {
            return ($request->expectsJson()
                ? response()->json(['message' => 'No tienes autorización para acceder a este recurso.'], 403)
                : response()->view('errors.403', [], 403))->header('Cache-Control', 'no-store');
        }
        return $next($request);
    }
}
