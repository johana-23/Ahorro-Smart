<?php
namespace App\Http\Controllers;
use App\Services\Api\MovimientoApiException;
use App\Services\Api\MovimientoApiService;
use Illuminate\Http\Request;

class MovimientoController extends Controller
{
    public function __construct(private readonly MovimientoApiService $api) {}
    public function index(Request $request)
    {
        $tab = $request->query('tab') === 'gastos' ? 'gastos' : 'ingresos';
        try {
            $saldo = $this->api->saldo($request);
            $movimientos = $this->api->listar($request, $tab);
            return response()->view('movimientos.index', ['tab'=>$tab, 'movimientos'=>$movimientos,
                'saldo'=>$saldo, 'nombreUsuario'=>$saldo['nombreUsuario']])->header('Cache-Control','no-store');
        } catch (MovimientoApiException $e) {
            if ($e->status === 401) {
                $request->session()->invalidate(); $request->session()->regenerateToken();
                return redirect()->route('login')->withErrors(['email'=>$e->getMessage()])->header('Cache-Control','no-store');
            }
            return response()->view('movimientos.error',['mensaje'=>$e->getMessage(),'tipo'=>$tab],$e->status)->header('Cache-Control','no-store');
        }
    }
}
