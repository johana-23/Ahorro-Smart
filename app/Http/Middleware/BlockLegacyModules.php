<?php

namespace App\Http\Middleware;

use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

final class BlockLegacyModules
{
    public function handle(Request $request, Closure $next): Response
    {
        return response('La eliminación física de metas no está disponible. Utiliza la cancelación de metas.', 503);
    }
}
