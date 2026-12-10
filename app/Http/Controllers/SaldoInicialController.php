<?php

namespace App\Http\Controllers;

use App\Http\Requests\SaldoInicialRequest;
use App\Services\Api\SpringBootApiClient;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Log;
use Illuminate\Support\Str;
use RuntimeException;
use UnexpectedValueException;

class SaldoInicialController extends Controller
{
    private const RUTA = '/api/v1/saldo-inicial';

    public function __construct(private readonly SpringBootApiClient $api) {}

    public function edit(Request $request)
    {
        $token = $request->session()->get('spring_auth.access_token');
        $id = $request->session()->get('spring_auth.user_id');
        try {
            $respuesta = $this->api->get(self::RUTA, $token);
            if ($respuesta->status() !== 200) return $this->fallo($request, $respuesta->status());
            $saldo = $this->saldo($respuesta->json(), $id);
            $respuesta = $this->api->get(self::RUTA.'/ajustes', $token);
            if ($respuesta->status() !== 200) return $this->fallo($request, $respuesta->status());
            $historial = $respuesta->json();
            $this->identidad($historial, $id);
            if (!is_array($historial['ajustes'] ?? null) || !array_is_list($historial['ajustes'])) {
                throw new UnexpectedValueException('Historial inválido');
            }
            foreach ($historial['ajustes'] as $ajuste) $this->validarAjuste($ajuste);
            if ($saldo['montoInicialVigente'] === null && $historial['ajustes'] !== []) {
                throw new UnexpectedValueException('Historial sin saldo inicial');
            }
            return response()->view('perfil.saldo-inicial', [
                'nombreUsuario' => $saldo['nombreUsuario'], 'saldo' => $saldo,
                'ajustes' => $historial['ajustes'], 'clave' => (string) Str::uuid(),
            ])->header('Cache-Control', 'no-store');
        } catch (UnexpectedValueException $e) {
            Log::warning('Saldo inicial: contrato de respuesta inválido');
            return $this->error(502, 'La respuesta del servicio de saldo inicial no es válida.');
        } catch (RuntimeException $e) {
            Log::warning('Saldo inicial: no fue posible consultar el servicio', ['exception' => get_class($e)]);
            return $this->error(503, 'No fue posible consultar el saldo inicial. Intenta nuevamente.');
        }
    }

    public function registrar(SaldoInicialRequest $request)
    {
        return $this->guardar($request, false);
    }

    public function ajustar(SaldoInicialRequest $request)
    {
        return $this->guardar($request, true);
    }

    private function guardar(SaldoInicialRequest $request, bool $ajuste)
    {
        $datos = $request->validated();
        $payload = $ajuste ? [
            'montoNuevo' => (string) $datos['monto'], 'motivo' => $datos['motivo'],
            'claveIdempotencia' => $datos['clave_idempotencia'],
        ] : ['monto' => (string) $datos['monto']];
        try {
            $respuesta = $this->api->post(self::RUTA.($ajuste ? '/ajustes' : ''), $payload,
                $request->session()->get('spring_auth.access_token'));
            if ($respuesta->status() !== ($ajuste ? 200 : 201)) {
                if (in_array($respuesta->status(), [400, 409, 422], true)) {
                    return redirect()->route('perfil.saldo.edit')->withErrors(['saldo' => $respuesta->status() === 409
                        ? 'La operación entra en conflicto con el saldo registrado o una referencia ya utilizada. Consulta el estado y el historial antes de volver a intentarlo.'
                        : 'Los datos del saldo inicial no son válidos.'])->header('Cache-Control', 'no-store');
                }
                if (in_array($respuesta->status(), [401, 403, 429], true)) return $this->fallo($request, $respuesta->status());
                return $this->sinConfirmacion($request);
            }
            $id = $request->session()->get('spring_auth.user_id');
            $data = $respuesta->json();
            if ($ajuste) {
                $this->identidad($data, $id);
                $this->validarAjuste($data['ajuste'] ?? null);
                if ($data['ajuste']['usuarioResponsableId'] !== $id) throw new UnexpectedValueException('Responsable inválido');
            } else {
                $saldo = $this->saldo($data, $id);
                if ($saldo['montoInicialVigente'] === null || $saldo['fechaHoraReferencia'] === null) throw new UnexpectedValueException('Registro sin monto o corte exacto');
            }
            return redirect()->route($ajuste || !\App\Support\NavegacionRbac::permite($request->attributes->get('spring_identity'), 'FIN_PERFIL')
                ? 'perfil.saldo.edit' : 'perfil.edit')->with('status', $ajuste
                ? 'Ajuste confirmado. Consulta el historial de correcciones.' : 'Saldo inicial registrado correctamente.')
                ->header('Cache-Control', 'no-store');
        } catch (RuntimeException $e) {
            Log::warning('Saldo inicial: operación sin confirmación', ['exception' => get_class($e)]);
            return $this->sinConfirmacion($request);
        }
    }

    private function identidad(mixed $data, mixed $id): void
    {
        if (!is_array($data) || !is_int($id) || ($data['usuarioId'] ?? null) !== $id) {
            throw new UnexpectedValueException('Identidad inválida');
        }
    }

    private function saldo(mixed $data, mixed $id): array
    {
        $this->identidad($data, $id);
        if (!is_string($data['nombreUsuario'] ?? null) || trim($data['nombreUsuario']) === '') throw new UnexpectedValueException('Nombre inválido');
        foreach (['montoInicialVigente', 'saldoActual', 'fechaReferencia', 'fechaHoraReferencia'] as $campo) {
            if (!array_key_exists($campo, $data)) throw new UnexpectedValueException('Campo ausente');
        }
        $monto = $data['montoInicialVigente'];
        if ($monto === null) {
            if ($data['fechaReferencia'] !== null || $data['fechaHoraReferencia'] !== null || $data['saldoActual'] !== null) throw new UnexpectedValueException('Saldo sin registro');
        } elseif (!$this->importe($monto) || $monto < 0 || !$this->fecha($data['fechaReferencia'])
            || ($data['saldoActual'] !== null && !$this->importe($data['saldoActual']))) {
            throw new UnexpectedValueException('Saldo inválido');
        }
        $momento = $data['fechaHoraReferencia'];
        if ($momento !== null && (!is_string($momento)
            || !preg_match('/\A(\d{4}-\d{2}-\d{2})T(?:[01]\d|2[0-3]):[0-5]\d:[0-5]\d(?:\.\d{1,6})?\z/', $momento, $m)
            || $m[1] !== $data['fechaReferencia'])) {
            throw new UnexpectedValueException('Momento de referencia inválido');
        }
        return $data;
    }

    private function importe(mixed $valor): bool
    {
        return (is_int($valor) || is_float($valor) || is_string($valor)) && is_numeric($valor) && is_finite((float) $valor);
    }

    private function fecha(mixed $valor): bool
    {
        return is_string($valor) && preg_match('/\A(\d{4})-(\d{2})-(\d{2})\z/', $valor, $m)
            && checkdate((int) $m[2], (int) $m[3], (int) $m[1]);
    }

    private function validarAjuste(mixed $a): void
    {
        if (!is_array($a) || !is_int($a['id'] ?? null) || $a['id'] <= 0
            || !is_int($a['usuarioResponsableId'] ?? null) || $a['usuarioResponsableId'] <= 0
            || !$this->importe($a['montoAnterior'] ?? null) || $a['montoAnterior'] < 0
            || !$this->importe($a['montoNuevo'] ?? null) || $a['montoNuevo'] < 0
            || !is_string($a['motivo'] ?? null) || trim($a['motivo']) === ''
            || !is_string($a['fechaAjuste'] ?? null)
            || !preg_match('/\A(\d{4}-\d{2}-\d{2})T(?:[01]\d|2[0-3]):[0-5]\d:[0-5]\d(?:\.\d{1,9})?\z/', $a['fechaAjuste'], $m)
            || !$this->fecha($m[1])) throw new UnexpectedValueException('Ajuste inválido');
    }

    private function fallo(Request $request, int $status)
    {
        if ($status === 401) {
            $request->session()->invalidate();
            $request->session()->regenerateToken();
            return redirect()->route('login')->withErrors(['email' => 'Tu sesión expiró o no es válida.'])->header('Cache-Control', 'no-store');
        }
        if ($status === 403) return $this->error(403, 'No tienes permiso para esta operación.');
        if ($status === 429) return $this->error(429, 'Demasiadas solicitudes. Intenta más tarde.');
        return $this->error(502, 'No fue posible consultar el saldo inicial.');
    }

    private function sinConfirmacion(Request $request)
    {
        // Conservar la misma clave en el siguiente formulario, para un reintento idéntico.
        return redirect()->route('perfil.saldo.edit')
            ->withInput($request->only('monto', 'motivo', 'clave_idempotencia'))
            ->withErrors(['saldo' => 'No fue posible confirmar la operación. Revisa el saldo y el historial antes de volver a enviarla.'])
            ->header('Cache-Control', 'no-store');
    }

    private function error(int $status, string $mensaje)
    {
        return response()->view('perfil.saldo-error', ['mensaje' => $mensaje], $status)->header('Cache-Control', 'no-store');
    }
}
