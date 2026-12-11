<?php

namespace App\Services;

use App\Services\Api\MovimientoApiException;
use App\Services\Api\HistorialApiService;
use Barryvdh\DomPDF\Facade\Pdf;
use ZipArchive;

/** Generación local: solo datos ya autorizados y validados por el cliente REST. */
final class ExportacionFinancieraService
{
    private const MAX_FILAS = 3000;
    private const MAX_TEXTO = 4000;

    private function dinero(mixed $v): string|int|float
    {
        if ($v === null) return 'No determinado';
        // Los números JSON se decodifican en PHP; impedir pérdida de centavos en magnitudes extremas.
        if ((!is_int($v) && !is_float($v)) || !is_finite((float)$v) || abs($v)>=1000000000000) {
            throw new MovimientoApiException(400,'EXPORTACION_RANGO','Existe un importe fuera del rango seguro de exportación.');
        }
        return (float)$v;
    }

    private function tabla(string $nombre, array $cabeceras, array $filas): array
    {
        return compact('nombre','cabeceras','filas');
    }

    private function indicadores(string $nombre,array $datos,array $etiquetas,array $monetarios): array
    {
        $filas=[];
        foreach($etiquetas as $k=>$label) $filas[]=[$label,in_array($k,$monetarios,true)?$this->dinero($datos[$k]):($datos[$k]??'No determinado')];
        return $this->tabla($nombre,['Indicador','Valor'],$filas);
    }

    public function historial(array $h): array
    {
        $t=$h['totales']; $f=$h['filtros']; $tipos=HistorialApiService::TIPOS;
        $criterios=\App\Support\FiltrosConsultaFinanciera::filasCriterios($f,$h['opciones']??[]);
        $meta=$this->tabla('Consulta',['Campo','Valor'],[
            ['Usuario ID',(string)$h['usuarioId']],['Generado (Colombia)',now('America/Bogota')->format('Y-m-d H:i:s')],
            ['Inicio',$h['inicio']],['Fin',$h['fin']],['Corte',$h['cortePeriodo']],['Moneda','COP'],['Zona horaria',$h['zonaHoraria']],
            ['Día en curso',$h['incluyeDiaEnCurso']?'Sí, parcial':'No'],
            ...$criterios,
            ['Registros',$h['totalRegistros']],['Alcance','Balance registrado = ingresos menos gastos filtrados; no es saldo disponible. Los planes no son desembolsos.'],
        ]);
        $labels=['ingresos'=>'Ingresos','gastos'=>'Gastos','balance'=>'Balance registrado','cantidadIngresos'=>'Cantidad de ingresos','cantidadGastos'=>'Cantidad de gastos','cantidadAportes'=>'Cantidad de aportes','aportesNuevos'=>'Aportes nuevos','devoluciones'=>'Devoluciones','transferenciasNetasAReserva'=>'Transferencias netas a reserva','variacionReservaDeclarada'=>'Variación reserva declarada','aportesConOrigenInconsistente'=>'Aportes con origen inconsistente','saldoInicialOriginalRegistrado'=>'Saldo inicial original (si está incluido)','diferenciaAjustesSaldoInicial'=>'Diferencia ajustes saldo inicial','cantidadAjustesSaldoInicial'=>'Cantidad de ajustes','cantidadVersionesPlan'=>'Versiones de planes','registrosSinHora'=>'Registros sin hora'];
        $totales=$this->indicadores('Totales historial',$t,$labels,['ingresos','gastos','balance','aportesNuevos','devoluciones','transferenciasNetasAReserva','variacionReservaDeclarada','saldoInicialOriginalRegistrado','diferenciaAjustesSaldoInicial']);
        $filas=[];
        foreach($h['registros'] as $r) {
            $detalle=[];
            foreach(['descripcion'=>'Descripción','origenIngreso'=>'Origen','categoria'=>'Categoría','tipoGasto'=>'Tipo gasto','metaId'=>'Meta ID','metaNombre'=>'Meta','aporteOrigenId'=>'Aporte origen ID','tipoAporteOrigen'=>'Tipo origen','cuotaId'=>'Cuota ID','motivo'=>'Motivo','usuarioResponsableId'=>'Responsable ID','frecuencia'=>'Frecuencia','estadoPlanActual'=>'Estado plan actual','fechaFinPlan'=>'Fin planificado'] as $k=>$l) if($r[$k]!==null)$detalle[]=$l.': '.$r[$k];
            $filas[]=[$r['fecha'],$r['hora']??($r['fuente']==='PLAN'?'Inicio del plan':'Hora desconocida'),$r['fuente'].' #'.$r['id'],$tipos[strtoupper($r['tipo'])],implode("\n",$detalle),$r['monto']===null?'—':$this->dinero($r['monto']),$r['montoAnterior']===null?'—':$this->dinero($r['montoAnterior']),$r['montoNuevo']===null?'—':$this->dinero($r['montoNuevo']),$r['montoPeriodico']===null?'—':$this->dinero($r['montoPeriodico'])];
        }
        return [$meta,$totales,$this->tabla('Historial',['Fecha','Hora','Referencia','Tipo','Detalle y trazabilidad','Monto COP','Anterior COP','Nuevo COP','Periódico COP'],$filas)];
    }

    public function reporte(array $d,array $h): array
    {
        $a=$d['resumen']; $c=$a['contextoActual']; $s=$d['ahorro'];
        $tablas=$this->historial($h); $consulta=array_shift($tablas);
        $consulta['filas'][]=['Contexto actual consultado en',$c['consultadoEn']];
        $consulta['filas'][]=['Nota','Saldo y reserva global: contexto actual. Metas y planes: estado actual filtrado por meta y estado. Cuotas por fecha programada; crédito y pendientes actuales.'];
        $res=$this->indicadores('Resumen financiero',$a,['estadoDatos'=>'Estado de datos','ingresos'=>'Ingresos','gastos'=>'Gastos','balance'=>'Balance registrado','cantidadIngresos'=>'Cantidad ingresos','cantidadGastos'=>'Cantidad gastos','gastosFijos'=>'Gastos fijos','gastosVariables'=>'Gastos variables','porcentajeVariable'=>'Porcentaje variable (%)','gastosSinClasificar'=>'Gastos sin clasificar','cantidadGastosSinClasificar'=>'Cantidad sin clasificar','movimientosSinHora'=>'Movimientos sin hora'],['ingresos','gastos','balance','gastosFijos','gastosVariables','gastosSinClasificar']);
        $res['filas'][]=['Capacidad mensual actual',$this->dinero($c['capacidadAhorro']['capacidadMensual'])];
        $res['filas'][]=['Estado capacidad',$c['capacidadAhorro']['estado']];
        $res['filas'][]=['Saldo disponible actual',$this->dinero($c['saldoDisponible'])];
        $res['filas'][]=['Fecha referencia saldo',$c['fechaReferenciaSaldo']??'No determinado'];
        $meses=[];foreach($d['meses'] as $m)$meses[]=[$m['mes'],$m['inicio'],$m['fin'],$m['corte'],$m['parcial']?'Sí':'No',$this->dinero($m['ingresos']),$this->dinero($m['gastos']),$this->dinero($m['balance']),$m['cantidadIngresos'],$m['cantidadGastos']];
        $cats=[];foreach($d['categorias'] as $m)$cats[]=[$m['nombre'],$this->dinero($m['monto']),$m['cantidad'],$m['porcentaje']??'No determinado',$this->dinero($m['gastosFijos']),$this->dinero($m['gastosVariables'])];
        $reservas=$this->indicadores('Reserva actual',$s['reservaActual'],['total'=>'Reserva total','enMetasCanceladas'=>'Retenido en metas canceladas','metasEnProgreso'=>'Metas en progreso','metasCumplidas'=>'Metas cumplidas','metasCanceladas'=>'Metas canceladas'],['total','enMetasCanceladas']);
        $mov=$s['movimientosPeriodo']; $movs=$this->indicadores('Ahorro del periodo',$mov,['cantidad'=>'Cantidad','aportesNuevosBrutos'=>'Aportes nuevos brutos','devolucionesBrutas'=>'Devoluciones brutas','transferenciasNetas'=>'Transferencias netas','variacionReservaDeclarada'=>'Variación reserva declarada','registrosInconsistentes'=>'Registros inconsistentes'],['aportesNuevosBrutos','devolucionesBrutas','transferenciasNetas','variacionReservaDeclarada']);
        $tipos=[];foreach($mov['tipos'] as $t)$tipos[]=[$t['tipo'],$t['cantidad'],$this->dinero($t['montoBruto'])];
        $metas=[]; $porMeta=[];
        foreach($s['metas'] as $m){$metas[]=[(string)$m['id'],$m['nombre'],$m['estadoActual'],$m['fechaInicio'],$m['fechaLimiteActual'],$this->dinero($m['objetivoActual']),$this->dinero($m['reservaActual']),$m['progresoActual'],$this->dinero($m['faltanteObjetivoActual'])];
            $v=$m['movimientosPeriodo'];$porMeta[]=[(string)$m['id'],$v['cantidad'],$this->dinero($v['aportesNuevosBrutos']),$this->dinero($v['devolucionesBrutas']),$this->dinero($v['transferenciasNetas']),$this->dinero($v['variacionReservaDeclarada']),$v['registrosInconsistentes']];}
        $planes=[]; $cuotas=[];foreach($s['planes'] as $p){$planes[]=[(string)$p['id'],(string)$p['metaId'],$p['estadoActual'],$p['fechaInicio'],$p['fechaFinPlanificada'],$p['frecuencia'],$this->dinero($p['montoPeriodico'])];$q=$p['cuotasPeriodo'];$cuotas[]=[(string)$p['id'],$q['cantidad'],$this->dinero($q['montoProgramado']),$this->dinero($q['creditoActual']),$this->dinero($q['pendienteActual']),$q['cantidadVencidasActivas'],$this->dinero($q['pendienteVencidoActivo'])];}
        return array_merge([$consulta,$res,$this->tabla('Meses',['Mes','Inicio','Fin','Corte','Parcial','Ingresos COP','Gastos COP','Balance COP','Cantidad ingresos','Cantidad gastos'],$meses),$this->tabla('Categorías',['Categoría','Monto COP','Cantidad','Porcentaje (%)','Fijos COP','Variables COP'],$cats),$reservas,$movs,$this->tabla('Tipos de aporte',['Tipo','Cantidad','Monto bruto COP'],$tipos),$this->tabla('Metas actuales',['ID','Nombre','Estado','Inicio','Límite','Objetivo COP','Reserva COP','Progreso (%)','Faltante COP'],$metas),$this->tabla('Ahorro por meta',['Meta ID','Cantidad','Aportes COP','Devoluciones COP','Neto COP','Reserva declarada COP','Inconsistencias'],$porMeta),$this->tabla('Planes actuales',['ID','Meta ID','Estado','Inicio','Fin planificado','Frecuencia','Periódico COP'],$planes),$this->tabla('Cuotas del periodo',['Plan ID','Cantidad','Programado COP','Crédito actual COP','Pendiente actual COP','Vencidas activas','Pendiente vencido COP'],$cuotas)],$tablas);
    }

    /** Las secciones son de presentación. No modifican el filtro financiero ni sus totales. */
    public static function secciones(bool $reporte): array
    {
        $comunes=['resumen'=>'Resumen y totales','ingresos'=>'Detalle de ingresos','gastos'=>'Detalle de gastos',
            'ahorro'=>'Aportes, devoluciones y ajustes de metas','planes'=>'Planes de ahorro','ajustes'=>'Saldo inicial y ajustes'];
        return $reporte?$comunes+['categorias'=>'Distribución por categorías','metas'=>'Metas y reserva actual','graficas'=>'Gráfica mensual de ingresos y gastos']: $comunes;
    }

    public function seleccion(mixed $secciones,mixed $personalizar,bool $reporte): ?array
    {
        if($secciones===null&&$personalizar===null)return null;
        if($personalizar!=='true'||!is_array($secciones)||!array_is_list($secciones)||$secciones===[]||count($secciones)>count(self::secciones($reporte)))
            throw new MovimientoApiException(400,'BAD_REQUEST','Selecciona al menos una sección válida para exportar.');
        foreach($secciones as $v)if(!is_string($v)||!isset(self::secciones($reporte)[$v]))
            throw new MovimientoApiException(400,'BAD_REQUEST','La selección de secciones no es válida.');
        if(count(array_unique($secciones))!==count($secciones))throw new MovimientoApiException(400,'BAD_REQUEST','Hay secciones repetidas.');
        return $secciones;
    }

    public function personalizar(array $tablas,?array $secciones,bool $reporte): array
    {
        if($secciones===null)return $tablas;
        $mapa=['Resumen financiero'=>'resumen','Meses'=>'resumen','Totales historial'=>'resumen','Categorías'=>'categorias',
            'Reserva actual'=>'metas','Metas actuales'=>'metas','Ahorro del periodo'=>'ahorro','Tipos de aporte'=>'ahorro',
            'Ahorro por meta'=>'ahorro','Planes actuales'=>'planes','Cuotas del periodo'=>'planes'];
        $fuentes=['INGRESO'=>'ingresos','GASTO'=>'gastos','APORTE'=>'ahorro','PLAN'=>'planes','SALDO_INICIAL'=>'ajustes','AJUSTE_SALDO_INICIAL'=>'ajustes'];
        $salida=[];
        foreach($tablas as $t){
            if($t['nombre']==='Consulta'){
                $t['filas'][]=['Secciones',implode(', ',array_map(fn($k)=>self::secciones($reporte)[$k],$secciones))];
                $t['filas'][]=['Totales','Corresponden a todos los registros filtrados, no solo a las secciones incluidas.'];
                $salida[]=$t;
            }elseif($t['nombre']==='Historial'){
                if(array_intersect($secciones,array_values($fuentes))===[])continue;
                $t['filas']=array_values(array_filter($t['filas'],fn($fila)=>in_array($fuentes[explode(' #',$fila[2],2)[0]]??'', $secciones,true)));
                $salida[]=$t;
            }elseif(isset($mapa[$t['nombre']])&&in_array($mapa[$t['nombre']],$secciones,true))$salida[]=$t;
        }
        if($reporte&&in_array('graficas',$secciones,true)){
            foreach($tablas as $t)if($t['nombre']==='Meses'){
                $salida[]=$this->tabla('Gráfica mensual',['Mes','Ingresos COP','Gastos COP'],
                    array_map(fn($fila)=>[$fila[0],$fila[5],$fila[6]],$t['filas']));
                break;
            }
        }
        return $salida;
    }

    public function descargar(string $formato,string $nombre,array $tablas)
    {
        $total=0;
        foreach($tablas as $t){$total+=count($t['filas']);foreach($t['filas'] as $fila)foreach($fila as $v)if(is_string($v)&&mb_strlen($v)>self::MAX_TEXTO)throw new MovimientoApiException(400,'EXPORTACION_RANGO','Un texto excede el tamaño seguro de exportación.');}
        if($total>self::MAX_FILAS)throw new MovimientoApiException(400,'EXPORTACION_LIMITE','El documento supera el tamaño seguro de exportación.');
        if($formato==='pdf'){
            // Imagen fija del proyecto, sin acceso remoto ni rutas aportadas por el usuario.
            $rutaLogo=public_path('img/logo-pdf.png');
            // Conservar la identidad visual si falta el recurso optimizado.
            if(!is_readable($rutaLogo)) $rutaLogo=public_path('img/logo-pagina.png');
            $logo=is_readable($rutaLogo)?'data:image/png;base64,'.base64_encode(file_get_contents($rutaLogo)):null;
            $pdf=Pdf::loadView('historial.pdf',compact('nombre','tablas','logo'))->setPaper('a4','landscape')->setOption(['isRemoteEnabled'=>false,'isPhpEnabled'=>false,'isJavascriptEnabled'=>false]);
            $pdf->render();
            $dompdf=$pdf->getDomPDF();
            $canvas=$dompdf->getCanvas();
            $font=$dompdf->getFontMetrics()->getFont('DejaVu Sans','normal');
            $canvas->page_text(26,$canvas->get_height()-23,'Smart Ahorro | Información privada',$font,8,[0.27,0.38,0.37]);
            $canvas->page_text($canvas->get_width()-125,$canvas->get_height()-23,'Página {PAGE_NUM} / {PAGE_COUNT}',$font,8,[0.27,0.38,0.37]);
            $bytes=$pdf->output();
            $mime='application/pdf';
        }else if($formato==='xlsx'){
            $bytes=$this->xlsx($tablas);$mime='application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';
        }else abort(404);
        return response($bytes,200,['Content-Type'=>$mime,'Content-Disposition'=>'attachment; filename="'.$nombre.'.'.$formato.'"','Cache-Control'=>'private, no-store','X-Content-Type-Options'=>'nosniff']);
    }

    private function xml(string $v): string
    {
        return htmlspecialchars(preg_replace('/[^\x{9}\x{A}\x{D}\x{20}-\x{D7FF}\x{E000}-\x{FFFD}\x{10000}-\x{10FFFF}]/u','',$v)??'',ENT_XML1|ENT_QUOTES|ENT_SUBSTITUTE,'UTF-8');
    }

    /** Convierte únicamente campos temporales conocidos; preserva microsegundos y texto literal. */
    private function fechaExcel(string $cab, mixed $v): ?array
    {
        if(!is_string($v)) return null;
        if($cab==='Hora' && preg_match('/^(\d{2}):(\d{2}):(\d{2})$/D',$v,$m)){
            if((int)$m[1]>23 || (int)$m[2]>59 || (int)$m[3]>59) return null;
            return [((int)$m[1]*3600+(int)$m[2]*60+(int)$m[3])/86400,4];
        }
        if(!in_array($cab,['Fecha','Inicio','Fin','Límite','Fin planificado','Fecha referencia saldo','Generado (Colombia)','Corte','Contexto actual consultado en'],true)) return null;
        // Excel no conserva de forma exacta los microsegundos de una fecha serial.
        if(!preg_match('/^([0-9]{4}-[0-9]{2}-[0-9]{2})(?:[T ]([0-9]{2}:[0-9]{2}:[0-9]{2}))?$/D',$v,$m)) return null;
        $conHora=isset($m[2]);
        $texto=$m[1].($conHora?' '.$m[2]:'');
        $formato=$conHora?'Y-m-d H:i:s':'Y-m-d';
        $utc=new \DateTimeZone('UTC'); // calendario local, sin reinterpretar ni desplazar la hora.
        $fecha=\DateTimeImmutable::createFromFormat('!'.$formato,$texto,$utc);
        if(!$fecha || $fecha->format($formato)!==$texto || $m[1]<'1900-03-01') return null;
        $origen=new \DateTimeImmutable('1899-12-30',$utc);
        return [($fecha->getTimestamp()-$origen->getTimestamp())/86400,$conHora?5:3];
    }

    private function anchoExcel(string $cab): int
    {
        return match($cab){
            'Detalle y trazabilidad'=>58,'Valor'=>60,'Campo','Indicador'=>42,
            'Nombre','Categoría'=>32,'Referencia','Tipo','Estado','Corte'=>28,
            'Hora','Fecha','Inicio','Fin','Límite','Fin planificado'=>18,
            'ID','Meta ID','Plan ID','Mes','Parcial','Cantidad'=>15,
            default=>22,
        };
    }

    private function alturaExcel(array $fila,array $anchos,bool $cabecera): float
    {
        $lineas=1;
        foreach($fila as $k=>$v){
            if(!is_string($v)) continue;
            $n=0;
            foreach(preg_split('/\R/u',$v)?:[$v] as $linea){
                $n+=max(1,(int)ceil(mb_strwidth($linea,'UTF-8')/max(1,$anchos[$k]-3)));
            }
            $lineas=max($lineas,$n);
        }
        // Límite de altura de Excel; el texto completo se conserva en la celda.
        return min(409,max($cabecera?30:20,15*$lineas+7));
    }

    /** Misma imagen local del PDF, limitada al tamaño y formato previstos. */
    private function logoExcel(): ?array
    {
        foreach(['logo-pdf.png','logo-pagina.png'] as $archivo){
            $ruta=public_path('img/'.$archivo);
            if(!is_readable($ruta)||filesize($ruta)>1048576)continue;
            $tam=@getimagesize($ruta);
            if($tam===false||$tam[2]!==IMAGETYPE_PNG||$tam[0]<1||$tam[1]<1)continue;
            $bytes=file_get_contents($ruta);if($bytes===false)continue;
            $escala=min(72/$tam[0],72/$tam[1]);
            return ['bytes'=>$bytes,'cx'=>(int)round($tam[0]*$escala*9525),'cy'=>(int)round($tam[1]*$escala*9525)];
        }
        return null;
    }

    /** Gráfica opcional, basada exclusivamente en las filas ya calculadas por Spring Boot. */
    private function graficaExcel(array $tabla,int $primeraFila): string
    {
        $ultima=$primeraFila+count($tabla['filas'])-1;
        $nombre="'Gráfica mensual'!";
        $cat='';foreach($tabla['filas'] as $i=>$fila)$cat.='<c:pt idx="'.$i.'"><c:v>'.$this->xml((string)$fila[0]).'</c:v></c:pt>';
        $n=count($tabla['filas']);$series='';
        foreach([['Ingresos','B',1,'287D78'],['Gastos','C',2,'B66A5E']] as $i=>[$label,$col,$k,$color]){
            $val='';foreach($tabla['filas'] as $j=>$fila)$val.='<c:pt idx="'.$j.'"><c:v>'.json_encode($fila[$k],JSON_THROW_ON_ERROR).'</c:v></c:pt>';
            $categorias=$this->xml($nombre.'$A$'.$primeraFila.':$A$'.$ultima);
            $valores=$this->xml($nombre.'$'.$col.'$'.$primeraFila.':$'.$col.'$'.$ultima);
            $series.='<c:ser><c:idx val="'.$i.'"/><c:order val="'.$i.'"/><c:tx><c:v>'.$label.'</c:v></c:tx>'
                .'<c:spPr><a:solidFill><a:srgbClr val="'.$color.'"/></a:solidFill></c:spPr>'
                .'<c:cat><c:strRef><c:f>'.$categorias.'</c:f><c:strCache><c:ptCount val="'.$n.'"/>'.$cat.'</c:strCache></c:strRef></c:cat>'
                .'<c:val><c:numRef><c:f>'.$valores.'</c:f><c:numCache><c:formatCode>0.00</c:formatCode><c:ptCount val="'.$n.'"/>'.$val.'</c:numCache></c:numRef></c:val></c:ser>';
        }
        return '<c:chartSpace xmlns:c="http://schemas.openxmlformats.org/drawingml/2006/chart" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">'
            .'<c:lang val="es-CO"/><c:chart><c:plotArea><c:layout/><c:barChart><c:barDir val="col"/><c:grouping val="clustered"/><c:varyColors val="0"/>'
            .$series.'<c:gapWidth val="75"/><c:axId val="100"/><c:axId val="200"/></c:barChart>'
            .'<c:catAx><c:axId val="100"/><c:scaling><c:orientation val="minMax"/></c:scaling><c:delete val="0"/><c:axPos val="b"/><c:tickLblPos val="nextTo"/><c:crossAx val="200"/><c:crosses val="autoZero"/><c:auto val="1"/><c:lblAlgn val="ctr"/><c:lblOffset val="100"/></c:catAx>'
            .'<c:valAx><c:axId val="200"/><c:scaling><c:orientation val="minMax"/><c:min val="0"/></c:scaling><c:delete val="0"/><c:axPos val="l"/><c:majorGridlines/><c:numFmt formatCode="#,##0.00" sourceLinked="0"/><c:tickLblPos val="nextTo"/><c:crossAx val="100"/><c:crosses val="autoZero"/><c:crossBetween val="between"/></c:valAx>'
            .'</c:plotArea><c:legend><c:legendPos val="b"/><c:layout/><c:overlay val="0"/></c:legend><c:plotVisOnly val="1"/><c:dispBlanksAs val="gap"/></c:chart></c:chartSpace>';
    }

    /** OOXML mínimo, celdas de texto inline (sin fórmulas ni vínculos externos). */
    private function xlsx(array $tablas): string
    {
        if(!class_exists(ZipArchive::class))throw new MovimientoApiException(503,'EXPORTACION_NO_DISPONIBLE','La extensión ZIP de PHP no está disponible.');
        $path=tempnam(sys_get_temp_dir(),'sa-xlsx-');
        if($path===false)throw new \RuntimeException('No se pudo crear archivo temporal.');
        $zip=new ZipArchive();$abierto=false;
        try{
            if($zip->open($path,ZipArchive::OVERWRITE)!==true)throw new \RuntimeException('No se pudo abrir ZIP.');$abierto=true;
            $add=static function(string $p,string $v)use($zip){if(!$zip->addFromString($p,$v))throw new \RuntimeException('No se pudo escribir XLSX.');};
            $ns='http://schemas.openxmlformats.org/spreadsheetml/2006/main';$rel='http://schemas.openxmlformats.org/officeDocument/2006/relationships';$pkg='http://schemas.openxmlformats.org/package/2006/relationships';$decl='<?xml version="1.0" encoding="UTF-8" standalone="yes"?>';
            $sheets='';$rels='';$types='';
            $logo=$this->logoExcel();$desplazamiento=1; // Fila de identidad incluso sin imagen.
            $png=$logo===null?'':'<Default Extension="png" ContentType="image/png"/>';
            if($logo!==null)$add('xl/media/logo.png',$logo['bytes']);
            foreach($tablas as $i=>$t){$n=$i+1;$sheets.='<sheet name="'.$this->xml($t['nombre']).'" sheetId="'.$n.'" r:id="rId'.$n.'"/>';$rels.='<Relationship Id="rId'.$n.'" Type="'.$rel.'/worksheet" Target="worksheets/sheet'.$n.'.xml"/>';$types.='<Override PartName="/xl/worksheets/sheet'.$n.'.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>';
                $cols='';$anchos=[];
                foreach($t['cabeceras'] as $k=>$cab){
                    $width=$this->anchoExcel($cab);$anchos[]=$width;
                    $cols.='<col min="'.($k+1).'" max="'.($k+1).'" width="'.$width.'" customWidth="1"/>';
                }
                // El logo ocupa A1; el nombre visible se alinea en la celda siguiente.
                $colMarca=$logo===null?'A':'B';
                $rows='<row r="1" ht="66" customHeight="1"><c r="'.$colMarca.'1" s="7" t="inlineStr"><is><t>Smart Ahorro</t></is></c></row>';
                foreach(array_merge([$t['cabeceras']],$t['filas']) as $j=>$fila){
                    $rows.='<row r="'.($j+1+$desplazamiento).'" ht="'.$this->alturaExcel($fila,$anchos,$j===0).'" customHeight="1">';
                    foreach($fila as $k=>$v){
                        $ref=chr(65+$k).($j+1+$desplazamiento);
                        $cab=$t['cabeceras'][$k];
                        // En tablas de clave/valor, el nombre del campo determina el tipo temporal.
                        if($k===1 && in_array($t['cabeceras'][0],['Campo','Indicador'],true)) $cab=(string)$fila[0];
                        $fecha=$j===0?null:$this->fechaExcel($cab,$v);
                        if($fecha!==null){
                            $rows.='<c r="'.$ref.'" s="'.$fecha[1].'"><v>'.json_encode($fecha[0],JSON_THROW_ON_ERROR).'</v></c>';
                        }elseif(is_int($v)||is_float($v)){
                            $rows.='<c r="'.$ref.'" s="'.(is_int($v)?0:2).'"><v>'.json_encode($v,JSON_THROW_ON_ERROR).'</v></c>';
                        }else{
                            $rows.='<c r="'.$ref.'" t="inlineStr" s="'.($j===0?1:6).'"><is><t xml:space="preserve">'.$this->xml((string)$v).'</t></is></c>';
                        }
                    }
                    $rows.='</row>';
                }
                $ultima=chr(64+count($t['cabeceras']));
                $marca=$ultima>$colMarca?'<mergeCells count="1"><mergeCell ref="'.$colMarca.'1:'.$ultima.'1"/></mergeCells>':'';
                $filtro=count($t['filas'])>0?'<autoFilter ref="A'.(1+$desplazamiento).':'.$ultima.(count($t['filas'])+1+$desplazamiento).'"/>':'';
                $dibujo='';$esGrafica=$t['nombre']==='Gráfica mensual'&&count($t['filas'])>0;
                if($logo!==null||$esGrafica){
                    $dibujo='<drawing r:id="rIdLogo"/>';
                    $types.='<Override PartName="/xl/drawings/drawing'.$n.'.xml" ContentType="application/vnd.openxmlformats-officedocument.drawing+xml"/>';
                    $add('xl/worksheets/_rels/sheet'.$n.'.xml.rels',$decl.'<Relationships xmlns="'.$pkg.'"><Relationship Id="rIdLogo" Type="'.$rel.'/drawing" Target="../drawings/drawing'.$n.'.xml"/></Relationships>');
                    $relDibujo='';$anclas='';
                    if($logo!==null){
                        $relDibujo.='<Relationship Id="rIdImage" Type="'.$rel.'/image" Target="../media/logo.png"/>';
                        $cx=$logo['cx'];$cy=$logo['cy'];
                        $anclas.='<xdr:oneCellAnchor><xdr:from><xdr:col>0</xdr:col><xdr:colOff>45720</xdr:colOff><xdr:row>0</xdr:row><xdr:rowOff>45720</xdr:rowOff></xdr:from><xdr:ext cx="'.$cx.'" cy="'.$cy.'"/>'
                            .'<xdr:pic><xdr:nvPicPr><xdr:cNvPr id="1" name="Smart Ahorro" descr="Logo Smart Ahorro"/><xdr:cNvPicPr><a:picLocks noChangeAspect="1"/></xdr:cNvPicPr></xdr:nvPicPr><xdr:blipFill><a:blip r:embed="rIdImage"/><a:stretch><a:fillRect/></a:stretch></xdr:blipFill><xdr:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="'.$cx.'" cy="'.$cy.'"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></xdr:spPr></xdr:pic><xdr:clientData/></xdr:oneCellAnchor>';
                    }
                    if($esGrafica){
                        $types.='<Override PartName="/xl/charts/chart'.$n.'.xml" ContentType="application/vnd.openxmlformats-officedocument.drawingml.chart+xml"/>';
                        $add('xl/charts/chart'.$n.'.xml',$decl.$this->graficaExcel($t,2+$desplazamiento));
                        $relDibujo.='<Relationship Id="rIdChart" Type="'.$rel.'/chart" Target="../charts/chart'.$n.'.xml"/>';
                        $anclas.='<xdr:twoCellAnchor editAs="oneCell"><xdr:from><xdr:col>4</xdr:col><xdr:colOff>0</xdr:colOff><xdr:row>2</xdr:row><xdr:rowOff>0</xdr:rowOff></xdr:from><xdr:to><xdr:col>13</xdr:col><xdr:colOff>0</xdr:colOff><xdr:row>20</xdr:row><xdr:rowOff>0</xdr:rowOff></xdr:to>'
                            .'<xdr:graphicFrame><xdr:nvGraphicFramePr><xdr:cNvPr id="2" name="Actividad financiera"/><xdr:cNvGraphicFramePr/></xdr:nvGraphicFramePr><xdr:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/></xdr:xfrm><a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/chart"><c:chart xmlns:c="http://schemas.openxmlformats.org/drawingml/2006/chart" r:id="rIdChart"/></a:graphicData></a:graphic></xdr:graphicFrame><xdr:clientData/></xdr:twoCellAnchor>';
                    }
                    $add('xl/drawings/_rels/drawing'.$n.'.xml.rels',$decl.'<Relationships xmlns="'.$pkg.'">'.$relDibujo.'</Relationships>');
                    $add('xl/drawings/drawing'.$n.'.xml',$decl.'<xdr:wsDr xmlns:xdr="http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="'.$rel.'">'.$anclas.'</xdr:wsDr>');
                }
                $add('xl/worksheets/sheet'.$n.'.xml',$decl.'<worksheet xmlns="'.$ns.'" xmlns:r="'.$rel.'"><sheetViews><sheetView workbookViewId="0"><pane ySplit="'.(1+$desplazamiento).'" topLeftCell="A'.(2+$desplazamiento).'" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><cols>'.$cols.'</cols><sheetData>'.$rows.'</sheetData>'.$filtro.$marca.$dibujo.'</worksheet>');
            }
            $rels.='<Relationship Id="rIdStyles" Type="'.$rel.'/styles" Target="styles.xml"/>';
            $add('[Content_Types].xml',$decl.'<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/>'.$png.'<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>'.$types.'</Types>');
            $add('_rels/.rels',$decl.'<Relationships xmlns="'.$pkg.'"><Relationship Id="rId1" Type="'.$rel.'/officeDocument" Target="xl/workbook.xml"/></Relationships>');
            $add('xl/workbook.xml',$decl.'<workbook xmlns="'.$ns.'" xmlns:r="'.$rel.'"><bookViews><workbookView activeTab="0"/></bookViews><sheets>'.$sheets.'</sheets></workbook>');
            $add('xl/_rels/workbook.xml.rels',$decl.'<Relationships xmlns="'.$pkg.'">'.$rels.'</Relationships>');
            $add('xl/styles.xml',$decl.'<styleSheet xmlns="'.$ns.'"><numFmts count="3"><numFmt numFmtId="164" formatCode="yyyy-mm-dd"/><numFmt numFmtId="165" formatCode="hh:mm:ss"/><numFmt numFmtId="166" formatCode="yyyy-mm-dd hh:mm:ss"/></numFmts><fonts count="3"><font><sz val="11"/><name val="Calibri"/></font><font><b/><color rgb="FFFFFFFF"/><sz val="11"/><name val="Calibri"/></font><font><b/><color rgb="FF287D78"/><sz val="20"/><name val="Calibri"/></font></fonts><fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF287D78"/><bgColor indexed="64"/></patternFill></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="8"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment wrapText="1" vertical="center"/></xf><xf numFmtId="4" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="166" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyAlignment="1"><alignment wrapText="1" vertical="top"/></xf><xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="left" vertical="center" wrapText="1"/></xf></cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>');
            $ok=$zip->close();$abierto=false;if(!$ok)throw new \RuntimeException('No se pudo cerrar XLSX.');$bytes=file_get_contents($path);if($bytes===false)throw new \RuntimeException('No se pudo leer XLSX.');return $bytes;
        }finally{if($abierto)$zip->close();@unlink($path);}
    }
}
