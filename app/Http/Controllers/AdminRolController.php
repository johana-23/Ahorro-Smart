<?php

namespace App\Http\Controllers;

use App\Services\Api\SpringBootApiClient;
use App\Support\NavegacionRbac;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Log;
use Illuminate\Support\Facades\Validator;
use RuntimeException;

final class AdminRolController extends Controller
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    public function index(Request $request)
    {
        return $this->consultar($request, 'get', '/api/v1/admin/roles', [], function (mixed $datos) use ($request) {
            if (!is_array($datos) || !array_is_list($datos)) return $this->error(502, 'La respuesta de roles no es válida.');
            $roles = [];
            $codigos = [];
            foreach ($datos as $dato) {
                $rol = $this->rol($dato);
                if ($rol === null || isset($roles[$rol['id']]) || isset($codigos[$rol['codigo']])) return $this->error(502, 'La respuesta de roles no es válida.');
                $roles[$rol['id']] = $rol;
                $codigos[$rol['codigo']] = true;
            }
            $puedeCrear = NavegacionRbac::permite($request->attributes->get('spring_identity'), 'ADM_ROLES_GESTIONAR');
            return response()->view('admin.roles.index', compact('roles','puedeCrear'))->header('Cache-Control','no-store');
        });
    }

    public function create()
    {
        return response()->view('admin.roles.create')->header('Cache-Control','no-store');
    }

    public function show(Request $request, string $id)
    {
        $id = $this->id($id);
        if ($id === null) return $this->error(404, 'El rol no existe.');
        return $this->consultar($request, 'get', '/api/v1/admin/roles/'.$id, [], function (mixed $datos) use ($request,$id) {
            $rol = $this->rol($datos);
            if ($rol === null || $rol['id'] !== $id) return $this->error(502, 'La respuesta del rol no es válida.');
            $identidad = $request->attributes->get('spring_identity');
            $puedeEditar = !$rol['protegido'] && NavegacionRbac::permite($identidad, 'ADM_ROLES_GESTIONAR', ...array_column($rol['permisos'],'codigo'));
            $rolPropio = in_array($rol['codigo'], array_column($identidad['roles'],'codigo'), true);
            return response()->view('admin.roles.show', compact('rol','puedeEditar','rolPropio'))->header('Cache-Control','no-store');
        });
    }

    public function store(Request $request)
    {
        $v = Validator::make($request->only('codigo','nombre','descripcion','motivo'), [
            'codigo'=>['required','string','max:50','regex:/^[A-Z][A-Z0-9_]*$/D'],
            'nombre'=>['required','string','max:100'], 'descripcion'=>['nullable','string','max:255'],
            'motivo'=>['required','string','max:255'],
        ]);
        if ($v->fails()) return $this->error(400, 'Código, nombre, descripción o motivo inválidos.');
        $f = $v->validated();
        if (in_array($f['codigo'], ['ADMINISTRADOR','USUARIO'], true)) return $this->error(409, 'El código pertenece a un rol protegido.');
        $payload = ['codigo'=>$f['codigo'], 'nombre'=>$f['nombre'], 'descripcion'=>$f['descripcion'] ?? null, 'motivo'=>$f['motivo']];
        return $this->consultar($request, 'post', '/api/v1/admin/roles', $payload, function (mixed $datos) use ($request,$payload) {
            $rol = $this->rol($datos);
            if ($rol === null || $rol['codigo'] !== $payload['codigo'] || $rol['nombre'] !== $payload['nombre']
                || $rol['descripcion'] !== $this->descripcion($payload['descripcion']) || !$rol['activo'] || $rol['protegido'] || $rol['permisos'] !== []) return $this->incierto();
            return $this->confirmar($request, $rol['id'], 'Rol creado correctamente.');
        });
    }

    public function update(Request $request, string $id)
    {
        $id = $this->id($id);
        if ($id === null) return $this->error(404, 'El rol no existe.');
        $v = Validator::make($request->only('nombre','descripcion','activo','motivo'), [
            'nombre'=>['sometimes','required','string','max:100'], 'descripcion'=>['sometimes','nullable','string','max:255'],
            'activo'=>['sometimes','required','in:0,1'], 'motivo'=>['required','string','max:255'],
        ]);
        if ($v->fails()) return $this->error(400, 'Nombre, descripción, estado o motivo inválidos.');
        $f = $v->validated();
        $payload = ['motivo'=>$f['motivo']];
        if (array_key_exists('nombre',$f)) $payload['nombre'] = $f['nombre'];
        // En el contrato Java null significa conservar la descripción; una cadena vacía la limpia.
        if (array_key_exists('descripcion',$f)) $payload['descripcion'] = $f['descripcion'] ?? '';
        if (array_key_exists('activo',$f)) $payload['activo'] = (string)$f['activo'] === '1';
        if (count($payload) === 1) return $this->error(400, 'Debes indicar al menos un campo para modificar.');
        return $this->consultar($request, 'patch', '/api/v1/admin/roles/'.$id, $payload, function (mixed $datos) use ($request,$id,$payload) {
            $rol = $this->rol($datos);
            if ($rol === null || $rol['id'] !== $id || $rol['protegido']
                || (isset($payload['nombre']) && $rol['nombre'] !== $payload['nombre'])
                || (array_key_exists('descripcion',$payload) && $rol['descripcion'] !== $this->descripcion($payload['descripcion']))
                || (isset($payload['activo']) && $rol['activo'] !== $payload['activo'])) return $this->incierto();
            return $this->confirmar($request, $id, 'Rol actualizado correctamente.');
        });
    }

    private function consultar(Request $request, string $metodo, string $ruta, array $payload, callable $ok)
    {
        $token = $request->session()->get('spring_auth.access_token');
        if (!is_string($token) || $token === '') return $this->sesionInvalida($request);
        $esCambio = $metodo !== 'get';
        try {
            $r = match ($metodo) {
                'get'=>$this->api->get($ruta,$token),
                'post'=>$this->api->post($ruta,$payload,$token),
                'patch'=>$this->api->patch($ruta,$payload,$token),
            };
        } catch (RuntimeException $e) {
            Log::warning('Administración de roles: API no disponible', ['exception'=>get_class($e)]);
            return $esCambio ? $this->incierto(503) : $this->error(503,'El servicio de roles no está disponible.');
        }
        if ($r->status() === ($metodo === 'post' ? 201 : 200)) return $ok($r->json());
        return match ($r->status()) {
            401=>$this->sesionInvalida($request),
            403=>$this->error(403,'No tienes autorización para realizar esta operación.'),
            404=>$this->error(404,'El rol no existe.'),
            400,422=>$this->error(400,'La solicitud no es válida.'),
            409=>$this->error(409,'El cambio no está permitido por las reglas de administración. Consulta el estado actual.'),
            429=>$this->error(429,'Demasiadas solicitudes. Intenta más tarde.'),
            503=>$esCambio ? $this->incierto(503) : $this->error(503,'El servicio de roles no está disponible.'),
            default=>$esCambio ? $this->incierto() : $this->error(502,'No fue posible consultar los roles.'),
        };
    }

    private function confirmar(Request $request, int $id, string $mensaje)
    {
        $destino = NavegacionRbac::permite($request->attributes->get('spring_identity'),'ADM_ROLES_LEER')
            ? redirect()->route('admin.roles.show',$id) : redirect()->route('admin.roles.create');
        return $destino->with('status',$mensaje)->header('Cache-Control','no-store');
    }

    private function id(string $id): ?int
    {
        $valor = filter_var($id,FILTER_VALIDATE_INT,['options'=>['min_range'=>1]]);
        return $valor === false ? null : $valor;
    }

    private function descripcion(?string $valor): ?string
    {
        return $valor === null || trim($valor) === '' ? null : trim($valor);
    }

    private function rol(mixed $d): ?array
    {
        return \App\Support\DatosRbac::rol($d);
    }

    private function incierto(int $status = 502)
    {
        return $this->error($status,'No fue posible confirmar el cambio. Consulta el estado antes de reintentar.');
    }

    private function sesionInvalida(Request $request)
    {
        $request->session()->invalidate();
        $request->session()->regenerateToken();
        return redirect()->route('login')->withErrors(['email'=>'Tu sesión expiró o no es válida.'])->header('Cache-Control','no-store');
    }

    private function error(int $status,string $mensaje)
    {
        return response()->view('admin.roles.error',compact('mensaje'),$status)->header('Cache-Control','no-store');
    }
}
