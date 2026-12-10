<?php

namespace App\Http\Controllers;

use App\Services\Api\SpringBootApiClient;
use DateTimeImmutable;
use DateTimeZone;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Log;
use Illuminate\Support\Facades\Validator;
use RuntimeException;

final class AdminAuditoriaController extends Controller
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    public function index(Request $request)
    {
        $v = Validator::make($request->query(), [
            'actorId'=>['nullable','integer','min:1'], 'objetivoId'=>['nullable','integer','min:1'],
            'accion'=>['nullable','string','max:60','regex:/^[A-Za-z][A-Za-z0-9_]*$/D'],
            'objetivoTipo'=>['nullable','string','max:40','regex:/^[A-Za-z][A-Za-z0-9_]*$/D'],
            'resultado'=>['nullable','string','max:20','regex:/^[A-Za-z][A-Za-z0-9_]*$/D'],
            'desde'=>['nullable','string','max:19'], 'hasta'=>['nullable','string','max:19'],
            'pagina'=>['nullable','integer','min:1','max:107374183'],
        ]);
        if ($v->fails()) return $this->error(400,'Filtros o página inválidos.');
        $f = $v->validated();
        $filtros = [];
        foreach (['actorId','accion','objetivoTipo','objetivoId','desde','hasta','resultado'] as $campo) {
            $filtros[$campo] = (string)($f[$campo] ?? '');
        }
        foreach (['accion','objetivoTipo','resultado'] as $campo) $filtros[$campo] = strtoupper($filtros[$campo]);
        $query = array_filter($filtros, static fn($valor)=>$valor !== '');
        foreach (['desde','hasta'] as $campo) {
            if (!isset($query[$campo])) continue;
            $fecha = $this->fechaFiltro($query[$campo]);
            if ($fecha === null) return $this->error(400,'Fecha inválida. Utiliza fechas UTC.');
            $query[$campo] = $fecha;
        }
        if (isset($query['desde'],$query['hasta']) && $query['desde'] > $query['hasta']) return $this->error(400,'El rango de fechas no es válido.');
        $pagina = (int)($f['pagina'] ?? 1);
        $query += ['pagina'=>$pagina,'tamano'=>20];
        $token = $request->session()->get('spring_auth.access_token');
        if (!is_string($token) || $token === '') return $this->sesionInvalida($request);
        try {
            $r = $this->api->get('/api/v1/admin/auditoria',$token,$query);
        } catch (RuntimeException $e) {
            Log::warning('Consulta de auditoría: API no disponible',['exception'=>get_class($e)]);
            return $this->error(503,'El servicio de auditoría no está disponible.');
        }
        if ($r->status() !== 200) return match ($r->status()) {
            401=>$this->sesionInvalida($request),
            403=>$this->error(403,'No tienes autorización para consultar la auditoría.'),
            400,422=>$this->error(400,'Filtros o página inválidos.'),
            429=>$this->error(429,'Demasiadas solicitudes. Intenta más tarde.'),
            503=>$this->error(503,'El servicio de auditoría no está disponible.'),
            default=>$this->error(502,'No fue posible consultar la auditoría.'),
        };
        $d = $r->json();
        if (!is_array($d) || ($d['pagina'] ?? null) !== $pagina || ($d['tamano'] ?? null) !== 20
            || !is_int($d['total'] ?? null) || $d['total'] < 0 || !is_array($d['items'] ?? null)
            || !array_is_list($d['items']) || count($d['items']) > min(20,$d['total'])) return $this->respuestaInvalida();
        $eventos = [];
        foreach ($d['items'] as $item) {
            $evento = $this->evento($item);
            if ($evento === null || isset($eventos[$evento['id']])) return $this->respuestaInvalida();
            $eventos[$evento['id']] = $evento;
        }
        $total = $d['total'];
        $paginas = intdiv($total,20) + ($total % 20 !== 0 ? 1 : 0);
        return response()->view('admin.auditoria.index',compact('eventos','filtros','pagina','total','paginas'))->header('Cache-Control','no-store');
    }

    private function fechaFiltro(string $valor): ?string
    {
        if (!preg_match('/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(?::\d{2})?$/D',$valor) || (int)substr($valor,0,4) < 1000) return null;
        $valor = strlen($valor) === 16 ? $valor.':00' : $valor;
        $fecha = DateTimeImmutable::createFromFormat('!Y-m-d\TH:i:s',$valor,new DateTimeZone('UTC'));
        return $fecha !== false && $fecha->format('Y-m-d\TH:i:s') === $valor ? $valor.'Z' : null;
    }

    private function evento(mixed $d): ?array
    {
        if (!is_array($d) || !is_int($d['id'] ?? null) || $d['id'] < 1
            || !is_int($d['objetivoId'] ?? null) || $d['objetivoId'] < 1
            || !array_key_exists('actorId',$d) || ($d['actorId'] !== null && (!is_int($d['actorId']) || $d['actorId'] < 1))
            || !array_key_exists('motivo',$d) || ($d['motivo'] !== null && (!is_string($d['motivo']) || mb_strlen($d['motivo']) > 255))) return null;
        foreach (['accion'=>60,'objetivoTipo'=>40,'origen'=>20,'resultado'=>20] as $campo=>$max) {
            if (!is_string($d[$campo] ?? null) || strlen($d[$campo]) > $max || !preg_match('/^[A-Z][A-Z0-9_]*$/D',$d[$campo])) return null;
        }
        if (!is_string($d['fecha'] ?? null) || !preg_match('/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(?::\d{2}(?:\.\d{1,9})?)?$/D',$d['fecha'])
            || $this->fechaFiltro(substr($d['fecha'],0,19)) === null) return null;
        $evento = array_intersect_key($d,array_flip(['id','actorId','accion','objetivoTipo','objetivoId','motivo','fecha','origen','resultado']));
        foreach (['antes','despues'] as $campo) {
            if (!array_key_exists($campo,$d)) return null;
            if ($d[$campo] === null) { $evento[$campo] = null; continue; }
            if (!is_array($d[$campo]) || ($d[$campo] !== [] && array_is_list($d[$campo]))) return null;
            $estado = [];
            foreach ($d[$campo] as $clave=>$valor) {
                // Proyectar únicamente campos de los eventos actualmente emitidos por Spring Boot.
                if (in_array($clave,['activo','activa','protegido'],true)) {
                    // Los eventos iniciales SQL pueden contener TINYINT como 0/1.
                    if ($d['accion'] === 'ROL_BASE_CREADO' && $d['origen'] === 'SISTEMA' && in_array($valor,[0,1],true)) $valor = (bool)$valor;
                    if (!is_bool($valor)) return null;
                } elseif (in_array($clave,['codigo','nombre','descripcion'],true)) {
                    if ($clave === 'descripcion' && $valor === null) { $estado[$clave] = null; continue; }
                    if (!is_string($valor) || mb_strlen($valor) > 255) return null;
                } elseif (in_array($clave,['rolIds','permisoIds','roles','permisos'],true)) {
                    if (!is_array($valor) || !array_is_list($valor)) return null;
                    foreach ($valor as $elemento) {
                        if (in_array($clave,['rolIds','permisoIds'],true)) {
                            if (!is_int($elemento) || $elemento < 1) return null;
                        } elseif (!is_string($elemento) || strlen($elemento)>60 || !preg_match('/^[A-Z][A-Z0-9_]*$/D',$elemento)) return null;
                    }
                } else continue;
                $estado[$clave] = $valor;
            }
            $evento[$campo] = $estado;
        }
        return $evento;
    }

    private function respuestaInvalida() { return $this->error(502,'La respuesta de auditoría no es válida.'); }

    private function sesionInvalida(Request $request)
    {
        $request->session()->invalidate();
        $request->session()->regenerateToken();
        return redirect()->route('login')->withErrors(['email'=>'Tu sesión expiró o no es válida.'])->header('Cache-Control','no-store');
    }

    private function error(int $status,string $mensaje)
    {
        return response()->view('admin.auditoria.error',compact('mensaje'),$status)->header('Cache-Control','no-store');
    }
}
