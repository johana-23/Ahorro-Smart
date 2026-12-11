<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class ReporteIntegrationTest extends TestCase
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
        $mov=['cantidad'=>1,'aportesNuevosBrutos'=>100,'devolucionesBrutas'=>0,'transferenciasNetas'=>100,'variacionReservaDeclarada'=>0,'registrosInconsistentes'=>0,'tipos'=>[['tipo'=>'normal','cantidad'=>1,'montoBruto'=>100]]];
        $corte='2026-11-30T23:59:59.999999'; $actual='2026-12-07T09:00:00';
        return ['resumen'=>['usuarioId'=>$id,'moneda'=>'COP','zonaHoraria'=>'America/Bogota','inicio'=>'2026-11-01','fin'=>'2026-11-30','cortePeriodo'=>$corte,'incluyeDiaEnCurso'=>false,'ingresos'=>2500,'gastos'=>500,'balance'=>2000,'cantidadIngresos'=>1,'cantidadGastos'=>1,'gastosFijos'=>0,'gastosVariables'=>500,'porcentajeVariable'=>100,'gastosSinClasificar'=>500,'cantidadGastosSinClasificar'=>1,'movimientosSinHora'=>1,'estadoDatos'=>'CON_MOVIMIENTOS','contextoActual'=>['consultadoEn'=>$actual,'capacidadAhorro'=>['capacidadMensual'=>null,'estado'=>'INCOMPLETA'],'saldoDisponible'=>null,'fechaReferenciaSaldo'=>null]],
            'meses'=>[['mes'=>'2026-11','inicio'=>'2026-11-01','fin'=>'2026-11-30','corte'=>$corte,'parcial'=>false,'ingresos'=>2500,'gastos'=>500,'balance'=>2000,'cantidadIngresos'=>1,'cantidadGastos'=>1]],
            'categorias'=>[['categoriaId'=>null,'nombre'=>'Sin clasificar','monto'=>500,'cantidad'=>1,'porcentaje'=>100,'gastosFijos'=>0,'gastosVariables'=>500]],
            'ahorro'=>['inicio'=>'2026-11-01','fin'=>'2026-11-30','cortePeriodo'=>$corte,'consultadoEn'=>$actual,'reservaActual'=>['total'=>300,'enMetasCanceladas'=>0,'metasEnProgreso'=>1,'metasCumplidas'=>0,'metasCanceladas'=>0],'movimientosPeriodo'=>$mov,
                'metas'=>[['id'=>7,'nombre'=>'Viaje <script>alert(1)</script>','estadoActual'=>'en_progreso','fechaInicio'=>'2026-11-01','fechaLimiteActual'=>'2027-01-01','objetivoActual'=>1000,'reservaActual'=>300,'progresoActual'=>30,'faltanteObjetivoActual'=>700,'movimientosPeriodo'=>$mov]],
                'planes'=>[['id'=>9,'metaId'=>7,'estadoActual'=>'activo','fechaInicio'=>'2026-11-01','fechaFinPlanificada'=>'2027-01-01','frecuencia'=>'semanal','montoPeriodico'=>100,'cuotasPeriodo'=>['cantidad'=>4,'montoProgramado'=>400,'creditoActual'=>100,'pendienteActual'=>300,'cantidadVencidasActivas'=>3,'pendienteVencidoActivo'=>300]]]]];
    }
    private function preparar(array $d,int $status=200): void
    {
        // Reemplazar las simulaciones anteriores sin permitir tráfico HTTP real.
        Http::swap(new \Illuminate\Http\Client\Factory($this->app['events']));
        Http::preventStrayRequests();
        Http::fake(fn($r)=>match(parse_url($r->url(),PHP_URL_PATH)){
            '/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),
            '/api/v1/perfil'=>Http::response(['usuarioId'=>123,'nombreUsuario'=>'Johana']),
            '/api/v1/reportes'=>Http::response($d,$status),default=>Http::response([],404),
        });
    }
    private function ruta(): string {return '/reportes?inicio=2026-11-01&fin=2026-11-30';}
    public function test_sesion_periodo_datos_y_escape(): void
    {
        $this->get('/reportes')->assertRedirect(route('login')); Http::assertNothingSent();
        $this->preparar($this->datos());
        $this->withSession($this->sesion())->get($this->ruta())->assertOk()->assertSee('Johana')->assertSee('2.500,00')->assertSee('No determinado')->assertSee('Sin clasificar')->assertSee('Plan #9')->assertSee('Crédito neto actual')->assertSee('aria-label="Gastos fijos y variables por categoría"', false)->assertSee('finanzas-progreso gastos', false)->assertSee('data-theme-toggle', false)->assertDontSee('<script>alert(1)</script>',false)->assertDontSee('cdn.jsdelivr.net/npm/chart.js',false);
        Http::assertSent(function($r){parse_str(parse_url($r->url(),PHP_URL_QUERY)??'',$q);return $r->method()==='GET'&&parse_url($r->url(),PHP_URL_PATH)==='/api/v1/reportes'&&$q===['inicio'=>'2026-11-01','fin'=>'2026-11-30']&&$r->hasHeader('Authorization','Bearer access-prueba');});
    }
    public function test_filtros_invalidos_no_consultan_reportes(): void
    {
        $this->preparar($this->datos());
        foreach(['usuarioId=999','inicio=2026-11-01','inicio=2026-02-30&fin=2026-03-01','inicio[]=2026-11-01&fin=2026-11-30','inicio=2000-01-01&fin=2026-11-30'] as $q)
            $this->withSession($this->sesion())->get('/reportes?'.$q)->assertStatus(400);
        Http::assertNotSent(fn($r)=>parse_url($r->url(),PHP_URL_PATH)==='/api/v1/reportes');
    }
    public function test_identidad_ajena(): void
    {
        $this->preparar($this->datos(999));
        $this->withSession($this->sesion())->get($this->ruta())->assertStatus(502)->assertDontSee('Viaje');
    }
    public function test_respuesta_incompleta_y_referencia_ajena(): void
    {
        $d=$this->datos(); unset($d['ahorro']['planes'][0]['cuotasPeriodo']['creditoActual']); $this->preparar($d);
        $this->withSession($this->sesion())->get($this->ruta())->assertStatus(502);
        $d=$this->datos(); $d['ahorro']['planes'][0]['metaId']=99; $this->preparar($d);
        $this->withSession($this->sesion())->get($this->ruta())->assertStatus(502);
    }
    public function test_sin_movimientos_y_sin_metas(): void
    {
        $d=$this->datos(); $a=&$d['resumen'];
        foreach(['ingresos','gastos','balance','cantidadIngresos','cantidadGastos','gastosFijos','gastosVariables','gastosSinClasificar','cantidadGastosSinClasificar','movimientosSinHora'] as $k)$a[$k]=0;
        $a['porcentajeVariable']=null; $a['estadoDatos']='SIN_MOVIMIENTOS';
        foreach(['ingresos','gastos','balance','cantidadIngresos','cantidadGastos'] as $k)$d['meses'][0][$k]=0;
        $d['categorias']=[]; $s=&$d['ahorro']; $s['metas']=[]; $s['planes']=[];
        foreach($s['reservaActual'] as $k=>$v)$s['reservaActual'][$k]=0;
        foreach($s['movimientosPeriodo'] as $k=>$v)$s['movimientosPeriodo'][$k]=$k==='tipos'?[]:0;
        $this->preparar($d);
        $this->withSession($this->sesion())->get($this->ruta())->assertOk()->assertSee('Sin movimientos registrados')->assertSee('No hay metas registradas')->assertSee('No hay planes registrados')->assertSee('No hay gastos por categoría');
    }
    public function test_error_api(): void
    {
        $this->preparar([],503);
        $this->withSession($this->sesion())->get($this->ruta())->assertStatus(503)->assertDontSee('Viaje');
    }
    public function test_exportacion_reporte_y_detalle_consistentes(): void
    {
        $d=$this->datos();$h=['usuarioId'=>123,'moneda'=>'COP','zonaHoraria'=>'America/Bogota','inicio'=>'2026-11-01','fin'=>'2026-11-30','cortePeriodo'=>$d['resumen']['cortePeriodo'],'incluyeDiaEnCurso'=>false,'filtros'=>['tipo'=>null,'categoriaId'=>null,'sinClasificar'=>false],'pagina'=>1,'tamano'=>500,'totalRegistros'=>0,'totalPaginas'=>0,'totales'=>['ingresos'=>0,'gastos'=>0,'balance'=>0,'cantidadIngresos'=>0,'cantidadGastos'=>0,'cantidadAportes'=>0,'aportesNuevos'=>0,'devoluciones'=>0,'transferenciasNetasAReserva'=>0,'variacionReservaDeclarada'=>0,'aportesConOrigenInconsistente'=>0,'saldoInicialOriginalRegistrado'=>null,'diferenciaAjustesSaldoInicial'=>0,'cantidadAjustesSaldoInicial'=>0,'cantidadVersionesPlan'=>0,'registrosSinHora'=>0],'registros'=>[]];
        $d['resumen']['ingresos']=0;$d['resumen']['gastos']=0;$d['resumen']['balance']=0;
        $d['resumen']['cantidadIngresos']=0;$d['resumen']['cantidadGastos']=0;$d['resumen']['estadoDatos']='SIN_MOVIMIENTOS';
        foreach(['gastosVariables','gastosSinClasificar','cantidadGastosSinClasificar','movimientosSinHora'] as $k)$d['resumen'][$k]=0;
        $d['resumen']['porcentajeVariable']=null;$d['categorias']=[];
        foreach(['ingresos','gastos','balance','cantidadIngresos','cantidadGastos'] as $k)$d['meses'][0][$k]=0;
        $d['ahorro']['metas']=[];$d['ahorro']['planes']=[];
        foreach($d['ahorro']['reservaActual'] as $k=>$v)$d['ahorro']['reservaActual'][$k]=0;
        foreach($d['ahorro']['movimientosPeriodo'] as $k=>$v)$d['ahorro']['movimientosPeriodo'][$k]=$k==='tipos'?[]:0;
        Http::fake(fn($r)=>match(parse_url($r->url(),PHP_URL_PATH)){'/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'/api/v1/reportes/exportacion'=>Http::response(['reporte'=>$d,'historial'=>$h]),default=>Http::response([],404)});
        $q='?inicio=2026-11-01&fin=2026-11-30';
        $this->withSession($this->sesion())->get('/reportes/exportar/pdf'.$q)->assertOk()->assertHeader('Content-Type','application/pdf');
        $this->withSession($this->sesion())->get('/reportes/exportar/xlsx'.$q)->assertOk()->assertHeader('Content-Type','application/vnd.openxmlformats-officedocument.spreadsheetml.sheet');
        // Verificar rechazo de un detalle cuya identidad no corresponde a la sesión.
        $h['usuarioId']=999;
        Http::swap(new \Illuminate\Http\Client\Factory($this->app['events']));
        Http::preventStrayRequests();
        Http::fake(fn($r)=>match(parse_url($r->url(),PHP_URL_PATH)){'/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'/api/v1/reportes/exportacion'=>Http::response(['reporte'=>$d,'historial'=>$h]),default=>Http::response([],404)});
        $this->withSession($this->sesion())->get('/reportes/exportar/pdf?inicio=2026-11-01&fin=2026-11-30')->assertStatus(502);
    }

    public function test_rbac_reportes_sin_permisos_adicionales_conserva_exportaciones_y_oculta_enlaces(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response(array_replace($this->identidadFinanciera(), ['roles'=>[['codigo'=>'PERSONALIZADO','nombre'=>'Personalizado']], 'permisos'=>['FIN_REPORTES']])),
            '*/api/v1/reportes?*'=>Http::response($this->datos())]);
        $this->withSession($this->sesion())->get($this->ruta())->assertOk()->assertSee('Descargar PDF')->assertSee('Descargar Excel')
            ->assertSee('Plan #9')->assertDontSee('Ver historial del período')->assertDontSee('Consultar meta')->assertDontSee('Consultar versión');
        Http::assertSentCount(2);
    }
    public function test_reporte_multicriterio_reenvia_los_filtros(): void
    {
        $d=$this->datos();
        $d['filtros']=['tipo'=>null,'categoriaId'=>null,'sinClasificar'=>false,'tipos'=>['INGRESO','GASTO'],'incluirSinClasificar'=>true,'montoMin'=>50];
        $d['opciones']=['categorias'=>[],'metas'=>[['id'=>7,'nombre'=>'Viaje']]];
        $this->preparar($d);
        $q='inicio=2026-11-01&fin=2026-11-30&tipos[]=INGRESO&tipos[]=GASTO&incluirSinClasificar=true&montoMin=50';
        $this->withSession($this->sesion())->get('/reportes?'.$q)->assertOk()->assertSee('Filtros avanzados')->assertSee('Personalizar exportación');
        Http::assertSent(function($r){parse_str(parse_url($r->url(),PHP_URL_QUERY)??'',$q);return parse_url($r->url(),PHP_URL_PATH)==='/api/v1/reportes'
            &&($q['tipos']??null)==='INGRESO,GASTO'&&($q['incluirSinClasificar']??null)==='true'&&($q['montoMin']??null)==='50';});
        $d['filtros']['montoMin']=60;$this->preparar($d);
        $this->withSession($this->sesion())->get('/reportes?'.$q)->assertStatus(502);
    }

}
