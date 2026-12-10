<?php

namespace App\Http\Controllers;

use App\Services\Api\SpringBootApiClient;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Log;
use Illuminate\Support\Facades\Validator;
use RuntimeException;

final class AdminCategoriaController extends Controller
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    public function index(Request $request)
    {
        return $this->consultar($request, 'get', '/api/v1/admin/categorias', [], function (mixed $datos) {
            if (!is_array($datos) || !array_is_list($datos)) return $this->error(502, 'La respuesta del catálogo no es válida.');
            $categorias = [];
            foreach ($datos as $dato) {
                $categoria = $this->categoria($dato);
                if ($categoria === null || isset($categorias[$categoria['id']])) return $this->error(502, 'La respuesta del catálogo no es válida.');
                $categorias[$categoria['id']] = $categoria;
            }
            return response()->view('admin.categorias.index', compact('categorias'))->header('Cache-Control', 'no-store');
        });
    }

    public function store(Request $request)
    {
        $v = Validator::make($request->only('nombre','descripcion','motivo'), [
            'nombre'=>['required','string','max:50'], 'descripcion'=>['nullable','string','max:200'],
            'motivo'=>['required','string','max:255'],
        ]);
        if ($v->fails()) return $this->error(400, 'Nombre, descripción o motivo inválidos.');
        $f = $v->validated();
        $payload = ['nombre'=>$f['nombre'], 'descripcion'=>$f['descripcion'] ?? null, 'motivo'=>$f['motivo']];
        return $this->consultar($request, 'post', '/api/v1/admin/categorias', $payload, function (mixed $datos) use ($payload) {
            $c = $this->categoria($datos);
            if ($c === null || $c['nombre'] !== $payload['nombre'] || $c['descripcion'] !== $this->descripcion($payload['descripcion']) || !$c['activa']) return $this->incierto();
            return $this->confirmar('Categoría creada correctamente.');
        });
    }

    public function update(Request $request, string $id)
    {
        $id = filter_var($id, FILTER_VALIDATE_INT, ['options'=>['min_range'=>1]]);
        if ($id === false) return $this->error(404, 'La categoría no existe.');
        $v = Validator::make($request->only('nombre','descripcion','activa','motivo'), [
            'nombre'=>['sometimes','required','string','max:50'], 'descripcion'=>['sometimes','nullable','string','max:200'],
            'activa'=>['sometimes','required','in:0,1'], 'motivo'=>['required','string','max:255'],
        ]);
        if ($v->fails()) return $this->error(400, 'Nombre, descripción, estado o motivo inválidos.');
        $f = $v->validated();
        $payload = ['motivo'=>$f['motivo']];
        if (array_key_exists('nombre',$f)) $payload['nombre'] = $f['nombre'];
        // null significa conservar la descripción en Java; una cadena vacía la elimina.
        if (array_key_exists('descripcion',$f)) $payload['descripcion'] = $f['descripcion'] ?? '';
        if (array_key_exists('activa',$f)) $payload['activa'] = (string)$f['activa'] === '1';
        if (count($payload) === 1) return $this->error(400, 'Debes indicar al menos un campo para modificar.');
        return $this->consultar($request, 'patch', '/api/v1/admin/categorias/'.$id, $payload, function (mixed $datos) use ($id,$payload) {
            $c = $this->categoria($datos);
            if ($c === null || $c['id'] !== $id
                || (isset($payload['nombre']) && $c['nombre'] !== $payload['nombre'])
                || (array_key_exists('descripcion',$payload) && $c['descripcion'] !== $this->descripcion($payload['descripcion']))
                || (isset($payload['activa']) && $c['activa'] !== $payload['activa'])) return $this->incierto();
            return $this->confirmar('Categoría actualizada correctamente.');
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
            Log::warning('Administración de categorías: API no disponible', ['exception'=>get_class($e)]);
            return $esCambio ? $this->incierto(503) : $this->error(503,'El servicio de categorías no está disponible.');
        }
        if ($r->status() === ($metodo === 'post' ? 201 : 200)) return $ok($r->json());
        return match ($r->status()) {
            401=>$this->sesionInvalida($request),
            403=>$this->error(403,'No tienes autorización para realizar esta operación.'),
            404=>$this->error(404,'La categoría no existe.'),
            400,422=>$this->error(400,'La solicitud no es válida.'),
            409=>$this->error(409,match ($r->json('error')) {
                'CATEGORIA_EN_USO'=>'No puedes renombrar una categoría con gastos asociados. Puedes conservar el nombre y cambiar su estado o descripción.',
                'CATEGORIA_DUPLICADA'=>'Ya existe una categoría con ese nombre.',
                default=>'El cambio no está permitido. Consulta el catálogo actual.',
            }),
            429=>$this->error(429,'Demasiadas solicitudes. Intenta más tarde.'),
            503=>$esCambio ? $this->incierto(503) : $this->error(503,'El servicio de categorías no está disponible.'),
            default=>$esCambio ? $this->incierto() : $this->error(502,'No fue posible consultar las categorías.'),
        };
    }

    private function categoria(mixed $d): ?array
    {
        if (!is_array($d) || !is_int($d['id'] ?? null) || $d['id'] < 1
            || !is_string($d['nombre'] ?? null) || trim($d['nombre']) === '' || mb_strlen($d['nombre']) > 50
            || !array_key_exists('descripcion',$d) || ($d['descripcion'] !== null && (!is_string($d['descripcion']) || mb_strlen($d['descripcion']) > 200))
            || !is_bool($d['activa'] ?? null)) return null;
        return array_intersect_key($d,array_flip(['id','nombre','descripcion','activa']));
    }

    private function descripcion(?string $valor): ?string
    {
        return $valor === null || trim($valor) === '' ? null : trim($valor);
    }

    private function confirmar(string $mensaje)
    {
        return redirect()->route('admin.categorias.index')->with('status',$mensaje)->header('Cache-Control','no-store');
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
        return response()->view('admin.categorias.error',compact('mensaje'),$status)->header('Cache-Control','no-store');
    }
}
