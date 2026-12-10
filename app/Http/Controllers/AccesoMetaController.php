<?php

namespace App\Http\Controllers;

use Illuminate\Http\Request;

/** Entrada de navegación: no consulta datos ni sustituye las autorizaciones de destino. */
final class AccesoMetaController extends Controller
{
    public function index(Request $request, string $modulo)
    {
        $opciones = [
            'planes' => ['titulo' => 'Planes de ahorro', 'destino' => 'metas.planes.index'],
            'aportes' => ['titulo' => 'Aportes de ahorro', 'destino' => 'metas.aportes.index'],
            'simulaciones' => ['titulo' => 'Simulaciones de ahorro', 'destino' => 'metas.simulacion.index'],
        ];
        abort_unless(isset($opciones[$modulo]), 404);
        $opcion = $opciones[$modulo];
        $error = null;
        if ($request->query->has('meta')) {
            $valor = $request->query('meta');
            if (is_string($valor) && preg_match('/\A[1-9][0-9]{0,9}\z/', $valor)
                && (int) $valor <= 2147483647) {
                return redirect()->route($opcion['destino'], ['id' => (int) $valor])
                    ->header('Cache-Control', 'no-store');
            }
            $error = 'Introduce un identificador de meta válido (entero positivo).';
        }
        return response()->view('metas.acceso.index', [
            'titulo' => $opcion['titulo'], 'modulo' => $modulo, 'errorMeta' => $error,
        ], $error === null ? 200 : 400)->header('Cache-Control', 'no-store');
    }
}
