<?php
namespace App\Http\Controllers;

use App\Services\Api\HistorialApiService;
use App\Services\Api\ReporteApiService;
use App\Services\Api\MovimientoApiException;
use App\Services\ExportacionFinancieraService;
use Illuminate\Http\Request;

final class ExportacionFinancieraController extends Controller
{
    public function __construct(private readonly HistorialApiService $historial,private readonly ReporteApiService $reportes,private readonly ExportacionFinancieraService $archivos) {}
    public function historial(Request $r,string $formato){return $this->generar($r,$formato,false);}
    public function reportes(Request $r,string $formato){return $this->generar($r,$formato,true);}
    private function generar(Request $r,string $formato,bool $reporte){
        try{
            $entrada=$r->query();
            $secciones=$this->archivos->seleccion($entrada['secciones']??null,$entrada['personalizar']??null,$reporte);
            $r->query->remove('secciones');$r->query->remove('personalizar');
            $hoy=now('America/Bogota')->toDateString();
            if($reporte){$q=$this->reportes->filtros($r,$hoy);$d=$this->reportes->consultar($r,$q,true);$tablas=$this->archivos->reporte($d['reporte'],$d['historial']);}
            else{if($r->query->has('pagina')||$r->query->has('tamano'))throw new MovimientoApiException(400,'BAD_REQUEST','La descarga incluye todos los registros filtrados, sin paginación.');$q=$this->historial->filtros($r,$hoy);$d=$this->historial->consultar($r,$q,true);$tablas=$this->archivos->historial($d);}
            return $this->archivos->descargar($formato,$reporte?'SmartAhorro-reporte':'SmartAhorro-historial',$this->archivos->personalizar($tablas,$secciones,$reporte));
        }catch(MovimientoApiException $e){
            if($e->status===401){$r->session()->invalidate();$r->session()->regenerateToken();return redirect()->route('login')->withErrors(['email'=>'Tu sesión no es válida.'])->header('Cache-Control','no-store');}
            return response()->view($reporte?'reportes.error':'historial.error',['mensaje'=>$e->getMessage()],$e->status)->header('Cache-Control','no-store');
        }catch(\Throwable $e){
            // No registrar datos financieros, tokens ni contenido del documento.
            \Illuminate\Support\Facades\Log::warning('Error generando exportación financiera',['tipo'=>get_class($e)]);
            return response()->view($reporte?'reportes.error':'historial.error',['mensaje'=>'No fue posible generar el documento. Intenta más tarde.'],503)->header('Cache-Control','no-store');
        }
    }
}
