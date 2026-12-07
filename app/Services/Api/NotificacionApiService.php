<?php

namespace App\Services\Api;

use Illuminate\Http\Request;
use Illuminate\Pagination\LengthAwarePaginator;
use RuntimeException;

/** Cliente HTTP de notificaciones: nunca consulta las tablas de MySQL. */
final class NotificacionApiService
{
    private const RUTA = '/api/v1/notificaciones';
    public function __construct(private readonly SpringBootApiClient $api) {}

    private function llamar(Request $r, string $metodo, string $ruta, array $datos = []): array
    {
        $token = $r->session()->get('spring_auth.access_token');
        if (!is_string($token) || $token === '') {
            throw new MovimientoApiException(401, 'UNAUTHORIZED', 'Tu sesión no es válida.');
        }
        try {
            $res = match ($metodo) {
                'GET' => $this->api->get($ruta, $token, $datos),
                'POST' => $this->api->post($ruta, $datos, $token),
                'PUT' => $this->api->put($ruta, $datos, $token),
            };
        } catch (RuntimeException $e) {
            throw new MovimientoApiException(503, 'API_NO_DISPONIBLE', 'El servicio de notificaciones no está disponible.');
        }
        if ($res->status() !== 200) {
            $status = $res->status();
            throw new MovimientoApiException($status >= 400 && $status <= 599 ? $status : 502, 'ERROR_API', match ($status) {
                400 => 'Verifica los datos de la solicitud.',
                401 => 'Tu sesión expiró o no es válida.',
                403 => 'No tienes permiso para esta operación.',
                404 => 'La notificación no existe o ya no está disponible.',
                429 => 'Demasiadas solicitudes. Intenta más tarde.',
                default => 'No fue posible confirmar la operación. Consulta el estado antes de reintentar.',
            });
        }
        $d = $res->json();
        $this->identidad($r, $d);
        return $d;
    }

    private function invalido(): never
    {
        throw new MovimientoApiException(502, 'RESPUESTA_INVALIDA', 'La respuesta del servicio de notificaciones no es válida.');
    }

    private function identidad(Request $r, mixed $d): void
    {
        if (!is_array($d) || !is_int($d['usuarioId'] ?? null) || $d['usuarioId'] <= 0
            || $d['usuarioId'] !== $r->session()->get('spring_auth.user_id')) $this->invalido();
    }

    private function fecha(mixed $s): bool
    {
        return is_string($s) && preg_match('/\A(\d{4})-(\d{2})-(\d{2})T(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,9})?)?\z/', $s, $m)
            && checkdate((int)$m[2], (int)$m[3], (int)$m[1]);
    }

    private function notificacion(Request $r, mixed $d, ?int $id = null): array
    {
        $this->identidad($r, $d);
        if (!is_int($d['id'] ?? null) || $d['id'] < 1 || $d['id'] > 4294967295
            || ($id !== null && $d['id'] !== $id)
            || !is_string($d['mensaje'] ?? null) || trim($d['mensaje']) === ''
            || !in_array($d['tipoNotificacion'] ?? null, ['recordatorio','progreso','alerta','meta_alcanzada'], true)
            || !in_array($d['estado'] ?? null, ['leida','no_leida'], true)
            || !$this->fecha($d['fechaEnvio'] ?? null)) $this->invalido();
        return $d;
    }

    public function listar(Request $r, ?string $estado, int $pagina): LengthAwarePaginator
    {
        $q = ['pagina'=>$pagina-1,'tamano'=>15];
        if ($estado !== null) $q['estado'] = $estado;
        $d = $this->llamar($r, 'GET', self::RUTA, $q);
        if (($d['pagina'] ?? null) !== $pagina-1 || ($d['tamano'] ?? null) !== 15
            || !is_int($d['totalElementos'] ?? null) || $d['totalElementos'] < 0
            || !is_int($d['totalPaginas'] ?? null) || $d['totalPaginas'] !== (int)ceil($d['totalElementos']/15)
            || !is_array($d['contenido'] ?? null) || !array_is_list($d['contenido'])
            || count($d['contenido']) > 15) $this->invalido();
        $filas = [];
        foreach ($d['contenido'] as $item) {
            $n = $this->notificacion($r, $item);
            if ($estado !== null && $n['estado'] !== $estado) $this->invalido();
            $filas[] = $n;
        }
        return new LengthAwarePaginator($filas, $d['totalElementos'], 15, $pagina,
            ['path'=>route('notificaciones.index'), 'query'=>$estado === null ? [] : ['estado'=>$estado]]);
    }

    public function contar(Request $r): int
    {
        $d = $this->llamar($r, 'GET', self::RUTA.'/no-leidas');
        if (!is_int($d['noLeidas'] ?? null) || $d['noLeidas'] < 0) $this->invalido();
        return $d['noLeidas'];
    }

    public function marcarLeida(Request $r, int $id): void
    {
        if ($id < 1 || $id > 4294967295) throw new MovimientoApiException(404,'NOT_FOUND','La notificación no existe.');
        $d = $this->notificacion($r, $this->llamar($r,'POST',self::RUTA.'/'.$id.'/leida'), $id);
        if ($d['estado'] !== 'leida') $this->invalido();
    }

    public function preferencias(Request $r, ?array $datos = null): array
    {
        $d = $this->llamar($r, $datos === null ? 'GET' : 'PUT', self::RUTA.'/preferencias', $datos ?? []);
        if (!is_bool($d['configurada'] ?? null) || !is_bool($d['habilitado'] ?? null)
            || !in_array($d['frecuencia'] ?? null, ['diaria','semanal','mensual'], true)
            || !is_string($d['horaPreferida'] ?? null) || !preg_match('/\A(?:[01]\d|2[0-3]):[0-5]\d\z/', $d['horaPreferida'])
            || !array_key_exists('fechaUltimaGeneracion', $d)
            || ($d['fechaUltimaGeneracion'] !== null && !$this->fecha($d['fechaUltimaGeneracion']))
            || (!$d['configurada'] && ($d['habilitado'] || $d['fechaUltimaGeneracion'] !== null))) $this->invalido();
        if ($datos !== null) {
            if (!$d['configurada']) $this->invalido();
            foreach ($datos as $campo=>$valor) if ($d[$campo] !== $valor) $this->invalido();
        }
        return $d;
    }
}
