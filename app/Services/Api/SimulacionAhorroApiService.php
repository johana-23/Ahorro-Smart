<?php

namespace App\Services\Api;

use Illuminate\Http\Request;
use RuntimeException;

/** Cliente de solo lectura. Los importes y fechas proceden exclusivamente de Spring Boot. */
final class SimulacionAhorroApiService
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    private function invalido(): never
    {
        throw new MovimientoApiException(502, 'RESPUESTA_INVALIDA', 'La respuesta del servicio de simulaciones no es válida.');
    }

    private function importe(mixed $v, bool $nullable = false, bool $firmado = false): bool
    {
        return ($nullable && $v === null) || ((is_int($v) || is_float($v)) && is_finite((float)$v) && ($firmado || $v >= 0));
    }
    private function fecha(mixed $v, bool $nullable = false): bool
    {
        return ($nullable && $v === null) || (is_string($v) && preg_match('/\A(\d{4})-(\d{2})-(\d{2})\z/', $v, $m) && checkdate((int)$m[2], (int)$m[3], (int)$m[1]));
    }
    private function lista(mixed $v, int $max): bool { return is_array($v) && array_is_list($v) && count($v) <= $max; }
    private function textos(mixed $v): bool
    {
        if (!$this->lista($v, 20)) return false;
        foreach ($v as $s) if (!is_string($s) || strlen($s) > 2000) return false;
        return true;
    }
    private function frecuencia(mixed $v): bool { return in_array($v, ['semanal','quincenal','mensual'], true); }
    private function camposImporte(array $d, array $campos, bool $nullable = false): void
    {
        foreach ($campos as $k) if (!array_key_exists($k, $d) || !$this->importe($d[$k], $nullable)) $this->invalido();
    }
    private function evaluacion(mixed $e): void
    {
        if ($e === null) return;
        if (!is_array($e) || !in_array($e['viabilidad'] ?? null, ['INCOMPLETA','VIABLE','NO_VIABLE'], true)
            || !$this->lista($e['meses'] ?? null, 121)) $this->invalido();
        foreach ($e['meses'] as $m) {
            if (!is_array($m) || !is_string($m['periodo'] ?? null) || !preg_match('/\A\d{4}-(0[1-9]|1[0-2])\z/', $m['periodo'])
                || !array_key_exists('capacidadRestante', $m) || !$this->importe($m['capacidadRestante'], true, true)) $this->invalido();
            $this->camposImporte($m, ['otrosPlanes','aporteEvaluado']);
        }
    }
    private function proyeccion(mixed $p): void
    {
        if (!is_array($p) || !$this->fecha($p['fechaBase'] ?? null) || !$this->fecha($p['fechaLimite'] ?? null)
            || !array_key_exists('fechaEstimada', $p) || !$this->fecha($p['fechaEstimada'], true)
            || !$this->frecuencia($p['frecuencia'] ?? null)
            || !in_array($p['estado'] ?? null, ['OBJETIVO_CUBIERTO','SIN_APORTE','EN_PLAZO','FUERA_DE_PLAZO','FECHA_FUERA_RANGO'], true)
            || !$this->textos($p['supuestos'] ?? null)) $this->invalido();
        $this->camposImporte($p, ['montoObjetivo','montoReservado','montoPendiente','aportePeriodico']);
        $this->camposImporte($p, ['programadoAlVencimiento','faltanteAlVencimiento'], true);
        foreach (['aportesNecesarios','diasEstimados'] as $k) {
            if (!array_key_exists($k, $p) || ($p[$k] !== null && (!is_int($p[$k]) || $p[$k] < 0))) $this->invalido();
        }
    }
    public function consultar(Request $r, int $id, ?array $escenarios = null): array
    {
        if ($id < 1 || $id > 4294967295) throw new MovimientoApiException(404, 'NOT_FOUND', 'La meta no existe.');
        $token = $r->session()->get('spring_auth.access_token');
        if (!is_string($token) || $token === '') throw new MovimientoApiException(401, 'UNAUTHORIZED', 'Tu sesión no es válida.');
        $ruta = '/api/v1/metas/'.$id.'/simulacion';
        try {
            $res = $escenarios === null ? $this->api->get($ruta, $token) : $this->api->post($ruta, ['escenarios'=>$escenarios], $token);
        } catch (RuntimeException $e) {
            throw new MovimientoApiException(503, 'API_NO_DISPONIBLE', 'El servicio de simulaciones no está disponible.');
        }
        if ($res->status() !== 200) {
            $status = $res->status();
            $codigo = $res->json('error');
            $mensaje = match ($status) {
                400 => 'Verifica el objetivo, el plazo, el aporte y la frecuencia de cada alternativa.',
                401 => 'Tu sesión expiró o no es válida.',
                403 => 'No tienes permiso para esta consulta.',
                404 => 'La meta no existe.',
                409 => 'La meta está cancelada o sus planes no son consistentes.',
                429 => 'Demasiadas solicitudes. Intenta más tarde.',
                default => 'No fue posible obtener la simulación.',
            };
            throw new MovimientoApiException($status >= 400 && $status <= 599 ? $status : 502, is_string($codigo) ? $codigo : 'ERROR_API', $mensaje);
        }
        $d = $res->json();
        if (!is_array($d) || !is_int($d['usuarioId'] ?? null) || $d['usuarioId'] !== $r->session()->get('spring_auth.user_id')
            || ($d['metaId'] ?? null) !== $id || !in_array($d['estadoMeta'] ?? null, ['en_progreso','cumplida'], true)
            || !$this->lista($d['alternativas'] ?? null, 3) || count($d['alternativas']) !== count($escenarios ?? [])
            || !$this->textos($d['supuestos'] ?? null) || !array_key_exists('planVigente', $d)) $this->invalido();
        foreach (['fechaBase','fechaInicio','fechaLimite'] as $k) if (!$this->fecha($d[$k] ?? null)) $this->invalido();
        $this->camposImporte($d, ['montoObjetivo','montoReservado','montoPendiente']);
        $c = $d['capacidad'] ?? null;
        if (!is_array($c) || !in_array($c['estado'] ?? null, ['INCOMPLETA','POSITIVA','CERO','NEGATIVA'], true)
            || !array_key_exists('capacidadMensual', $c) || !$this->importe($c['capacidadMensual'], true, true)) $this->invalido();
        $v = $d['planVigente'];
        if ($v !== null) {
            if (!is_array($v) || !is_int($v['planId'] ?? null) || $v['planId'] < 1 || !$this->frecuencia($v['frecuencia'] ?? null)
                || !array_key_exists('fechaEstimada', $v) || !$this->fecha($v['fechaEstimada'], true) || !array_key_exists('evaluacion', $v)) $this->invalido();
            $this->camposImporte($v, ['montoAporte','pendienteCuotas','pendienteVencido','proyectadoCalendario','faltanteCalendario']);
            $this->camposImporte($v, ['proyectadoAlVencimiento','faltanteAlVencimiento'], true);
            $this->evaluacion($v['evaluacion']);
        }
        foreach ($d['alternativas'] as $i => $a) {
            if (!is_array($a) || ($a['numero'] ?? null) !== $i+1 || !is_int($a['plazoMeses'] ?? null) || $a['plazoMeses'] < 1 || $a['plazoMeses'] > 120
                || !array_key_exists('evaluacion', $a)) $this->invalido();
            $this->proyeccion($a['proyeccion'] ?? null);
            if ($a['proyeccion']['frecuencia'] !== $escenarios[$i]['frecuencia'] || $a['proyeccion']['fechaBase'] !== $d['fechaBase']) $this->invalido();
            $this->evaluacion($a['evaluacion']);
        }
        return $d;
    }
}
