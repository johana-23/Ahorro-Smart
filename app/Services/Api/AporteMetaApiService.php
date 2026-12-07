<?php

namespace App\Services\Api;

use Illuminate\Http\Request;
use RuntimeException;

final class AporteMetaApiService
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    private function invalido(): never
    {
        throw new MovimientoApiException(502, 'RESPUESTA_INVALIDA', 'No se pudo verificar la respuesta de aportes. Revisa el historial antes de repetir la operación.');
    }

    private function llamar(Request $r, string $ruta, ?array $datos = null, array $query = []): array
    {
        $token = $r->session()->get('spring_auth.access_token');
        if (!is_string($token) || $token === '') throw new MovimientoApiException(401, 'UNAUTHORIZED', 'Tu sesión no es válida.');
        try {
            $res = $datos === null ? $this->api->get($ruta, $token, $query) : $this->api->post($ruta, $datos, $token);
        } catch (RuntimeException $e) {
            throw new MovimientoApiException(503, 'API_NO_DISPONIBLE', 'No fue posible comunicarse con el servicio de aportes.');
        }
        if (!in_array($res->status(), $datos === null ? [200] : [200,201], true)) {
            $status = $res->status();
            $codigo = $res->json('error');
            $codigo = is_string($codigo) && $res->json('status') === $status && $res->json('path') === $ruta ? $codigo : 'ERROR_API';
            $mensaje = match ($codigo) {
                'SALDO_NO_CONFIGURADO' => 'Configura primero el saldo inicial disponible.',
                'SALDO_NO_CALCULABLE' => 'Aclara el saldo disponible antes de realizar la operación.',
                'SALDO_INSUFICIENTE' => 'El saldo disponible no es suficiente.',
                'APORTE_SUPERA_CUOTA' => 'El aporte supera el monto pendiente de la cuota.',
                'APORTE_SUPERA_OBJETIVO' => 'El aporte supera el monto pendiente de la meta.',
                'RESERVA_INCONSISTENTE' => 'La reserva no coincide con el historial. Requiere revisión.',
                'APORTE_FUERA_CORTE', 'DEVOLUCION_FUERA_CORTE', 'CORRECCION_FUERA_CORTE' => 'No se pudo conciliar la transferencia con el corte financiero.',
                'IDEMPOTENCIA_CONFLICTO' => 'La clave corresponde a otros datos. Revisa el historial.',
                'CORRECCION_SUPERA_ORIGEN' => 'El importe supera el monto aún corregible.',
                'AJUSTE_SUPERA_INICIAL' => 'La disminución supera el ahorro inicial vigente.',
                'SIN_FONDOS_RETENIDOS' => 'No hay aportes nuevos suficientes para esta operación.',
                'META_NO_ACTIVA', 'PLAN_NO_ACTIVO', 'META_NO_CANCELADA' => 'La operación no corresponde al estado actual de la meta o del plan.',
                default => match ($status) {
                    400 => 'Verifica los datos de la operación.', 401 => 'Tu sesión no es válida.',
                    403 => 'No tienes permiso para esta operación.', 404 => 'La meta o el movimiento no existe.',
                    409 => 'La operación no cumple las condiciones financieras actuales.',
                    429 => 'Demasiadas solicitudes. Intenta más tarde.',
                    default => 'No fue posible confirmar el resultado de la operación.',
                },
            };
            throw new MovimientoApiException($status >= 400 && $status <= 599 ? $status : 502, $codigo, $mensaje);
        }
        $d = $res->json();
        if (!is_array($d) || !is_int($d['usuarioId'] ?? null) || $d['usuarioId'] !== $r->session()->get('spring_auth.user_id')) $this->invalido();
        return $d;
    }

    private function id(mixed $v): bool { return is_int($v) && $v > 0; }
    private function moneda(mixed $v, bool $firmado = false): bool
    {
        return is_string($v) && preg_match($firmado ? '/\A-?\d+\.\d{2}\z/' : '/\A\d+\.\d{2}\z/', $v) === 1;
    }

    public function historial(Request $r, int $meta, int $page): array
    {
        $d = $this->llamar($r, '/api/v1/metas/'.$meta.'/aportes', null, ['page'=>$page, 'size'=>10]);
        if (($d['metaId'] ?? null) !== $meta || ($d['pagina'] ?? null) !== $page || ($d['tamano'] ?? null) !== 10
            || !is_int($d['totalElementos'] ?? null) || $d['totalElementos'] < 0 || !is_int($d['totalPaginas'] ?? null) || $d['totalPaginas'] < 0
            || !is_bool($d['reservaConciliada'] ?? null) || !is_array($d['contenido'] ?? null) || !array_is_list($d['contenido']) || count($d['contenido']) > 10) $this->invalido();
        foreach (['ahorroInicial','aportesNetos','disponible'] as $k) {
            if (!array_key_exists($k,$d) || ($d[$k] !== null && !$this->moneda($d[$k], $k === 'disponible'))) $this->invalido();
        }
        if ($d['reservaConciliada'] && ($d['ahorroInicial'] === null || $d['aportesNetos'] === null)) $this->invalido();
        foreach ($d['contenido'] as $a) {
            if (!is_array($a) || !$this->id($a['id'] ?? null) || ($a['metaId'] ?? null) !== $meta
                || !$this->moneda($a['monto'] ?? null) || !in_array($a['tipo'] ?? null, ['saldo_inicial','normal','devolucion','reversion_aporte','compensacion_devolucion','ajuste_inicial_aumento','ajuste_inicial_disminucion'],true)
                || !is_string($a['fecha'] ?? null) || !preg_match('/\A\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{1,9})?\z/', $a['fecha'])) $this->invalido();
            foreach (['cuotaId','origenId'] as $k) if (!array_key_exists($k,$a) || ($a[$k] !== null && !$this->id($a[$k]))) $this->invalido();
            foreach (['descripcion','motivo','tipoOrigen'] as $k) if (!array_key_exists($k,$a) || ($a[$k] !== null && !is_string($a[$k]))) $this->invalido();
        }
        return $d;
    }

    public function operar(Request $r, int $meta, string $accion, array $datos, ?int $origen = null): array
    {
        $sufijo = match ($accion) {
            'aportar' => '/aportes', 'cancelar' => '/cancelacion', 'devolver' => '/devoluciones',
            'ajustar' => '/ajustes-ahorro-inicial',
            'revertir' => '/aportes/'.$origen.'/reversion', 'compensar' => '/aportes/'.$origen.'/compensacion',
            default => throw new \InvalidArgumentException('Operación inválida.'),
        };
        if (in_array($accion,['revertir','compensar'],true) && !$this->id($origen)) throw new \InvalidArgumentException('Origen inválido.');
        $d = $this->llamar($r, '/api/v1/metas/'.$meta.$sufijo, $datos);
        if (($d['tipo'] ?? null) !== ($accion === 'cancelar' ? 'meta' : 'aporte') || ($d['confirmado'] ?? null) !== true
            || !$this->id($d['movimientoId'] ?? null) || !is_bool($d['solicitudRepetida'] ?? null)
            || ($accion === 'cancelar' && $d['movimientoId'] !== $meta)) $this->invalido();
        return $d;
    }
}
