<?php

namespace App\Http\Controllers;

use App\Services\Api\HistorialApiService;
use App\Services\Api\MovimientoApiException;
use App\Services\Api\MovimientoApiService;
use Illuminate\Http\Request;

final class HistorialController extends Controller
{
    public function __construct(private readonly HistorialApiService $api,
        private readonly MovimientoApiService $movimientos) {}

    public function index(Request $request)
    {
        try {
            $hoy = now('America/Bogota')->toDateString();
            $consulta = $this->api->filtros($request, $hoy);
            $datos = $this->api->consultar($request, $consulta);
            $categorias = isset($datos['opciones']) ? $datos['opciones']['categorias'] : ($request->attributes->get('spring_identity') && !\App\Support\NavegacionRbac::permite($request->attributes->get('spring_identity'),'FIN_GASTOS') ? [] : $this->movimientos->categorias($request));
            $tipos = HistorialApiService::TIPOS;
            // Los enlaces conservan el intervalo efectivo, aun si se usó el mes por defecto.
            $enlaces = array_replace($consulta, ['inicio'=>$datos['inicio'], 'fin'=>$datos['fin']]);
            unset($enlaces['pagina']);
            return response()->view('historial.index', compact('datos', 'categorias', 'tipos', 'hoy', 'enlaces'))
                ->header('Cache-Control', 'no-store');
        } catch (MovimientoApiException $e) {
            if ($e->status === 401) {
                $request->session()->invalidate();
                $request->session()->regenerateToken();
                return redirect()->route('login')->withErrors(['email'=>'Tu sesión no es válida.'])->header('Cache-Control', 'no-store');
            }
            return response()->view('historial.error', ['mensaje'=>$e->getMessage()], $e->status)->header('Cache-Control', 'no-store');
        }
    }
}
