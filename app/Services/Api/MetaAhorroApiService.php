<?php

namespace App\Services\Api;

use Illuminate\Http\Client\Response;
use Illuminate\Http\Request;
use Illuminate\Http\UploadedFile;
use Illuminate\Pagination\LengthAwarePaginator;
use RuntimeException;

/** Laravel es cliente de la API; no accede a tablas financieras. */
final class MetaAhorroApiService
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    private function ruta(?int $id = null): string
    {
        if ($id !== null && ($id < 1 || $id > 4294967295)) {
            throw new MovimientoApiException(404, 'NOT_FOUND', 'La meta no existe.');
        }
        return '/api/v1/metas'.($id === null ? '' : '/'.$id);
    }

    private function llamar(Request $r, string $metodo, string $ruta, array $datos = [], array $esperados = [200], ?UploadedFile $imagen = null): Response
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
                'IMAGEN_POST' => $this->api->subirImagen($ruta, $imagen, $token),
                'IMAGEN_GET' => $this->api->obtenerImagen($ruta, $token),
            };
        } catch (RuntimeException $e) {
            throw new MovimientoApiException(503, 'API_NO_DISPONIBLE', 'El servicio de metas no está disponible.');
        }
        if (!in_array($res->status(), $esperados, true)) {
            $status = $res->status();
            $codigo = $res->json('error');
            $codigo = is_string($codigo) ? $codigo : 'ERROR_API';
            $mensaje = match ($status) {
                400 => 'Verifica los datos de la meta o el formato de la imagen.',
                401 => 'Tu sesión expiró o no es válida.',
                403 => 'No tienes permiso para esta operación.',
                404 => 'La meta o imagen no existe o ya no está disponible.',
                409 => match ($codigo) {
                    'PLAN_ACTIVO' => 'El cambio requiere revisar y versionar el plan activo.',
                    'OBJETIVO_INFERIOR_RESERVA' => 'El objetivo no puede ser inferior al ahorro reservado.',
                    'META_NO_ACTIVA' => 'Solo se pueden editar metas en progreso.',
                    'IDEMPOTENCIA_CONFLICTO' => 'La clave ya fue utilizada con otros datos. Revisa tus metas antes de crear otra.',
                    default => 'La operación no cumple las reglas de la meta.',
                },
                413 => 'La imagen no puede pesar más de 2 MB.',
                429 => 'Demasiadas solicitudes. Intenta más tarde.',
                default => 'No fue posible confirmar la respuesta del servicio de metas.',
            };
            throw new MovimientoApiException($status >= 400 && $status <= 599 ? $status : 502, $codigo, $mensaje);
        }
        return $res;
    }

    private function invalido(): never
    {
        throw new MovimientoApiException(502, 'RESPUESTA_INVALIDA', 'La respuesta del servicio de metas no es válida.');
    }

    private function identidad(Request $r, mixed $datos): void
    {
        if (!is_array($datos) || !is_int($datos['usuarioId'] ?? null) || $datos['usuarioId'] !== $r->session()->get('spring_auth.user_id')) $this->invalido();
    }

    private function fecha(mixed $s): bool
    {
        return is_string($s) && preg_match('/\A(\d{4})-(\d{2})-(\d{2})\z/', $s, $m) && checkdate((int)$m[2], (int)$m[3], (int)$m[1]);
    }

    private function meta(Request $r, mixed $m, ?int $id = null): array
    {
        $this->identidad($r, $m);
        if (!is_int($m['id'] ?? null) || $m['id'] < 1 || $m['id'] > 4294967295 || ($id !== null && $m['id'] !== $id)
            || !is_string($m['nombreMeta'] ?? null) || trim($m['nombreMeta']) === ''
            || !is_int($m['plazoMeses'] ?? null) || $m['plazoMeses'] < 1 || $m['plazoMeses'] > 120
            || !$this->fecha($m['fechaInicio'] ?? null) || !$this->fecha($m['fechaLimite'] ?? null)
            || !in_array($m['estadoMeta'] ?? null, ['en_progreso', 'cumplida', 'cancelada'], true)
            || !is_bool($m['tieneImagen'] ?? null)
            || !(is_int($m['progreso'] ?? null) || is_float($m['progreso'] ?? null))
            || !is_finite((float)$m['progreso']) || $m['progreso'] < 0 || $m['progreso'] > 100) $this->invalido();
        foreach (['montoActual', 'montoObjetivo', 'montoPendiente'] as $campo) {
            if (!is_string($m[$campo] ?? null) || !preg_match('/\A[0-9]{1,10}(?:\.[0-9]{1,2})?\z/', $m[$campo])) $this->invalido();
        }
        return $m;
    }

    public function listar(Request $r): LengthAwarePaginator
    {
        $page = filter_var($r->query('page', 1), FILTER_VALIDATE_INT, ['options' => ['min_range' => 1, 'max_range' => 214748365]]);
        if ($page === false) throw new MovimientoApiException(400, 'BAD_REQUEST', 'Página inválida.');
        $data = $this->llamar($r, 'GET', $this->ruta(), ['page' => $page-1, 'size' => 10])->json();
        $this->identidad($r, $data);
        if (!is_array($data['contenido'] ?? null) || !array_is_list($data['contenido']) || count($data['contenido']) > 10
            || ($data['pagina'] ?? null) !== $page-1 || ($data['tamano'] ?? null) !== 10
            || !is_int($data['totalElementos'] ?? null) || $data['totalElementos'] < 0) $this->invalido();
        return new LengthAwarePaginator(array_map(fn($m) => $this->meta($r, $m), $data['contenido']), $data['totalElementos'], 10, $page, ['path' => route('metas.index')]);
    }

    public function consultar(Request $r, int $id): array
    {
        return $this->meta($r, $this->llamar($r, 'GET', $this->ruta($id))->json(), $id);
    }

    public function registrar(Request $r, array $datos): array
    {
        $data = $this->llamar($r, 'POST', $this->ruta(), $datos, [200, 201])->json();
        $this->identidad($r, $data);
        if (($data['tipo'] ?? null) !== 'meta' || ($data['confirmado'] ?? null) !== true
            || !is_bool($data['solicitudRepetida'] ?? null) || !is_int($data['movimientoId'] ?? null)
            || $data['movimientoId'] < 1 || $data['movimientoId'] > 4294967295) $this->invalido();
        return $data;
    }

    public function actualizar(Request $r, int $id, array $datos): array
    {
        return $this->meta($r, $this->llamar($r, 'PUT', $this->ruta($id), $datos)->json(), $id);
    }

    public function guardarImagen(Request $r, int $id, UploadedFile $imagen): void
    {
        $this->llamar($r, 'IMAGEN_POST', $this->ruta($id).'/imagen', [], [204], $imagen);
    }

    public function imagen(Request $r, int $id): Response
    {
        $res = $this->llamar($r, 'IMAGEN_GET', $this->ruta($id).'/imagen');
        if (!in_array($res->header('Content-Type'), ['image/jpeg', 'image/png', 'image/webp'], true)
            || $res->body() === '' || strlen($res->body()) > 2097152) $this->invalido();
        return $res;
    }
}
