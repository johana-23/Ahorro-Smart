<?php

namespace App\Http\Controllers;

use App\Services\Api\MetaAhorroApiService;
use App\Support\NavegacionRbac;
use App\Services\Api\PlanAhorroApiService;
use App\Services\Api\MovimientoApiException;
use Illuminate\Http\Request;
use Illuminate\Support\Str;

class PlanAhorroController extends Controller
{
    public function __construct(private readonly PlanAhorroApiService $api, private readonly MetaAhorroApiService $metas) {}

    private function metaVisible(Request $r, int $id): array
    {
        return NavegacionRbac::permite($r->attributes->get('spring_identity'), 'FIN_METAS')
            ? $this->metas->consultar($r, $id)
            : ['id'=>$id, 'nombreMeta'=>'Meta #'.$id, 'estadoMeta'=>null];
    }

    private function pendiente(int $meta): string { return 'planes.pendiente.'.$meta; }
    private function borrador(int $meta): string { return 'planes.borrador.'.$meta; }

    public function index(Request $r, int $id)
    {
        try {
            return response()->view('metas.planes.index', [
                'meta' => $this->metaVisible($r, $id), 'planes' => $this->api->listar($r, $id),
                'pendiente' => $r->session()->get($this->pendiente($id)),
            ])->header('Cache-Control', 'no-store');
        } catch (MovimientoApiException $e) { return $this->error($r, $e); }
    }

    public function proponer(Request $r, int $id)
    {
        if ($r->session()->has($this->pendiente($id))) return $this->volver($id, 'Resuelve primero la confirmación pendiente.');
        if (is_string($r->input('monto_aporte'))) $r->merge(['monto_aporte' => str_replace(',', '.', trim($r->input('monto_aporte')))]);
        $d = $r->validate(['frecuencia' => ['required','in:semanal,quincenal,mensual'],
            'monto_aporte' => ['nullable','string','regex:/\A[0-9]{1,10}(?:\.[0-9]{1,2})?\z/','numeric','min:0.01']]);
        $r->session()->forget($this->borrador($id));
        try {
            $meta = $this->metaVisible($r, $id);
            $propuesta = $this->api->proponer($r, $id, ['frecuencia' => $d['frecuencia'], 'montoAporte' => $d['monto_aporte'] ?? null]);
            $cal = $propuesta['evaluacion']['elegido'];
            $clave = (string) Str::uuid();
            // Solo se conserva el contrato de confirmación. No se recalculan importes en PHP.
            if ($cal['cuotas'] && $cal['aporteEvaluado'] > 0) {
                $r->session()->put($this->borrador($id), [
                    'frecuencia' => $cal['frecuencia'], 'montoAporte' => number_format($cal['aporteEvaluado'], 2, '.', ''),
                    'planAnteriorId' => $propuesta['planActivoId'], 'claveIdempotencia' => $clave,
                ]);
            }
            return response()->view('metas.planes.propuesta', compact('meta','propuesta','clave'))->header('Cache-Control', 'no-store');
        } catch (MovimientoApiException $e) {
            if (in_array($e->status, [401,403,404], true)) return $this->error($r, $e);
            return $this->volver($id, $e->getMessage());
        }
    }

    public function confirmar(Request $r, int $id)
    {
        $d = $r->validate(['clave_idempotencia' => ['required','uuid'],
            'estado_anterior' => ['nullable','in:pausado,finalizado'], 'acepta_advertencias' => ['sometimes','accepted']]);
        $pendiente = $r->session()->get($this->pendiente($id));
        if (is_array($pendiente)) {
            if ($pendiente['claveIdempotencia'] !== $d['clave_idempotencia']) return $this->volver($id, 'Hay una confirmación pendiente. Reintenta la solicitud original.');
            // El reintento usa exactamente el payload anterior, no los datos enviados por el navegador.
            $datos = $pendiente;
        } else {
            $borrador = $r->session()->get($this->borrador($id));
            if (!is_array($borrador) || $borrador['claveIdempotencia'] !== $d['clave_idempotencia']) return $this->volver($id, 'La propuesta ya no está disponible. Genera otra.');
            $estado = $d['estado_anterior'] ?? null;
            if (($borrador['planAnteriorId'] === null) !== ($estado === null)) return $this->volver($id, 'Selecciona cómo conservar el plan anterior.');
            $datos = $borrador + ['estadoAnterior' => $estado, 'aceptaAdvertencias' => $r->boolean('acepta_advertencias')];
            $r->session()->put($this->pendiente($id), $datos);
        }
        try {
            $plan = $this->api->confirmar($r, $id, $datos);
        } catch (MovimientoApiException $e) {
            if ($e->status === 401) return $this->error($r, $e);
            if (in_array($e->status, [400,403,404,409], true)) {
                $r->session()->forget([$this->pendiente($id), $this->borrador($id)]);
                if (in_array($e->status, [403,404], true)) return $this->error($r, $e);
                return $this->volver($id, $e->getMessage());
            }
            return $this->volver($id, 'No se pudo confirmar el plan. Reintenta la solicitud original con la misma clave.');
        }
        $r->session()->forget([$this->pendiente($id), $this->borrador($id)]);
        return redirect()->route('planes.detalle', $plan)->with('status', 'Plan confirmado correctamente.')->header('Cache-Control', 'no-store');
    }

    private function identificador(string $plan): int
    {
        $id = filter_var($plan, FILTER_VALIDATE_INT, ['options'=>['min_range'=>1]]);
        abort_if($id === false, 404);
        return $id;
    }
    public function detalle(Request $r, string $plan)
    {
        try {
            $d = $this->api->detalle($r, $this->identificador($plan));
            return response()->view('metas.planes.detalle', $d)->header('Cache-Control', 'no-store');
        } catch (MovimientoApiException $e) { return $this->error($r, $e); }
    }
    public function pausar(Request $r, string $plan) { return $this->cambiar($r, $this->identificador($plan), 'pausa'); }
    public function finalizar(Request $r, string $plan) { return $this->cambiar($r, $this->identificador($plan), 'finalizacion'); }
    private function cambiar(Request $r, int $plan, string $accion)
    {
        try {
            $p = $this->api->cambiarEstado($r, $plan, $accion);
            return redirect()->route('metas.planes.index', $p['metaId'])->with('status', 'Estado del plan actualizado.')->header('Cache-Control', 'no-store');
        } catch (MovimientoApiException $e) {
            if (in_array($e->status, [401,403,404], true)) return $this->error($r, $e);
            return redirect()->route('planes.detalle', $plan)->withErrors(['plan' => $e->getMessage()])->header('Cache-Control', 'no-store');
        }
    }
    private function volver(int $meta, string $mensaje)
    {
        return redirect()->route('metas.planes.index', $meta)->withErrors(['plan' => $mensaje])->header('Cache-Control', 'no-store');
    }
    private function error(Request $r, MovimientoApiException $e)
    {
        if ($e->status === 401) {
            $r->session()->invalidate(); $r->session()->regenerateToken();
            return redirect()->route('login')->withErrors(['email' => $e->getMessage()])->header('Cache-Control', 'no-store');
        }
        return response()->view('metas.error', ['mensaje'=>$e->getMessage()], $e->status)->header('Cache-Control', 'no-store');
    }
}
