<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class HistorialIntegrationTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url'=>'http://127.0.0.1:8080','session.block_store'=>'array']);
        Http::preventStrayRequests();
    }
    private function sesion(): array
    {
        return ['spring_auth'=>['user_id'=>123,'access_token'=>'access-prueba','refresh_token'=>str_repeat('a',43),'expires_at'=>time()+500,'refresh_expires_at'=>time()+3600]];
    }
    private function datos(int $id=123): array
    {
        $fila = array_fill_keys(['hora','origenIngreso','metaId','metaNombre','aporteOrigenId','tipoAporteOrigen','cuotaId','motivo','montoAnterior','montoNuevo','usuarioResponsableId','montoPeriodico','frecuencia','estadoPlanActual','fechaFinPlan'],null);
        $fila += ['fuente'=>'GASTO','id'=>7,'tipo'=>'gasto','fecha'=>'2026-11-02','monto'=>100.25,'descripcion'=>'Compra <script>alert(1)</script>','categoriaId'=>8,'categoria'=>'Otros','tipoGasto'=>'variable'];
        return ['usuarioId'=>$id,'moneda'=>'COP','zonaHoraria'=>'America/Bogota','inicio'=>'2026-11-01','fin'=>'2026-11-30','cortePeriodo'=>'2026-11-30T23:59:59.999999','incluyeDiaEnCurso'=>false,
            'filtros'=>['tipo'=>'GASTO','categoriaId'=>8,'sinClasificar'=>false],'pagina'=>2,'tamano'=>1,'totalRegistros'=>2,'totalPaginas'=>2,
            'totales'=>['ingresos'=>0,'gastos'=>300.50,'balance'=>-300.50,'cantidadIngresos'=>0,'cantidadGastos'=>2,'cantidadAportes'=>0,'aportesNuevos'=>0,'devoluciones'=>0,'transferenciasNetasAReserva'=>0,'variacionReservaDeclarada'=>0,'aportesConOrigenInconsistente'=>0,'saldoInicialOriginalRegistrado'=>null,'diferenciaAjustesSaldoInicial'=>0,'cantidadAjustesSaldoInicial'=>0,'cantidadVersionesPlan'=>0,'registrosSinHora'=>1], 'registros'=>[$fila]];
    }
    private function preparar(array $datos,int $status=200): void
    {
        // Reemplazar las simulaciones anteriores sin permitir tráfico HTTP real.
        Http::swap(new \Illuminate\Http\Client\Factory($this->app['events']));
        Http::preventStrayRequests();
        Http::fake(fn($r)=>match(parse_url($r->url(),PHP_URL_PATH)) {
            '/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),
            '/api/v1/perfil'=>Http::response(['usuarioId'=>123,'nombreUsuario'=>'Johana']),
            '/api/v1/categorias'=>Http::response([['id'=>8,'nombreCategoria'=>'Otros']]),
            '/api/v1/historial'=>Http::response($datos,$status),default=>Http::response([],404),
        });
    }
    private function ruta(): string {return '/historial?inicio=2026-11-01&fin=2026-11-30&tipo=GASTO&categoriaId=8&pagina=2&tamano=1';}
    public function test_sesion_filtros_totales_y_escape(): void
    {
        $this->get('/historial')->assertRedirect(route('login')); Http::assertNothingSent();
        $this->preparar($this->datos());
        $this->withSession($this->sesion())->get($this->ruta())->assertOk()
            ->assertSee('Johana')->assertSee('300,50')->assertSee('100,25')->assertSee('Hora desconocida')->assertSee('No determinado')
            ->assertSee('Página 2 de 2')->assertSee('Anterior')->assertSee('aria-label="Registros del historial financiero"', false)->assertSee('rel="prev"', false)->assertSee('data-theme-toggle', false)->assertDontSee('<script>alert(1)</script>',false);
        Http::assertSent(function($r){parse_str(parse_url($r->url(),PHP_URL_QUERY)??'',$q);return $r->method()==='GET'&&parse_url($r->url(),PHP_URL_PATH)==='/api/v1/historial'&&$q===['inicio'=>'2026-11-01','fin'=>'2026-11-30','tipo'=>'GASTO','categoriaId'=>'8','pagina'=>'2','tamano'=>'1']&&$r->hasHeader('Authorization','Bearer access-prueba');});
    }
    public function test_filtros_invalidos_no_llegan_al_historial(): void
    {
        $this->preparar($this->datos());
        foreach(['usuarioId=999','tipo=INGRESO&categoriaId=8','pagina=0','tamano=51','inicio=2026-11-01','categoriaId[]=8','inicio=2026-02-30&fin=2026-03-01'] as $q)
            $this->withSession($this->sesion())->get('/historial?'.$q)->assertStatus(400);
        Http::assertNotSent(fn($r)=>parse_url($r->url(),PHP_URL_PATH)==='/api/v1/historial');
    }
    public function test_rechaza_identidad_y_respuesta_invalida(): void
    {
        $this->preparar($this->datos(999));
        $this->withSession($this->sesion())->get($this->ruta())->assertStatus(502)->assertDontSee('Compra');
    }
    public function test_rechaza_respuesta_incompleta(): void
    {
        $d=$this->datos();unset($d['totales']['balance']);$this->preparar($d);
        $this->withSession($this->sesion())->get($this->ruta())->assertStatus(502);
    }
    public function test_sin_clasificar_y_pagina_vacia(): void
    {
        $d=$this->datos();$d['filtros']=['tipo'=>null,'categoriaId'=>null,'sinClasificar'=>true];
        $d['pagina']=1;$d['tamano']=20;$d['totalPaginas']=0;$d['totalRegistros']=0;$d['registros']=[];
        foreach($d['totales'] as $k=>$v) if($v!==null)$d['totales'][$k]=0;
        $this->preparar($d);
        $this->withSession($this->sesion())->get('/historial?categoriaId=sin')->assertOk()->assertSee('No hay registros');
        Http::assertSent(fn($r)=>str_contains($r->url(),'/historial?sinClasificar=true&pagina=1&tamano=20'));
    }
    public function test_error_api_historial(): void
    {
        $this->preparar([],503);
        $this->withSession($this->sesion())->get($this->ruta())->assertStatus(503)->assertDontSee('Compra');
    }
    public function test_exportacion_completa_y_privada(): void
    {
        $this->get('/historial/exportar/pdf')->assertRedirect(route('login'));
        $d=$this->datos();$d['pagina']=1;$d['tamano']=500;$d['totalPaginas']=1;
        $otra=$d['registros'][0];$otra['id']=8;$otra['descripcion']='=1+1';$otra['monto']=200.25;$d['registros'][]=$otra;
        Http::fake(fn($r)=>match(parse_url($r->url(),PHP_URL_PATH)){
            '/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'/api/v1/historial/exportacion'=>Http::response($d),default=>Http::response([],404)});
        $url='/historial/exportar/';$q='?inicio=2026-11-01&fin=2026-11-30&tipo=GASTO&categoriaId=8';
        $pdf=$this->withSession($this->sesion())->get($url.'pdf'.$q)->assertOk()->assertHeader('Content-Type','application/pdf');
        $this->assertStringStartsWith('%PDF-',$pdf->getContent());
        $this->assertTrue(class_exists(\ZipArchive::class), 'La extensión ZIP debe estar habilitada.');
        {
            $excel=$this->withSession($this->sesion())->get($url.'xlsx'.$q)->assertOk()->assertHeader('Content-Type','application/vnd.openxmlformats-officedocument.spreadsheetml.sheet');
            $this->assertStringStartsWith('PK',$excel->getContent());
            $p=tempnam(sys_get_temp_dir(),'sa-test-');file_put_contents($p,$excel->getContent());$z=new \ZipArchive();
            try{$this->assertTrue($z->open($p)===true);$xml=$z->getFromName('xl/worksheets/sheet3.xml');$this->assertStringContainsString('=1+1',$xml);$this->assertStringNotContainsString('<f>',$xml);$this->assertStringContainsString('GASTO #8',$xml);$z->close();}finally{unlink($p);}
        }
        $this->withSession($this->sesion())->get($url.'pdf'.$q.'&pagina=1')->assertStatus(400);
    }
    public function test_multicriterio_normaliza_listas_y_conserva_enlaces(): void
    {
        $d=$this->datos();$d['pagina']=1;$d['tamano']=20;$d['totalRegistros']=1;$d['totalPaginas']=1;
        $d['filtros']=['tipo'=>null,'categoriaId'=>null,'sinClasificar'=>false,'tipos'=>['INGRESO','GASTO'],'categorias'=>[8,9],
            'tiposGasto'=>['variable'],'montoMin'=>50,'orden'=>'monto_mayor'];
        $d['opciones']=['categorias'=>[['id'=>8,'nombre'=>'Otros'],['id'=>9,'nombre'=>'Salud']],'metas'=>[]];
        $this->preparar($d);
        $q='inicio=2026-11-01&fin=2026-11-30&tipos[]=INGRESO&tipos[]=GASTO&categorias[]=8&categorias[]=9&tiposGasto[]=variable&montoMin=50&orden=monto_mayor';
        $this->withSession($this->sesion())->get('/historial?'.$q)->assertOk()->assertSee('Filtros avanzados')->assertSee('Personalizar exportación')->assertSee('Salud');
        Http::assertSent(function($r){parse_str(parse_url($r->url(),PHP_URL_QUERY)??'',$q);return parse_url($r->url(),PHP_URL_PATH)==='/api/v1/historial'
            &&($q['tipos']??null)==='INGRESO,GASTO'&&($q['categorias']??null)==='8,9'&&($q['montoMin']??null)==='50';});
        Http::assertNotSent(fn($r)=>parse_url($r->url(),PHP_URL_PATH)==='/api/v1/categorias');
        $d['filtros']['categorias']=[8];$this->preparar($d);
        $this->withSession($this->sesion())->get('/historial?'.$q)->assertStatus(502);
    }

    public function test_multicriterio_rechaza_listas_y_rangos_invalidos(): void
    {
        $this->preparar($this->datos());
        foreach(['tipos[]=GASTO&tipos[]=GASTO','categorias[]=-1','montoMin=100&montoMax=10','montoMin=1.001','orden=invalido','tipos[]=AJENO','metas[a]=2'] as $q)
            $this->withSession($this->sesion())->get('/historial?'.$q)->assertStatus(400);
        Http::assertNotSent(fn($r)=>parse_url($r->url(),PHP_URL_PATH)==='/api/v1/historial');
    }

}
