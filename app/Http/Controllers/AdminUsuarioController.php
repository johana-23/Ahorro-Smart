<?php

namespace App\Http\Controllers;

use App\Services\Api\SpringBootApiClient;
use App\Support\NavegacionRbac;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Log;
use Illuminate\Support\Facades\Validator;
use RuntimeException;

final class AdminUsuarioController extends Controller
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    public function index(Request $request)
    {
        $v = Validator::make($request->query(), [
            'busqueda' => ['nullable','string','max:255'],
            'activo' => ['nullable','in:0,1'],
            'rol' => ['nullable','string','max:50','regex:/^[A-Za-z][A-Za-z0-9_]*$/D'],
            'pagina' => ['nullable','integer','min:1','max:107374183'],
        ]);
        if ($v->fails()) return $this->error(400, 'Filtros o página inválidos.');
        $f = $v->validated();
        $filtros = ['busqueda' => trim($f['busqueda'] ?? ''), 'activo' => $f['activo'] ?? '',
            'rol' => strtoupper(trim($f['rol'] ?? ''))];
        $pagina = (int)($f['pagina'] ?? 1);
        $query = ['busqueda' => $filtros['busqueda'], 'rol' => $filtros['rol'], 'pagina' => $pagina, 'tamano' => 20];
        if ($filtros['activo'] !== '') $query['activo'] = (string)$filtros['activo'] === '1' ? 'true' : 'false';
        return $this->consultar($request, '/api/v1/admin/usuarios', $query, function (mixed $datos) use ($filtros, $pagina) {
            if (!is_array($datos) || ($datos['pagina'] ?? null) !== $pagina || ($datos['tamano'] ?? null) !== 20
                || !is_int($datos['total'] ?? null) || $datos['total'] < 0 || !is_array($datos['items'] ?? null)
                || !array_is_list($datos['items']) || count($datos['items']) > min(20, $datos['total'])) {
                return $this->error(502, 'La respuesta de usuarios no es válida.');
            }
            $usuarios = [];
            foreach ($datos['items'] as $item) {
                $usuario = $this->usuario($item);
                if ($usuario === null || isset($usuarios[$usuario['id']])) return $this->error(502, 'La respuesta de usuarios no es válida.');
                $usuarios[$usuario['id']] = $usuario;
            }
            $total = $datos['total'];
            $paginas = intdiv($total, 20) + ($total % 20 !== 0 ? 1 : 0);
            return response()->view('admin.usuarios.index', compact('usuarios','filtros','pagina','total','paginas'))
                ->header('Cache-Control','no-store');
        });
    }

    public function show(Request $request, string $id)
    {
        $id = $this->id($id);
        if ($id === null) return $this->error(404, 'La cuenta no existe.');
        return $this->consultar($request, '/api/v1/admin/usuarios/'.$id, [], function (mixed $datos) use ($request,$id) {
            $usuario = $this->usuario($datos);
            if ($usuario === null || $usuario['id'] !== $id) return $this->error(502, 'La respuesta de usuario no es válida.');
            $identidad = $request->attributes->get('spring_identity');
            $esAdminBase = in_array('ADMINISTRADOR', array_column($identidad['roles'], 'codigo'), true);
            $objetivoAdmin = in_array('ADMINISTRADOR', array_column($usuario['roles'], 'codigo'), true);
            $puedeCambiar = NavegacionRbac::permite($identidad,'ADM_USUARIOS_ESTADO')
                && $identidad['userId'] !== $id && ($esAdminBase || !$objetivoAdmin);
            return response()->view('admin.usuarios.show', compact('usuario','puedeCambiar'))->header('Cache-Control','no-store');
        });
    }

    public function estado(Request $request, string $id)
    {
        $id = $this->id($id);
        if ($id === null) return $this->error(404, 'La cuenta no existe.');
        $identidad = $request->attributes->get('spring_identity');
        if ($identidad['userId'] === $id) return $this->error(403, 'No puedes cambiar el estado de tu propia cuenta.');
        $v = Validator::make($request->only('activo','motivo'), [
            'activo' => ['required','in:0,1'], 'motivo' => ['required','string','max:255'],
        ]);
        if ($v->fails()) return $this->error(400, 'El estado y el motivo son obligatorios y deben ser válidos.');
        $f = $v->validated();
        $datos = ['activo' => (string)$f['activo'] === '1', 'motivo' => trim($f['motivo'])];
        if ($datos['motivo'] === '') return $this->error(400, 'El motivo es obligatorio.');
        return $this->consultar($request, '/api/v1/admin/usuarios/'.$id.'/estado', [], function (mixed $respuesta) use ($id,$datos,$identidad) {
            $usuario = $this->usuario($respuesta);
            if ($usuario === null || $usuario['id'] !== $id || $usuario['activo'] !== $datos['activo']) {
                return $this->error(502, 'No fue posible confirmar el cambio. Consulta el estado antes de reintentar.');
            }
            $destino = NavegacionRbac::permite($identidad,'ADM_USUARIOS_LEER')
                ? redirect()->route('admin.usuarios.show', $id) : redirect()->route('cuenta.edit');
            return $destino->with('status','Estado confirmado correctamente.')->header('Cache-Control','no-store');
        }, $datos);
    }

    private function consultar(Request $request, string $ruta, array $query, callable $ok, ?array $cambio = null)
    {
        $token = $request->session()->get('spring_auth.access_token');
        if (!is_string($token) || $token === '') return $this->sesionInvalida($request);
        try {
            $r = $cambio === null ? $this->api->get($ruta,$token,$query) : $this->api->patch($ruta,$cambio,$token);
        } catch (RuntimeException $e) {
            Log::warning('Administración de usuarios: API no disponible', ['exception'=>get_class($e)]);
            return $this->error(503, $cambio === null ? 'El servicio de usuarios no está disponible.' : 'No fue posible confirmar el cambio. Consulta el estado antes de reintentar.');
        }
        return match ($r->status()) {
            200 => $ok($r->json()),
            401 => $this->sesionInvalida($request),
            403 => $this->error(403, 'No tienes autorización para realizar esta operación.'),
            404 => $this->error(404, 'La cuenta no existe.'),
            400,422 => $this->error(400, 'La solicitud no es válida.'),
            409 => $this->error(409, 'El cambio no está permitido por las reglas de administración. Consulta el estado actual.'),
            429 => $this->error(429, 'Demasiadas solicitudes. Intenta más tarde.'),
            503 => $this->error(503, $cambio === null ? 'El servicio de usuarios no está disponible.' : 'No fue posible confirmar el cambio. Consulta el estado antes de reintentar.'),
            default => $this->error(502, $cambio === null ? 'No fue posible consultar los usuarios.' : 'No fue posible confirmar el cambio. Consulta el estado antes de reintentar.'),
        };
    }

    private function id(string $id): ?int
    {
        $valor = filter_var($id, FILTER_VALIDATE_INT, ['options'=>['min_range'=>1]]);
        return $valor === false ? null : $valor;
    }

    private function usuario(mixed $d): ?array
    {
        return \App\Support\DatosRbac::usuario($d);
    }

    private function sesionInvalida(Request $request)
    {
        $request->session()->invalidate();
        $request->session()->regenerateToken();
        return redirect()->route('login')->withErrors(['email'=>'Tu sesión expiró o no es válida.'])->header('Cache-Control','no-store');
    }

    private function error(int $status, string $mensaje)
    {
        return response()->view('admin.usuarios.error',compact('mensaje'),$status)->header('Cache-Control','no-store');
    }
}
