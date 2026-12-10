<?php

namespace App\Http\Controllers;

use App\Services\Api\AporteMetaApiService;
use App\Services\Api\MetaAhorroApiService;
use App\Support\NavegacionRbac;
use App\Services\Api\MovimientoApiException;
use Illuminate\Http\Request;

final class AporteMetaController extends Controller
{
    private const PENDIENTE = 'aportes.pendiente';
    public function __construct(private readonly AporteMetaApiService $api, private readonly MetaAhorroApiService $metas) {}

    private function id(string $v): int
    {
        $id = filter_var($v, FILTER_VALIDATE_INT, ['options'=>['min_range'=>1]]);
        abort_if($id === false,404);
        return $id;
    }

    public function index(Request $r, int $id)
    {
        $page = filter_var($r->query('page',1), FILTER_VALIDATE_INT, ['options'=>['min_range'=>1,'max_range'=>214748365]]);
        try {
            if ($page === false) throw new MovimientoApiException(400,'BAD_REQUEST','Página inválida.');
            return response()->view('metas.aportes.index', [
                'meta'=>NavegacionRbac::permite($r->attributes->get('spring_identity'), 'FIN_METAS')
                    ? $this->metas->consultar($r,$id) : ['id'=>$id, 'nombreMeta'=>'Meta #'.$id, 'estadoMeta'=>null],
                'historial'=>$this->api->historial($r,$id,$page-1),
                'pendiente'=>$r->session()->get(self::PENDIENTE),
            ])->header('Cache-Control','no-store');
        } catch (MovimientoApiException $e) {
            $p = $r->session()->get(self::PENDIENTE);
            if (is_array($p) && $p['meta'] === $id && $p['usuario'] === $r->session()->get('spring_auth.user_id')) {
                return response()->view('metas.aportes.pendiente',['pendiente'=>$p,'mensaje'=>$e->getMessage()],$e->status)->header('Cache-Control','no-store');
            }
            return response()->view('metas.error',['mensaje'=>$e->getMessage()],$e->status)->header('Cache-Control','no-store');
        }
    }

    public function aportar(Request $r, int $id) { return $this->preparar($r,$id,'aportar'); }
    public function cancelar(Request $r, int $id) { return $this->preparar($r,$id,'cancelar'); }
    public function devolver(Request $r, int $id) { return $this->preparar($r,$id,'devolver'); }
    public function ajustar(Request $r, int $id) { return $this->preparar($r,$id,'ajustar'); }
    public function revertir(Request $r, int $id, string $aporte) { return $this->preparar($r,$id,'revertir',$this->id($aporte)); }
    public function compensar(Request $r, int $id, string $aporte) { return $this->preparar($r,$id,'compensar',$this->id($aporte)); }

    private function preparar(Request $r, int $meta, string $accion, ?int $origen = null)
    {
        if ($r->session()->has(self::PENDIENTE)) {
            $p = $r->session()->get(self::PENDIENTE);
            return $this->volver($p['meta'],'Hay una operación pendiente. Reintenta la solicitud original antes de iniciar otra.');
        }
        $reglas = ['clave_idempotencia'=>'required|uuid','confirmar'=>'required|accepted'];
        if (in_array($accion,['aportar','revertir','compensar','ajustar'],true)) {
            $reglas['monto']=['required','string','regex:/\A[0-9]{1,10}(\.[0-9]{1,2})?\z/','numeric','gt:0'];
        }
        if ($accion === 'aportar') {
            $reglas['descripcion']='nullable|string|max:200';
            $reglas['cuota_id']='nullable|integer|min:1';
        }
        if (in_array($accion,['devolver','revertir','compensar','ajustar'],true)) $reglas['motivo']='required|string|max:255';
        if ($accion === 'cancelar') $reglas['devolver_aportes']='required|in:0,1';
        if ($accion === 'ajustar') $reglas['operacion']='required|in:aumento,disminucion';
        $v = $r->validate($reglas);
        $datos = ['claveIdempotencia'=>$v['clave_idempotencia']];
        if (isset($v['monto'])) $datos['monto']=$v['monto'];
        if ($accion === 'aportar') {
            $datos['descripcion']=$v['descripcion'] ?? null;
            if (isset($v['cuota_id'])) $datos['cuotaId']=(int)$v['cuota_id'];
        }
        if (isset($v['motivo'])) $datos['motivo']=$v['motivo'];
        if ($accion === 'cancelar') $datos['devolverAportes']=(string)$v['devolver_aportes']==='1';
        if ($accion === 'ajustar') $datos['operacion']=$v['operacion'];
        $p = ['usuario'=>$r->session()->get('spring_auth.user_id'),'meta'=>$meta,'accion'=>$accion,'origen'=>$origen,'datos'=>$datos];
        $r->session()->put(self::PENDIENTE,$p);
        // Guardar antes de llamar al backend; la ruta mantiene el bloqueo de sesión.
        $r->session()->save();
        return $this->enviar($r,$p);
    }

    public function reintentar(Request $r, int $id)
    {
        $p = $r->session()->get(self::PENDIENTE);
        if (!is_array($p) || ($p['meta'] ?? null) !== $id || ($p['usuario'] ?? null) !== $r->session()->get('spring_auth.user_id')) {
            return $this->volver($id,'No existe una solicitud pendiente para esta meta.');
        }
        return $this->enviar($r,$p);
    }

    private function enviar(Request $r, array $p)
    {
        if ($p['usuario'] !== $r->session()->get('spring_auth.user_id')) abort(403);
        try {
            $d = $this->api->operar($r,$p['meta'],$p['accion'],$p['datos'],$p['origen']);
            $r->session()->forget(self::PENDIENTE);
            return redirect()->route('metas.aportes.index',$p['meta'])->with('status',
                $d['solicitudRepetida'] ? 'Se recuperó la confirmación anterior. No se duplicó la operación.' : 'Operación confirmada correctamente.')
                ->header('Cache-Control','no-store');
        } catch (MovimientoApiException $e) {
            // Solo un rechazo explícito de la API financiera permite preparar otra solicitud.
            // Respuestas ambiguas, errores de transporte, autenticación y rate limit conservan los datos.
            if (in_array($e->status,[400,404,409],true) && $e->codigo !== 'ERROR_API') {
                $r->session()->forget(self::PENDIENTE);
                return $this->volver($p['meta'],$e->getMessage());
            }
            return $this->volver($p['meta'],$e->getMessage().' La confirmación sigue pendiente. Reintenta la misma solicitud y no registres otra.');
        }
    }

    private function volver(int $meta, string $mensaje)
    {
        return redirect()->route('metas.aportes.index',$meta)->withErrors(['aporte'=>$mensaje])->header('Cache-Control','no-store');
    }
}
