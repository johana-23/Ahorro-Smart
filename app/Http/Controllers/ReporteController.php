<?php

namespace App\Http\Controllers;

use App\Services\Api\ReporteApiService;
use App\Services\Api\MovimientoApiException;
use Illuminate\Http\Request;

final class ReporteController extends Controller
{
    public function __construct(private readonly ReporteApiService $api) {}

    public function index(Request $request)
    {
        try {
            $hoy = now('America/Bogota')->toDateString();
            $consulta = $this->api->filtros($request, $hoy);
            $datos = $this->api->consultar($request, $consulta);
            $enlaces = array_replace($consulta,['inicio'=>$datos['resumen']['inicio'],'fin'=>$datos['resumen']['fin']]);
            return response()->view('reportes.index', compact('datos', 'hoy', 'enlaces'))->header('Cache-Control', 'no-store');
        } catch (MovimientoApiException $e) {
            if ($e->status === 401) {
                $request->session()->invalidate();
                $request->session()->regenerateToken();
                return redirect()->route('login')->withErrors(['email'=>$e->getMessage()])->header('Cache-Control', 'no-store');
            }
            return response()->view('reportes.error', ['mensaje'=>$e->getMessage()], $e->status)->header('Cache-Control', 'no-store');
        }
    }
}
