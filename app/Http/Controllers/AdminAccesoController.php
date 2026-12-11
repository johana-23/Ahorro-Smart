<?php

namespace App\Http\Controllers;

use App\Services\Api\SpringBootApiClient;
use App\Support\DatosRbac;
use App\Support\NavegacionRbac;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Log;
use Illuminate\Support\Facades\Validator;
use RuntimeException;

final class AdminAccesoController extends Controller
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    public function catalogo(Request $request)
    {
        return $this->consultar($request, '/api/v1/admin/permisos', function (mixed $datos) {
            $permisos = DatosRbac::catalogo($datos, 'permiso');
            if ($permisos === null) return $this->error(502, 'El catálogo de permisos no es válido.');
            return response()->view('admin.acceso.catalogo', compact('permisos'))->header('Cache-Control','no-store');
        });
    }

    public function editarPermisos(Request $request, string $id)
    {
        $id = $this->id($id);
        if ($id === null) return $this->error(404,'El rol no existe.');
        $identidad = $request->attributes->get('spring_identity');
        return $this->consultar($request, '/api/v1/admin/roles/'.$id, function (mixed $datos) use ($request,$id,$identidad) {
            $rol = DatosRbac::rol($datos);
            if ($rol === null || $rol['id'] !== $id) return $this->error(502,'La respuesta del rol no es válida.');
            if ($rol['protegido'] || in_array($rol['codigo'],array_column($identidad['roles'],'codigo'),true)
                || !NavegacionRbac::permite($identidad,...array_column($rol['permisos'],'codigo'))) {
                return $this->error(403,'No puedes gestionar los permisos de este rol.');
            }
            return $this->consultar($request, '/api/v1/admin/permisos', function (mixed $datos) use ($rol,$identidad) {
                $catalogo = DatosRbac::catalogo($datos,'permiso');
                if ($catalogo === null) return $this->error(502,'El catálogo de permisos no es válido.');
                $actuales = array_column($rol['permisos'],'id');
                foreach ($rol['permisos'] as $p) {
                    if (($catalogo[$p['id']]['codigo'] ?? null) !== $p['codigo']) return $this->error(502,'Los permisos actuales no coinciden con el catálogo.');
                }
                $opciones = array_filter($catalogo, fn ($p)=>NavegacionRbac::permite($identidad,$p['codigo']));
                return response()->view('admin.acceso.permisos',compact('rol','actuales','opciones'))->header('Cache-Control','no-store');
            });
        });
    }

    public function guardarPermisos(Request $request, string $id)
    {
        $id = $this->id($id);
        if ($id === null) return $this->error(404,'El rol no existe.');
        $payload = $this->seleccion($request,'permisoIds',23);
        if ($payload === null) return $this->error(400,'Selección, motivo o confirmación inválidos.');
        return $this->consultar($request, '/api/v1/admin/roles/'.$id.'/permisos', function (mixed $datos) use ($request,$id,$payload) {
            $rol = DatosRbac::rol($datos);
            if ($rol === null || $rol['id'] !== $id || $rol['protegido'] || !$this->iguales(array_column($rol['permisos'],'id'),$payload['permisoIds'])) return $this->incierto();
            $ruta = NavegacionRbac::permite($request->attributes->get('spring_identity'),'ADM_ROLES_LEER')
                ? redirect()->route('admin.roles.show',$id) : redirect()->route('cuenta.edit');
            return $ruta->with('status','Permisos del rol actualizados.')->header('Cache-Control','no-store');
        }, $payload);
    }

    public function editarRoles(Request $request, string $id)
    {
        $id = $this->id($id);
        if ($id === null) return $this->error(404,'La cuenta no existe.');
        $identidad = $request->attributes->get('spring_identity');
        if ($identidad['userId'] === $id) return $this->error(403,'No puedes cambiar tus propios roles.');
        return $this->consultar($request, '/api/v1/admin/usuarios/'.$id, function (mixed $datos) use ($request,$id,$identidad) {
            $usuario = DatosRbac::usuario($datos);
            if ($usuario === null || $usuario['id'] !== $id) return $this->error(502,'La respuesta de usuario no es válida.');
            $admin = in_array('ADMINISTRADOR',array_column($identidad['roles'],'codigo'),true);
            if (!$admin && in_array('ADMINISTRADOR',array_column($usuario['roles'],'codigo'),true)) return $this->error(403,'No puedes gestionar esta cuenta administrativa.');
            return $this->consultar($request, '/api/v1/admin/roles', function (mixed $datos) use ($usuario,$identidad,$admin) {
                $catalogo = DatosRbac::catalogo($datos,'rol');
                if ($catalogo === null) return $this->error(502,'El catálogo de roles no es válido.');
                $actuales = array_column($usuario['roles'],'id');
                foreach ($usuario['roles'] as $r) {
                    $completo = $catalogo[$r['id']] ?? null;
                    if ($completo === null || $completo['codigo'] !== $r['codigo'] || $completo['activo'] !== $r['activo']) return $this->error(502,'Los roles actuales no coinciden con el catálogo.');
                    if (!$admin && $r['activo']) {
                        foreach (array_column($completo['permisos'],'codigo') as $p) {
                            if (str_starts_with($p,'ADM_') && !NavegacionRbac::permite($identidad,$p)) return $this->error(403,'No puedes gestionar esta cuenta administrativa.');
                        }
                    }
                }
                $opciones = [];
                foreach ($catalogo as $r) {
                    $asignado = in_array($r['id'],$actuales,true);
                    $delegable = $r['codigo'] === 'ADMINISTRADOR' ? $admin : (($admin && $r['codigo'] === 'USUARIO') || NavegacionRbac::permite($identidad,...array_column($r['permisos'],'codigo')));
                    if (!$asignado && (!$delegable || !$r['activo'])) continue;
                    $opciones[] = ['rol'=>$r,'asignado'=>$asignado,'editable'=>$delegable];
                }
                return response()->view('admin.acceso.roles',compact('usuario','opciones'))->header('Cache-Control','no-store');
            });
        });
    }

    public function guardarRoles(Request $request, string $id)
    {
        $id = $this->id($id);
        if ($id === null) return $this->error(404,'La cuenta no existe.');
        $identidad = $request->attributes->get('spring_identity');
        if ($identidad['userId'] === $id) return $this->error(403,'No puedes cambiar tus propios roles.');
        $payload = $this->seleccion($request,'rolIds');
        if ($payload === null) return $this->error(400,'Selección, motivo o confirmación inválidos.');
        return $this->consultar($request, '/api/v1/admin/usuarios/'.$id.'/roles', function (mixed $datos) use ($identidad,$id,$payload) {
            $usuario = DatosRbac::usuario($datos);
            if ($usuario === null || $usuario['id'] !== $id || !$this->iguales(array_column($usuario['roles'],'id'),$payload['rolIds'])) return $this->incierto();
            $ruta = NavegacionRbac::permite($identidad,'ADM_USUARIOS_LEER') ? redirect()->route('admin.usuarios.show',$id) : redirect()->route('cuenta.edit');
            return $ruta->with('status','Roles de la cuenta actualizados.')->header('Cache-Control','no-store');
        },$payload);
    }

    private function seleccion(Request $request, string $campo, ?int $max = null): ?array
    {
        $reglas = ['sometimes','array','list'];
        if ($max !== null) $reglas[] = 'max:'.$max;
        $v = Validator::make($request->only($campo,'motivo','confirmar','seleccion_completa'), [
            $campo=>$reglas, $campo.'.*'=>['required','integer','min:1','distinct'],
            'motivo'=>['required','string','max:255'], 'confirmar'=>['required','in:1'], 'seleccion_completa'=>['required','in:1'],
        ]);
        if ($v->fails()) return null;
        $f = $v->validated();
        $ids = [];
        foreach ($f[$campo] ?? [] as $valor) {
            if (!is_string($valor) && !is_int($valor)) return null;
            $id = $this->id((string)$valor);
            if ($id === null || in_array($id,$ids,true)) return null;
            $ids[] = $id;
        }
        sort($ids,SORT_NUMERIC);
        $motivo = trim($f['motivo']);
        return $motivo === '' ? null : [$campo=>$ids,'motivo'=>$motivo];
    }

    private function iguales(array $a, array $b): bool
    {
        sort($a,SORT_NUMERIC); sort($b,SORT_NUMERIC);
        return $a === $b;
    }

    private function id(string $id): ?int
    {
        $valor = filter_var($id,FILTER_VALIDATE_INT,['options'=>['min_range'=>1]]);
        return $valor === false ? null : $valor;
    }

    private function consultar(Request $request,string $ruta,callable $ok,?array $payload = null)
    {
        $token = $request->session()->get('spring_auth.access_token');
        if (!is_string($token) || $token === '') return $this->sesionInvalida($request);
        try {
            $r = $payload === null ? $this->api->get($ruta,$token) : $this->api->put($ruta,$payload,$token);
        } catch (RuntimeException $e) {
            Log::warning('Gestión de acceso: API no disponible',['exception'=>get_class($e)]);
            return $payload === null ? $this->error(503,'El servicio no está disponible.') : $this->incierto(503);
        }
        return match ($r->status()) {
            200=>$ok($r->json()), 401=>$this->sesionInvalida($request),
            403=>$this->error(403,'No tienes autorización para realizar esta operación.'),
            404=>$this->error(404,'El recurso no existe.'), 400,422=>$this->error(400,'La solicitud no es válida.'),
            409=>$this->error(409,'El cambio no está permitido por las reglas de administración. Consulta el estado actual.'),
            429=>$this->error(429,'Demasiadas solicitudes. Intenta más tarde.'),
            503=>$payload === null ? $this->error(503,'El servicio no está disponible.') : $this->incierto(503),
            default=>$payload === null ? $this->error(502,'No fue posible consultar el recurso.') : $this->incierto(),
        };
    }

    private function incierto(int $status = 502)
    {
        return $this->error($status,'No fue posible confirmar el cambio. Consulta el estado antes de reintentar.');
    }

    private function sesionInvalida(Request $request)
    {
        $request->session()->invalidate(); $request->session()->regenerateToken();
        return redirect()->route('login')->withErrors(['email'=>'Tu sesión expiró o no es válida.'])->header('Cache-Control','no-store');
    }

    private function error(int $status,string $mensaje)
    {
        return response()->view('admin.acceso.error',compact('mensaje'),$status)->header('Cache-Control','no-store');
    }
}
