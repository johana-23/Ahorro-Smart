<?php

namespace App\Http\Controllers;

use App\Services\Api\MetaAhorroApiService;
use App\Support\NavegacionRbac;
use App\Services\Api\MovimientoApiException;
use App\Services\Api\SimulacionAhorroApiService;
use Illuminate\Http\Request;
use Illuminate\Validation\ValidationException;

class SimulacionAhorroController extends Controller
{
    public function __construct(private readonly SimulacionAhorroApiService $api, private readonly MetaAhorroApiService $metas) {}

    public function index(Request $r, int $id) { return $this->mostrar($r, $id, null); }

    public function simular(Request $r, int $id)
    {
        $d = $r->validate([
            'escenarios' => ['required','array','list','min:1','max:3'],
            'escenarios.*' => ['required','array:montoObjetivo,plazoMeses,frecuencia,montoAporte'],
            'escenarios.*.montoObjetivo' => ['nullable','string','regex:/\A[0-9]{1,10}(\.[0-9]{1,2})?\z/','numeric','gt:0'],
            'escenarios.*.plazoMeses' => ['nullable','integer','min:1','max:120'],
            'escenarios.*.frecuencia' => ['required','in:semanal,quincenal,mensual'],
            'escenarios.*.montoAporte' => ['nullable','string','regex:/\A[0-9]{1,10}(\.[0-9]{1,2})?\z/'],
        ]);
        $escenarios = [];
        foreach ($d['escenarios'] as $e) {
            if (($e['montoAporte'] ?? null) === null) {
                if (($e['montoObjetivo'] ?? null) !== null || ($e['plazoMeses'] ?? null) !== null) {
                    throw ValidationException::withMessages(['escenarios'=>'Indica el aporte de cada alternativa que desees evaluar (puede ser cero).']);
                }
                continue;
            }
            $escenarios[] = ['montoObjetivo'=>$e['montoObjetivo'] ?? null,
                'plazoMeses'=>isset($e['plazoMeses']) ? (int)$e['plazoMeses'] : null,
                'frecuencia'=>$e['frecuencia'], 'montoAporte'=>$e['montoAporte']];
        }
        if ($escenarios === []) throw ValidationException::withMessages(['escenarios'=>'Indica al menos un aporte periódico para comparar.']);
        return $this->mostrar($r, $id, $escenarios);
    }

    private function mostrar(Request $r, int $id, ?array $escenarios)
    {
        try {
            $meta = NavegacionRbac::permite($r->attributes->get('spring_identity'), 'FIN_METAS')
                ? $this->metas->consultar($r, $id) : ['id'=>$id, 'nombreMeta'=>'Meta #'.$id];
            $datos = $this->api->consultar($r, $id, $escenarios);
            return response()->view('metas.simulacion.index', ['meta'=>$meta, 'datos'=>$datos, 'escenarios'=>$escenarios ?? []])->header('Cache-Control','no-store');
        } catch (MovimientoApiException $e) {
            if ($e->status === 401) {
                $r->session()->invalidate(); $r->session()->regenerateToken();
                return redirect()->route('login')->withErrors(['email'=>$e->getMessage()])->header('Cache-Control','no-store');
            }
            if ($escenarios !== null && $e->status === 400) {
                return redirect()->route('metas.simulacion.index', $id)->withErrors(['escenarios'=>$e->getMessage()])->withInput()->header('Cache-Control','no-store');
            }
            return response()->view('metas.error', ['mensaje'=>$e->getMessage()], $e->status)->header('Cache-Control','no-store');
        }
    }
}
