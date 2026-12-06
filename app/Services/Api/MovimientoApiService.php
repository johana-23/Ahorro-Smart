<?php
namespace App\Services\Api;

use Illuminate\Http\Request;
use Illuminate\Pagination\LengthAwarePaginator;
use RuntimeException;

/** Cliente del módulo: ninguna consulta o escritura a MySQL desde Laravel. */
final class MovimientoApiService
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    private function ruta(string $tipo, ?int $id = null): string
    {
        if (!in_array($tipo, ['ingresos', 'gastos'], true) || ($id !== null && ($id <= 0 || $id > 4294967295))) {
            throw new MovimientoApiException(404, 'NOT_FOUND', 'El movimiento no existe.');
        }
        return '/api/v1/'.$tipo.($id === null ? '' : '/'.$id);
    }

    private function llamar(Request $r, string $metodo, string $ruta, array $datos = [], array $esperados = [200]): mixed
    {
        $token = $r->session()->get('spring_auth.access_token');
        try {
            $respuesta = match ($metodo) {
                'GET' => $this->api->get($ruta, $token, $datos),
                'POST' => $this->api->post($ruta, $datos, $token),
                'PUT' => $this->api->put($ruta, $datos, $token),
                'DELETE' => $this->api->delete($ruta, $token),
            };
        } catch (RuntimeException $e) {
            throw new MovimientoApiException(503, 'API_NO_DISPONIBLE', 'No fue posible comunicarse con el servicio de movimientos.');
        }
        if (!in_array($respuesta->status(), $esperados, true)) {
            $status = $respuesta->status();
            $codigo = $respuesta->json('error');
            $mensajes = [
                'SALDO_NO_CONFIGURADO' => 'Configura el saldo inicial antes de registrar o modificar gastos.',
                'SALDO_INSUFICIENTE' => 'La operación supera tu saldo disponible o agrava un saldo negativo.',
                'SALDO_NO_CALCULABLE' => 'Aclara los movimientos históricos antes de realizar esta operación.',
                'IDEMPOTENCIA_CONFLICTO' => 'La clave ya fue utilizada con otros datos. Revisa el historial antes de iniciar una nueva solicitud.',
            ];
            $mensaje = match ($status) {
                400 => 'Verifica los campos, el monto, la fecha, la hora y la categoría.',
                401 => 'Tu sesión expiró o no es válida.',
                403 => 'No tienes permiso para esta operación.',
                404 => 'El movimiento no existe o ya no está disponible.',
                409 => $mensajes[is_string($codigo) ? $codigo : ''] ?? 'La operación no cumple las reglas financieras.',
                429 => 'Demasiadas solicitudes. Intenta más tarde.',
                default => 'No fue posible confirmar la respuesta del servicio de movimientos.',
            };
            throw new MovimientoApiException($status >= 400 && $status <= 599 ? $status : 502,
                is_string($codigo) ? $codigo : 'ERROR_API', $mensaje);
        }
        return $respuesta->status() === 204 ? null : $respuesta->json();
    }

    private function invalido(): never
    {
        throw new MovimientoApiException(502, 'RESPUESTA_INVALIDA', 'La respuesta del servicio de movimientos no es válida.');
    }

    private function identidad(Request $r, mixed $data): void
    {
        if (!is_array($data) || !is_int($data['usuarioId'] ?? null) || $data['usuarioId'] !== $r->session()->get('spring_auth.user_id')) $this->invalido();
    }

    private function importe(mixed $n, bool $negativo = false): bool
    {
        return is_string($n) && preg_match($negativo ? '/\A-?[0-9]+(?:\.[0-9]{1,2})?\z/' : '/\A[0-9]{1,10}(?:\.[0-9]{1,2})?\z/', $n) === 1;
    }

    private function fecha(mixed $s): bool
    {
        return is_string($s) && preg_match('/\A(\d{4})-(\d{2})-(\d{2})\z/', $s, $m) && checkdate((int)$m[2], (int)$m[3], (int)$m[1]);
    }

    private function hora(mixed $s): bool
    {
        return is_string($s) && preg_match('/\A(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,6})?)?\z/', $s) === 1;
    }

    private function movimiento(Request $r, string $tipo, mixed $m, ?int $id = null): array
    {
        $this->identidad($r, $m);
        $sufijo = $tipo === 'ingresos' ? 'Ingreso' : 'Gasto';
        if (!is_int($m['id'] ?? null) || $m['id'] <= 0 || ($id !== null && $m['id'] !== $id)
            || !$this->importe($m['monto'] ?? null) || !$this->fecha($m['fecha'.$sufijo] ?? null)
            || !array_key_exists('hora'.$sufijo, $m) || ($m['hora'.$sufijo] !== null && !$this->hora($m['hora'.$sufijo]))
            || !array_key_exists('descripcion', $m) || ($m['descripcion'] !== null && !is_string($m['descripcion']))) $this->invalido();
        if ($tipo === 'ingresos') {
            if (!array_key_exists('origenIngreso', $m) || ($m['origenIngreso'] !== null && !is_string($m['origenIngreso']))) $this->invalido();
        } elseif (!in_array($m['tipoGasto'] ?? null, ['fijo', 'variable'], true) || !array_key_exists('categoriaId', $m)
            || ($m['categoriaId'] !== null && (!is_int($m['categoriaId']) || $m['categoriaId'] <= 0))
            || !is_string($m['categoriaNombre'] ?? null)) $this->invalido();
        return $m;
    }

    public function listar(Request $r, string $tipo): LengthAwarePaginator
    {
        $page = filter_var($r->query('page', 1), FILTER_VALIDATE_INT, ['options' => ['min_range' => 1, 'max_range' => 214748365]]);
        if ($page === false) throw new MovimientoApiException(400, 'BAD_REQUEST', 'Página inválida.');
        $data = $this->llamar($r, 'GET', $this->ruta($tipo), ['page' => $page-1, 'size' => 10]);
        $this->identidad($r, $data);
        if (!is_array($data['contenido'] ?? null) || !array_is_list($data['contenido']) || count($data['contenido']) > 10
            || ($data['pagina'] ?? null) !== $page-1 || ($data['tamano'] ?? null) !== 10
            || !is_int($data['totalElementos'] ?? null) || $data['totalElementos'] < 0) $this->invalido();
        $items = array_map(fn($m) => $this->movimiento($r, $tipo, $m), $data['contenido']);
        return new LengthAwarePaginator($items, $data['totalElementos'], 10, $page, ['path' => route('movimientos.index'), 'query' => ['tab' => $tipo]]);
    }

    public function consultar(Request $r, string $tipo, int $id): array
    {
        return $this->movimiento($r, $tipo, $this->llamar($r, 'GET', $this->ruta($tipo, $id)), $id);
    }

    public function categorias(Request $r): array
    {
        $data = $this->llamar($r, 'GET', '/api/v1/categorias');
        if (!is_array($data) || !array_is_list($data)) $this->invalido();
        foreach ($data as $c) {
            if (!is_array($c) || !is_int($c['id'] ?? null) || $c['id'] <= 0 || !is_string($c['nombreCategoria'] ?? null)) $this->invalido();
        }
        return $data;
    }

    public function saldo(Request $r): array
    {
        $data = $this->llamar($r, 'GET', '/api/v1/saldo-inicial');
        $this->identidad($r, $data);
        if (!is_string($data['nombreUsuario'] ?? null) || !array_key_exists('montoInicialVigente', $data) || !array_key_exists('saldoActual', $data)
            || !array_key_exists('fechaReferencia', $data) || ($data['fechaReferencia'] !== null && !$this->fecha($data['fechaReferencia']))
            || !array_key_exists('fechaHoraReferencia', $data)
            || ($data['fechaHoraReferencia'] !== null && (!is_string($data['fechaHoraReferencia']) || !preg_match('/\A(\d{4}-\d{2}-\d{2})T((?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,6})?)?)\z/', $data['fechaHoraReferencia'], $partes) || $partes[1] !== $data['fechaReferencia']))
            || ($data['saldoActual'] !== null && (!is_numeric($data['saldoActual']) || !is_finite((float)$data['saldoActual'])))
            || ($data['montoInicialVigente'] !== null && (!is_numeric($data['montoInicialVigente']) || !is_finite((float)$data['montoInicialVigente']) || $data['montoInicialVigente'] < 0))) $this->invalido();
        if ($data['montoInicialVigente'] === null) {
            if ($data['fechaReferencia'] !== null || $data['fechaHoraReferencia'] !== null || $data['saldoActual'] !== null) $this->invalido();
        } elseif ($data['fechaReferencia'] === null) $this->invalido();
        return $data;
    }

    public function registrar(Request $r, string $tipo, array $datos): array
    {
        $data = $this->llamar($r, 'POST', $this->ruta($tipo), $datos, [200, 201]);
        $this->identidad($r, $data);
        if (($data['tipo'] ?? null) !== ($tipo === 'ingresos' ? 'ingreso' : 'gasto') || ($data['confirmado'] ?? null) !== true
            || !is_bool($data['solicitudRepetida'] ?? null) || !is_int($data['movimientoId'] ?? null) || $data['movimientoId'] <= 0) $this->invalido();
        return $data;
    }

    public function actualizar(Request $r, string $tipo, int $id, array $datos): array
    {
        return $this->movimiento($r, $tipo, $this->llamar($r, 'PUT', $this->ruta($tipo, $id), $datos), $id);
    }

    public function eliminar(Request $r, string $tipo, int $id): void
    {
        $this->llamar($r, 'DELETE', $this->ruta($tipo, $id), [], [204]);
    }
}
