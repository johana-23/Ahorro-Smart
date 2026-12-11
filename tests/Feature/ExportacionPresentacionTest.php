<?php

namespace Tests\Feature;

use App\Services\ExportacionFinancieraService;
use Barryvdh\DomPDF\Facade\Pdf;
use Tests\TestCase;
use ZipArchive;

class ExportacionPresentacionTest extends TestCase
{
    private function tablas(): array
    {
        return [
            ['nombre'=>'Consulta','cabeceras'=>['Campo','Valor'],'filas'=>[
                ['Inicio','2026-12-07'],['Generado (Colombia)','2026-12-07 10:41:56'],
                ['Corte','2026-12-07T10:41:56.056103'],['Usuario ID','417'],
            ]],
            ['nombre'=>'Historial','cabeceras'=>['Fecha','Hora','Referencia','Tipo','Detalle y trazabilidad','Monto COP','Anterior COP','Nuevo COP','Periódico COP'],'filas'=>[
                ['2026-12-07','10:41:39','INGRESO #717','Ingreso',"=1+1\nDescripción: <script>alert(1)</script>",250.00,'—','—','—'],
                ['2026-12-07','10:41:42.438731','APORTE #184','Aporte nuevo','Detalle',30.00,'—','—','—'],
                ['2026-12-07','Hora desconocida','GASTO #170','Gasto','Sin hora',150.00,'—','—','—'],
            ]],
            ['nombre'=>'Planes actuales','cabeceras'=>['ID','Meta ID'],'filas'=>[]],
        ];
    }

    public function test_excel_conserva_datos_y_mejora_formato_sin_formulas(): void
    {
        $respuesta=app(ExportacionFinancieraService::class)->descargar('xlsx','SmartAhorro-historial',$this->tablas());
        $this->assertSame(200,$respuesta->getStatusCode());
        $path=tempnam(sys_get_temp_dir(),'sa-test-');
        $zip=new ZipArchive();$abierto=false;
        try {
            file_put_contents($path,$respuesta->getContent());
            $this->assertTrue($zip->open($path)===true);$abierto=true;
            $ns='http://schemas.openxmlformats.org/spreadsheetml/2006/main';
            $hoja=function(int $n)use($zip,$ns){
                $doc=simplexml_load_string($zip->getFromName('xl/worksheets/sheet'.$n.'.xml'));
                $this->assertNotFalse($doc);$doc->registerXPathNamespace('s',$ns);return $doc;
            };
            $consulta=$hoja(1);$hist=$hoja(2);$vacia=$hoja(3);
            $celda=fn($doc,$ref)=>$doc->xpath('//s:c[@r="'.$ref.'"]')[0];
            $this->assertSame('3',(string)$celda($consulta,'B3')['s']);
            $this->assertSame('5',(string)$celda($consulta,'B4')['s']);
            $this->assertSame('2026-12-07T10:41:56.056103',(string)$celda($consulta,'B5')->is->t);
            $this->assertSame('417',(string)$celda($consulta,'B6')->is->t);
            $this->assertSame('3',(string)$celda($hist,'A3')['s']);
            $this->assertSame('4',(string)$celda($hist,'B3')['s']);
            $this->assertEqualsWithDelta((10*3600+41*60+39)/86400,(float)$celda($hist,'B3')->v,1e-10);
            $this->assertSame('10:41:42.438731',(string)$celda($hist,'B4')->is->t);
            $this->assertSame('Hora desconocida',(string)$celda($hist,'B5')->is->t);
            $this->assertSame('inlineStr',(string)$celda($hist,'E3')['t']);
            $this->assertSame("=1+1\nDescripción: <script>alert(1)</script>",(string)$celda($hist,'E3')->is->t);
            $this->assertSame('6',(string)$celda($hist,'E3')['s']);
            $this->assertEquals(250,(float)$celda($hist,'F3')->v);
            $this->assertSame('A2:I5',(string)$hist->autoFilter['ref']);
            $this->assertSame('frozen',(string)$hist->sheetViews->sheetView->pane['state']);
            $this->assertSame('2',(string)$hist->sheetViews->sheetView->pane['ySplit']);
            $this->assertSame('A3',(string)$hist->sheetViews->sheetView->pane['topLeftCell']);
            $this->assertSame(file_get_contents(public_path('img/logo-pdf.png')),$zip->getFromName('xl/media/logo.png'));
            foreach([1,2,3] as $n){
                $marca=$celda($hoja($n),'B1');
                $this->assertSame('Smart Ahorro',(string)$marca->is->t);
                $this->assertSame('7',(string)$marca['s']);
                $this->assertStringContainsString('rIdLogo',$zip->getFromName('xl/worksheets/sheet'.$n.'.xml'));
                $this->assertStringContainsString('../drawings/drawing'.$n.'.xml',$zip->getFromName('xl/worksheets/_rels/sheet'.$n.'.xml.rels'));
                $this->assertStringContainsString('rIdImage',$zip->getFromName('xl/drawings/drawing'.$n.'.xml'));
                $this->assertStringContainsString('../media/logo.png',$zip->getFromName('xl/drawings/_rels/drawing'.$n.'.xml.rels'));
            }
            $this->assertGreaterThan(20,(float)$hist->sheetData->row[2]['ht']);
            $this->assertCount(0,$hist->xpath('//s:f'));
            $this->assertCount(0,$vacia->xpath('//s:autoFilter'));
            $styles=simplexml_load_string($zip->getFromName('xl/styles.xml'));
            $this->assertNotFalse($styles);
            $this->assertSame('8',(string)$styles->cellXfs['count']);
            $this->assertSame('B1:I1',(string)$hist->mergeCells->mergeCell['ref']);
            $this->assertSame('2',(string)$styles->cellXfs->xf[7]['fontId']);
            $this->assertSame('FF287D78',(string)$styles->fonts->font[2]->color['rgb']);
            $this->assertSame('1',(string)$styles->cellXfs->xf[6]->alignment['wrapText']);
        } finally {if($abierto)$zip->close();@unlink($path);}
    }

    public function test_pdf_genera_documento_con_todas_las_secciones(): void
    {
        $tablas=$this->tablas();$nombre='SmartAhorro-historial';$logo=null;
        $html=view('historial.pdf',compact('tablas','nombre','logo'))->render();
        foreach(['Consulta','Historial','Planes actuales','No hay registros.','250,00','10:41:42.438731'] as $texto)
            $this->assertStringContainsString($texto,$html);
        $this->assertStringNotContainsString('<script>alert(1)</script>',$html);
        $this->assertStringNotContainsString('page-break-before:always',$html);
        $respuesta=app(ExportacionFinancieraService::class)->descargar('pdf',$nombre,$tablas);
        $this->assertSame(200,$respuesta->getStatusCode());
        $this->assertStringStartsWith('%PDF-',$respuesta->getContent());
    }

    public function test_pdf_logo_optimizado_y_tabla_extensa_divisible(): void
    {
        $ruta=public_path('img/logo-pdf.png');
        $this->assertFileExists($ruta);
        $dimensiones=getimagesize($ruta);
        $this->assertNotFalse($dimensiones);
        $this->assertSame(IMAGETYPE_PNG,$dimensiones[2]);
        $this->assertLessThanOrEqual(150,$dimensiones[0]);
        $this->assertLessThanOrEqual(190,$dimensiones[1]);
        $this->assertLessThan(filesize(public_path('img/logo-pagina.png')),filesize($ruta));

        $tablas=$this->tablas();
        $filas=[];
        for($i=1;$i<=80;$i++) {
            $filas[]=['2026-12-07','10:41:42.438731','INGRESO #'.$i,'Ingreso',
                'Movimiento de prueba '.$i,250.00,'—','—','—'];
        }
        $tablas[1]['filas']=$filas;
        $nombre='SmartAhorro-historial';
        $logo='data:image/png;base64,'.base64_encode(file_get_contents($ruta));
        $html=view('historial.pdf',compact('tablas','nombre','logo'))->render();
        $this->assertStringContainsString('thead tr { page-break-after: avoid; }',$html);
        $this->assertStringContainsString('tbody tr.primera-fila { page-break-before: avoid; }',$html);
        $this->assertStringContainsString('Movimiento de prueba 1',$html);
        $this->assertStringContainsString('Movimiento de prueba 80',$html);
        $this->assertStringContainsString('class="seccion"',$html);
        $pdf=Pdf::loadHTML($html)->setPaper('a4','landscape')->setOption([
            'isRemoteEnabled'=>false,'isPhpEnabled'=>false,'isJavascriptEnabled'=>false,
        ]);
        $pdf->render();
        $this->assertGreaterThan(1,$pdf->getDomPDF()->getCanvas()->get_page_count());
        $this->assertStringStartsWith('%PDF-',$pdf->output());
    }

    public function test_exportacion_personalizada_mantiene_consulta_y_filtra_solo_contenido(): void
    {
        $servicio=app(ExportacionFinancieraService::class);
        $seleccion=$servicio->seleccion(['gastos'],'true',false);
        $tablas=$servicio->personalizar($this->tablas(),$seleccion,false);
        $this->assertSame(['Consulta','Historial'],array_column($tablas,'nombre'));
        $this->assertCount(1,$tablas[1]['filas']);
        $this->assertSame('GASTO #170',$tablas[1]['filas'][0][2]);
        $this->assertSame('Secciones',$tablas[0]['filas'][4][0]);
        $this->assertSame('Detalle de gastos',$tablas[0]['filas'][4][1]);
        $this->expectException(\App\Services\Api\MovimientoApiException::class);
        $servicio->seleccion([], 'true',false);
    }

    public function test_grafica_opcional_excel_con_logo_y_valores(): void
    {
        $servicio=app(ExportacionFinancieraService::class);
        $tablas=$this->tablas();
        $tablas[]=['nombre'=>'Meses','cabeceras'=>['Mes','Inicio','Fin','Corte','Parcial','Ingresos COP','Gastos COP','Balance COP','Cantidad ingresos','Cantidad gastos'],
            'filas'=>[['2026-12','2026-12-01','2026-12-07','2026-12-07T10:00:00','Sí',250.0,150.0,100.0,1,1]]];
        $seleccion=$servicio->seleccion(['graficas'],'true',true);
        $tablas=$servicio->personalizar($tablas,$seleccion,true);
        $this->assertSame(['Consulta','Gráfica mensual'],array_column($tablas,'nombre'));
        $this->assertSame([['2026-12',250.0,150.0]],$tablas[1]['filas']);
        $respuesta=$servicio->descargar('xlsx','SmartAhorro-reportes',$tablas);
        $path=tempnam(sys_get_temp_dir(),'sa-grafica-');$zip=new ZipArchive();$abierto=false;
        try {
            file_put_contents($path,$respuesta->getContent());
            $this->assertTrue($zip->open($path)===true);$abierto=true;
            $chart=$zip->getFromName('xl/charts/chart2.xml');
            $this->assertIsString($chart);
            $this->assertStringContainsString('<c:v>250</c:v>',$chart);
            $this->assertStringContainsString('<c:v>150</c:v>',$chart);
            $this->assertStringContainsString('rIdImage',$zip->getFromName('xl/drawings/drawing2.xml'));
            $this->assertNotFalse($zip->getFromName('xl/media/logo.png'));
            $hoja=simplexml_load_string($zip->getFromName('xl/worksheets/sheet2.xml'));
            $hoja->registerXPathNamespace('s','http://schemas.openxmlformats.org/spreadsheetml/2006/main');
            $this->assertSame('Smart Ahorro',(string)$hoja->xpath('//s:c[@r="B1"]')[0]->is->t);
            $this->assertSame('B1:C1',(string)$hoja->mergeCells->mergeCell['ref']);
        } finally {if($abierto)$zip->close();@unlink($path);}
    }

}
