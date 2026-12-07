<?php

namespace App\Http\Controllers;

use App\Services\Api\AnalisisFinancieroApiService;
use App\Services\Api\MovimientoApiException;
use Illuminate\Http\Request;

final class AnalisisFinancieroController extends Controller
{
    public function __construct(private readonly AnalisisFinancieroApiService $api) {}

    public function index(Request $request)
    {
        try {
            $inicio = $request->query('inicio');
            $fin = $request->query('fin');
            $hoy = now('America/Bogota')->toDateString();
            if ($inicio !== null || $fin !== null) {
                if (!AnalisisFinancieroApiService::fechaValida($inicio)
                    || !AnalisisFinancieroApiService::fechaValida($fin)
                    || $inicio > $fin || $fin > $hoy) {
                    throw new MovimientoApiException(400, 'BAD_REQUEST', 'Indica ambas fechas válidas, en orden y sin fechas futuras.');
                }
            }
            $datos = $this->api->consultar($request, $inicio, $fin);
            return response()->view('analisis.index', compact('datos', 'hoy'))->header('Cache-Control', 'no-store');
        } catch (MovimientoApiException $e) {
            if ($e->status === 401) {
                $request->session()->invalidate();
                $request->session()->regenerateToken();
                return redirect()->route('login')->withErrors(['email'=>$e->getMessage()])->header('Cache-Control', 'no-store');
            }
            return response()->view('analisis.error', ['mensaje'=>$e->getMessage()], $e->status)->header('Cache-Control', 'no-store');
        }
    }
}
