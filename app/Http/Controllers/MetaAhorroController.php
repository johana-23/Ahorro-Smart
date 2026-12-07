<?php

namespace App\Http\Controllers;

use App\Http\Requests\MetaAhorroRequest;
use App\Services\Api\MetaAhorroApiService;
use App\Services\Api\MovimientoApiException;
use Illuminate\Http\Request;
use Illuminate\Support\Str;

class MetaAhorroController extends Controller
{
    private const PENDIENTE = 'metas.pendiente';

    public function __construct(private readonly MetaAhorroApiService $api) {}

    public function index(Request $r)
    {
        try {
            return response()->view('metas.index', ['metas' => $this->api->listar($r), 'pendiente' => $r->session()->has(self::PENDIENTE)])->header('Cache-Control', 'no-store');
        } catch (MovimientoApiException $e) { return $this->error($r, $e); }
    }

    public function create(Request $r)
    {
        $pendiente = $r->session()->get(self::PENDIENTE, []);
        return response()->view('metas.create', ['pendiente' => $pendiente, 'clave' => $pendiente['claveIdempotencia'] ?? (string)Str::uuid()])->header('Cache-Control', 'no-store');
    }

    private function canonico(array $datos): array
    {
        // Normalización textual, no cálculo financiero. Evita diferencias por formato al reintentar.
        foreach (['montoObjetivo', 'montoInicial'] as $campo) {
            [$entero, $decimal] = array_pad(explode('.', $datos[$campo], 2), 2, '');
            $datos[$campo] = (ltrim($entero, '0') ?: '0').'.'.str_pad($decimal, 2, '0');
        }
        return $datos;
    }

    public function store(MetaAhorroRequest $r)
    {
        $datos = $this->canonico($r->payload());
        $pendiente = $r->session()->get(self::PENDIENTE);
        if (is_array($pendiente) && $pendiente !== $datos) {
            return redirect()->route('metas.create')->withErrors(['meta' => 'Hay una creación sin confirmar. Reintenta con los datos originales.'])->header('Cache-Control', 'no-store');
        }
        $r->session()->put(self::PENDIENTE, $datos);
        try {
            $confirmacion = $this->api->registrar($r, $datos);
        } catch (MovimientoApiException $e) {
            if ($e->status === 401) return $this->error($r, $e);
            if (in_array($e->status, [400, 403, 404, 409], true)) $r->session()->forget(self::PENDIENTE);
            if ($e->codigo === 'IDEMPOTENCIA_CONFLICTO') return redirect()->route('metas.index')->withErrors(['meta' => $e->getMessage()]);
            return redirect()->route('metas.create')->withInput($r->except('imagen'))->withErrors(['meta' => $e->status >= 500 ? 'No se pudo confirmar la creación. Reintenta con los mismos datos y clave; no inicies otra meta.' : $e->getMessage()])->header('Cache-Control', 'no-store');
        }
        $r->session()->forget(self::PENDIENTE);
        $id = $confirmacion['movimientoId'];
        $redirect = redirect()->route('metas.show', $id)->header('Cache-Control', 'no-store');
        $mensaje = $confirmacion['solicitudRepetida'] ? 'La meta original ya estaba confirmada. No se creó otra.' : 'Meta creada correctamente.';
        if ($r->hasFile('imagen')) {
            try {
                $this->api->guardarImagen($r, $id, $r->file('imagen'));
            } catch (MovimientoApiException $e) {
                // La creación ya fue confirmada. No volver a enviarla por un fallo de la imagen.
                return $redirect->with('status', $mensaje)->withErrors(['imagen' => 'La meta está confirmada, pero no se pudo confirmar la imagen. Revísala o vuelve a cargarla desde el detalle. '.$e->getMessage()]);
            }
        }
        return $redirect->with('status', $mensaje);
    }

    public function show(Request $r, int $id)
    {
        try {
            return response()->view('metas.show', ['meta' => $this->api->consultar($r, $id)])->header('Cache-Control', 'no-store');
        } catch (MovimientoApiException $e) { return $this->error($r, $e); }
    }

    public function edit(Request $r, int $id)
    {
        try {
            $meta = $this->api->consultar($r, $id);
            if ($meta['estadoMeta'] !== 'en_progreso') throw new MovimientoApiException(409, 'META_NO_ACTIVA', 'Solo se pueden editar metas en progreso.');
            return response()->view('metas.edit', compact('meta'))->header('Cache-Control', 'no-store');
        } catch (MovimientoApiException $e) { return $this->error($r, $e); }
    }

    public function update(MetaAhorroRequest $r, int $id)
    {
        try {
            $this->api->actualizar($r, $id, $r->payload());
            return redirect()->route('metas.show', $id)->with('status', 'Meta actualizada correctamente.')->header('Cache-Control', 'no-store');
        } catch (MovimientoApiException $e) {
            if (in_array($e->status, [401, 403, 404], true)) return $this->error($r, $e);
            return redirect()->route('metas.edit', $id)->withInput()->withErrors(['meta' => $e->status >= 500 ? 'No se pudo confirmar el cambio. Revisa el detalle antes de reintentar.' : $e->getMessage()])->header('Cache-Control', 'no-store');
        }
    }

    public function guardarImagen(Request $r, int $id)
    {
        $r->validate(['imagen' => MetaAhorroRequest::reglasImagen()]);
        try {
            $this->api->guardarImagen($r, $id, $r->file('imagen'));
            return redirect()->route('metas.show', $id)->with('status', 'Imagen guardada correctamente.')->header('Cache-Control', 'no-store');
        } catch (MovimientoApiException $e) {
            if (in_array($e->status, [401, 403, 404], true)) return $this->error($r, $e);
            return redirect()->route('metas.show', $id)->withErrors(['imagen' => $e->getMessage()])->header('Cache-Control', 'no-store');
        }
    }

    public function imagen(Request $r, int $id)
    {
        try {
            $res = $this->api->imagen($r, $id);
            return response($res->body(), 200, ['Content-Type' => $res->header('Content-Type'), 'Cache-Control' => 'private, no-store', 'X-Content-Type-Options' => 'nosniff']);
        } catch (MovimientoApiException $e) {
            return response('', $e->status, ['Cache-Control' => 'no-store']);
        }
    }

    private function error(Request $r, MovimientoApiException $e)
    {
        if ($e->status === 401) {
            $r->session()->invalidate(); $r->session()->regenerateToken();
            return redirect()->route('login')->withErrors(['email' => $e->getMessage()])->header('Cache-Control', 'no-store');
        }
        return response()->view('metas.error', ['mensaje' => $e->getMessage()], $e->status)->header('Cache-Control', 'no-store');
    }
}
