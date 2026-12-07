<?php

namespace App\Services\Api;

use Illuminate\Http\Request;
use RuntimeException;

final class PlanAhorroApiService
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    private function invalido(): never
    {
        throw new MovimientoApiException(502, 'RESPUESTA_INVALIDA', 'La respuesta del servicio de planes no es válida.');
    }

    private function llamar(Request $r, string $metodo, string $ruta, array $datos = [], array $esperados = [200]): array
    {
        $token = $r->session()->get('spring_auth.access_token');
        if (!is_string($token) || $token === '') throw new MovimientoApiException(401, 'UNAUTHORIZED', 'Tu sesión no es válida.');
        try {
            $res = $metodo === 'GET' ? $this->api->get($ruta, $token) : $this->api->post($ruta, $datos, $token);
        } catch (RuntimeException $e) {
            throw new MovimientoApiException(503, 'API_NO_DISPONIBLE', 'El servicio de planes no está disponible.');
        }
        if (!in_array($res->status(), $esperados, true)) {
            $status = $res->status();
            $codigo = $res->json('error');
            $codigo = is_string($codigo) ? $codigo : 'ERROR_API';
            $mensaje = match ($status) {
                400 => 'Verifica los datos del plan, el monto y la fecha límite de la meta.',
                401 => 'Tu sesión expiró o no es válida.',
                403 => 'No tienes permiso para esta operación.',
                404 => 'La meta o el plan no existe.',
                409 => match ($codigo) {
                    'PLAN_ACTIVO_CAMBIO' => 'El plan activo cambió. Consulta y evalúa nuevamente las condiciones.',
                    'PLAN_REQUIERE_CONFIRMACION' => 'Revisa la viabilidad y acepta las advertencias antes de confirmar.',
                    'PLAN_NO_ACTIVO' => 'El plan ya no está activo.',
                    'IDEMPOTENCIA_CONFLICTO' => 'La clave se utilizó con otros datos. Revisa el historial.',
                    default => 'La operación no cumple las condiciones actuales de la meta o del plan.',
                },
                429 => 'Demasiadas solicitudes. Intenta más tarde.',
                default => 'No fue posible confirmar la respuesta del servicio de planes.',
            };
            throw new MovimientoApiException($status >= 400 && $status <= 599 ? $status : 502, $codigo, $mensaje);
        }
        $data = $res->json();
        if (!is_array($data) || !is_int($data['usuarioId'] ?? null) || $data['usuarioId'] !== $r->session()->get('spring_auth.user_id')) $this->invalido();
        return $data;
    }

    private function id(mixed $id): bool { return is_int($id) && $id > 0; }
    private function fecha(mixed $s): bool
    {
        return is_string($s) && preg_match('/\A(\d{4})-(\d{2})-(\d{2})\z/', $s, $m) && checkdate((int)$m[2], (int)$m[3], (int)$m[1]);
    }
    private function importe(mixed $v, bool $firmado = false, bool $nullable = false): bool
    {
        if ($nullable && $v === null) return true;
        return (is_int($v) || is_float($v)) && is_finite((float)$v) && ($firmado || $v >= 0);
    }
    private function frecuencia(mixed $v): bool { return in_array($v, ['semanal','quincenal','mensual'], true); }

    private function plan(mixed $p, ?int $id = null, ?int $meta = null): array
    {
        if (!is_array($p) || !$this->id($p['id'] ?? null) || !$this->id($p['metaId'] ?? null)
            || ($id !== null && $p['id'] !== $id) || ($meta !== null && $p['metaId'] !== $meta)
            || !$this->frecuencia($p['frecuencia'] ?? null) || !$this->fecha($p['fechaInicio'] ?? null)
            || !array_key_exists('fechaFin', $p) || ($p['fechaFin'] !== null && !$this->fecha($p['fechaFin']))
            || !$this->importe($p['montoAporte'] ?? null) || $p['montoAporte'] <= 0
            || !array_key_exists('montoSugerido', $p) || !$this->importe($p['montoSugerido'], false, true)
            || !array_key_exists('capacidadEvaluada', $p) || !$this->importe($p['capacidadEvaluada'], true, true)
            || !in_array($p['estado'] ?? null, ['activo','pausado','finalizado','cumplido'], true)) $this->invalido();
        return $p;
    }

    private function calendario(mixed $c): void
    {
        if (!is_array($c) || !$this->frecuencia($c['frecuencia'] ?? null) || !$this->fecha($c['inicio'] ?? null)
            || !$this->fecha($c['limite'] ?? null) || !is_bool($c['cubreObjetivo'] ?? null)
            || !is_int($c['periodosDisponibles'] ?? null) || $c['periodosDisponibles'] < 0 || $c['periodosDisponibles'] > 530
            || !is_array($c['cuotas'] ?? null) || !array_is_list($c['cuotas']) || count($c['cuotas']) > 530) $this->invalido();
        foreach (['montoPendiente','aporteRequerido','aporteEvaluado','totalProgramado','faltanteAlVencimiento'] as $k) {
            if (!$this->importe($c[$k] ?? null)) $this->invalido();
        }
        foreach ($c['cuotas'] as $q) {
            if (!is_array($q) || !$this->fecha($q['fecha'] ?? null) || !$this->importe($q['montoEsperado'] ?? null) || $q['montoEsperado'] <= 0) $this->invalido();
        }
    }

    public function listar(Request $r, int $meta): array
    {
        $d = $this->llamar($r, 'GET', '/api/v1/metas/'.$meta.'/planes');
        if (($d['metaId'] ?? null) !== $meta || !is_array($d['planes'] ?? null) || !array_is_list($d['planes'])) $this->invalido();
        return array_map(fn($p) => $this->plan($p, null, $meta), $d['planes']);
    }
    public function proponer(Request $r, int $meta, array $datos): array
    {
        $d = $this->llamar($r, 'POST', '/api/v1/metas/'.$meta.'/planes/propuesta', $datos);
        $e = $d['evaluacion'] ?? null;
        if (($d['metaId'] ?? null) !== $meta || !array_key_exists('planActivoId', $d) || ($d['planActivoId'] !== null && !$this->id($d['planActivoId']))
            || !is_array($e) || ($e['metaId'] ?? null) !== $meta || !array_key_exists('aporteSugerido', $e)
            || !$this->importe($e['aporteSugerido'], false, true) || !is_array($e['capacidad'] ?? null)
            || !array_key_exists('capacidadMensual', $e['capacidad']) || !$this->importe($e['capacidad']['capacidadMensual'], true, true)
            || !in_array($e['capacidad']['estado'] ?? null, ['INCOMPLETA','POSITIVA','CERO','NEGATIVA'], true)
            || !in_array($e['viabilidadElegido'] ?? null, ['INCOMPLETA','VIABLE','NO_VIABLE'], true)
            || !in_array($e['viabilidadRequerido'] ?? null, ['INCOMPLETA','VIABLE','NO_VIABLE'], true)
            || !is_array($e['meses'] ?? null) || !array_is_list($e['meses']) || count($e['meses']) > 121) $this->invalido();
        $this->calendario($e['requerido'] ?? null);
        $this->calendario($e['elegido'] ?? null);
        if ($e['elegido']['frecuencia'] !== $datos['frecuencia']) $this->invalido();
        foreach ($e['meses'] as $m) {
            if (!is_array($m) || !is_string($m['periodo'] ?? null) || !preg_match('/\A\d{4}-(0[1-9]|1[0-2])\z/', $m['periodo'])
                || !$this->importe($m['otrosPlanes'] ?? null) || !$this->importe($m['aporteElegido'] ?? null)
                || !array_key_exists('capacidadRestante', $m) || !$this->importe($m['capacidadRestante'], true, true)) $this->invalido();
        }
        return $d;
    }
    public function confirmar(Request $r, int $meta, array $datos): int
    {
        $d = $this->llamar($r, 'POST', '/api/v1/metas/'.$meta.'/planes', $datos, [200,201]);
        if (($d['tipo'] ?? null) !== 'plan' || ($d['confirmado'] ?? null) !== true || !$this->id($d['movimientoId'] ?? null)
            || !is_bool($d['solicitudRepetida'] ?? null)) $this->invalido();
        return $d['movimientoId'];
    }
    public function detalle(Request $r, int $id): array
    {
        $d = $this->llamar($r, 'GET', '/api/v1/planes/'.$id.'/aportes-programados');
        $this->plan($d['plan'] ?? null, $id);
        if (!is_array($d['cuotas'] ?? null) || !array_is_list($d['cuotas'])) $this->invalido();
        foreach ($d['cuotas'] as $q) {
            if (!is_array($q) || !$this->id($q['id'] ?? null) || ($q['planId'] ?? null) !== $id || !$this->fecha($q['fecha'] ?? null)
                || !$this->importe($q['montoEsperado'] ?? null) || $q['montoEsperado'] <= 0
                || !$this->importe($q['montoRegistrado'] ?? null) || !$this->importe($q['montoPendiente'] ?? null)
                || !in_array($q['estado'] ?? null, ['pendiente','parcial','cumplido','vencido'], true)) $this->invalido();
        }
        return $d;
    }
    public function cambiarEstado(Request $r, int $id, string $accion): array
    {
        if (!in_array($accion, ['pausa','finalizacion'], true)) throw new \InvalidArgumentException('Transición inválida.');
        $d = $this->llamar($r, 'POST', '/api/v1/planes/'.$id.'/'.$accion);
        $p = $this->plan($d['plan'] ?? null, $id);
        if ($p['estado'] !== ($accion === 'pausa' ? 'pausado' : 'finalizado')) $this->invalido();
        return $p;
    }
}
