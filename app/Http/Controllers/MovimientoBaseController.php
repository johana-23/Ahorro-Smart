<?php
namespace App\Http\Controllers;

use App\Services\Api\MovimientoApiException;
use App\Services\Api\MovimientoApiService;
use Illuminate\Http\Request;
use Illuminate\Support\Str;
use App\Support\NavegacionRbac;

/** Comportamiento web compartido de ingresos y gastos; no calcula saldos. */
abstract class MovimientoBaseController extends Controller
{
    protected string $tipo;
    public function __construct(protected readonly MovimientoApiService $api) {}

    protected function lista() { return redirect()->route('movimientos.index', ['tab' => $this->tipo])->header('Cache-Control', 'no-store'); }
    public function index() { return $this->lista(); }
    private function pendiente(): string { return 'movimientos.pendiente.'.$this->tipo; }

    private function saldoAutorizado(Request $r): ?array
    {
        return NavegacionRbac::permite($r->attributes->get('spring_identity'), 'FIN_SALDO')
            ? $this->api->saldo($r) : null;
    }

    public function create(Request $r)
    {
        try {
            $saldo = $this->saldoAutorizado($r);
            $pendiente = $r->session()->get($this->pendiente());
            return $this->formulario($r, $saldo, null, is_array($pendiente) ? $pendiente : []);
        } catch (MovimientoApiException $e) { return $this->error($r, $e); }
    }

    public function edit(Request $r, int $id)
    {
        try {
            $m = $this->api->consultar($r, $this->tipo, $id);
            return $this->formulario($r, $this->saldoAutorizado($r), $m, []);
        } catch (MovimientoApiException $e) { return $this->error($r, $e); }
    }

    private function formulario(Request $r, ?array $saldo, ?array $m, array $pendiente)
    {
        $categorias = $this->tipo === 'gastos' ? $this->api->categorias($r) : [];
        return response()->view($this->tipo.'.'.($m === null ? 'create' : 'edit'), [
            'saldo' => $saldo, 'nombreUsuario' => $saldo['nombreUsuario'] ?? $r->attributes->get('spring_identity')['nombre'], 'movimiento' => $m,
            'categorias' => $categorias, 'tipo' => $this->tipo, 'pendiente' => $pendiente,
            'clave' => $pendiente['clave_idempotencia'] ?? (string)Str::uuid(),
        ])->header('Cache-Control', 'no-store');
    }

    protected function guardar(Request $r, array $datos, ?int $id = null)
    {
        $crear = $id === null;
        $campos = $this->tipo === 'ingresos'
            ? ['monto','fecha_ingreso','hora_ingreso','descripcion','origen_ingreso','clave_idempotencia']
            : ['monto','fecha_gasto','hora_gasto','descripcion','tipo_gasto','categoria_idcategoria','clave_idempotencia'];
        $input = $r->only(array_merge($campos, ['aclarar_hora']));
        if ($crear) {
            $pendiente = $r->session()->get($this->pendiente());
            // No abandonar silenciosamente una solicitud de resultado desconocido.
            if (is_array($pendiente) && (($pendiente['clave_idempotencia'] ?? null) !== $input['clave_idempotencia'] || $pendiente !== $input)) {
                return redirect()->route($this->tipo.'.create')->withErrors(['movimiento'=>'Hay una solicitud sin confirmar. Reintenta con los datos originales.'])->header('Cache-Control','no-store');
            }
            $r->session()->put($this->pendiente(), $input);
        }
        try {
            if ($crear) {
                $confirmacion = $this->api->registrar($r, $this->tipo, $datos);
                $r->session()->forget($this->pendiente());
                return $this->lista()->with('status', $confirmacion['solicitudRepetida']
                    ? 'La solicitud original ya había sido confirmada. Consulta el historial; no se creó otro movimiento.'
                    : 'Movimiento registrado correctamente.');
            }
            $this->api->actualizar($r, $this->tipo, $id, $datos);
            return $this->lista()->with('status', 'Movimiento actualizado correctamente.');
        } catch (MovimientoApiException $e) {
            if ($e->status === 401) return $this->error($r, $e);
            if ($crear && in_array($e->status, [400,404,409], true)) $r->session()->forget($this->pendiente());
            if ($e->status === 404 || $e->codigo === 'IDEMPOTENCIA_CONFLICTO') return $this->lista()->withErrors(['movimiento'=>$e->getMessage()]);
            $mensaje = $e->status >= 500
                ? ($crear ? 'No se pudo confirmar el registro. Reintenta con la misma clave y datos; revisa el historial.' : 'No se pudo confirmar el cambio. Revisa el historial antes de volver a intentarlo.')
                : $e->getMessage();
            return redirect()->route($this->tipo.'.'.($crear?'create':'edit'), $crear?[]:[$id])
                ->withInput($input)->withErrors(['movimiento'=>$mensaje])->header('Cache-Control','no-store');
        }
    }

    public function destroy(Request $r, int $id)
    {
        try {
            $this->api->eliminar($r, $this->tipo, $id);
            return $this->lista()->with('status', 'Movimiento eliminado correctamente.');
        } catch (MovimientoApiException $e) {
            if ($e->status === 401) return $this->error($r, $e);
            return $this->lista()->withErrors(['movimiento'=>$e->status >= 500 ? 'No se pudo confirmar la eliminación. Consulta el historial antes de reintentar.' : $e->getMessage()]);
        }
    }

    protected function error(Request $r, MovimientoApiException $e)
    {
        if ($e->status === 401) {
            $r->session()->invalidate(); $r->session()->regenerateToken();
            return redirect()->route('login')->withErrors(['email'=>$e->getMessage()])->header('Cache-Control','no-store');
        }
        return response()->view('movimientos.error', ['mensaje'=>$e->getMessage(), 'tipo'=>$this->tipo], $e->status)->header('Cache-Control','no-store');
    }
}
