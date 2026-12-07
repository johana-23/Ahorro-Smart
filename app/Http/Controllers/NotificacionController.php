<?php

namespace App\Http\Controllers;

use App\Services\Api\MovimientoApiException;
use App\Services\Api\NotificacionApiService;
use Illuminate\Http\Request;

class NotificacionController extends Controller
{
    public function __construct(private readonly NotificacionApiService $api) {}

    public function index(Request $r)
    {
        try {
            $estado = $r->query('estado');
            $pagina = filter_var($r->query('page', 1), FILTER_VALIDATE_INT, ['options'=>['min_range'=>1,'max_range'=>143165577]]);
            if ($pagina === false || ($estado !== null && !in_array($estado, ['leida','no_leida'], true))) {
                throw new MovimientoApiException(400, 'BAD_REQUEST', 'Filtro o página no válidos.');
            }
            $notificaciones = $this->api->listar($r, $estado, $pagina);
            $preferencias = $this->api->preferencias($r);
            $notificacionesNuevas = $this->api->contar($r);
            return response()->view('notificaciones.index', compact('notificaciones','preferencias','notificacionesNuevas','estado'))
                ->header('Cache-Control','no-store');
        } catch (MovimientoApiException $e) {
            return $this->error($r, $e);
        }
    }

    public function marcarLeida(Request $r, int $id)
    {
        try {
            $this->api->marcarLeida($r, $id);
            return redirect()->route('notificaciones.index')->with('status','Notificación marcada como leída.')->header('Cache-Control','no-store');
        } catch (MovimientoApiException $e) {
            return $this->error($r, $e);
        }
    }

    public function actualizarPreferencias(Request $r)
    {
        $d = $r->validate([
            'habilitado'=>['required','boolean'],
            'frecuencia'=>['required','in:diaria,semanal,mensual'],
            'horaPreferida'=>['required','string','regex:/\A(?:[01][0-9]|2[0-3]):[0-5][0-9]\z/'],
        ]);
        try {
            $this->api->preferencias($r, ['habilitado'=>(bool)$d['habilitado'], 'frecuencia'=>$d['frecuencia'], 'horaPreferida'=>$d['horaPreferida']]);
            return redirect()->route('notificaciones.index')->with('status','Preferencias guardadas.')->header('Cache-Control','no-store');
        } catch (MovimientoApiException $e) {
            if ($e->status === 400) return redirect()->route('notificaciones.index')->withErrors(['preferencias'=>$e->getMessage()])->withInput()->header('Cache-Control','no-store');
            return $this->error($r, $e);
        }
    }

    private function error(Request $r, MovimientoApiException $e)
    {
        if ($e->status === 401) {
            $r->session()->invalidate(); $r->session()->regenerateToken();
            return redirect()->route('login')->withErrors(['email'=>$e->getMessage()])->header('Cache-Control','no-store');
        }
        return response()->view('notificaciones.error', ['mensaje'=>$e->getMessage()], $e->status)->header('Cache-Control','no-store');
    }
}
