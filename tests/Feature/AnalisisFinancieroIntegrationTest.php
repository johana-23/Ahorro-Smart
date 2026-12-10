<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class AnalisisFinancieroIntegrationTest extends TestCase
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

    private function datos(int $id = 123): array
    {
        $periodo = ['inicio'=>'2026-11-01','fin'=>'2026-11-30','cortePeriodo'=>'2026-11-30T23:59:59.999999'];
        $resumen = $periodo + ['usuarioId'=>$id,'moneda'=>'COP','zonaHoraria'=>'America/Bogota','incluyeDiaEnCurso'=>false,
            'ingresos'=>1500,'gastos'=>500,'balance'=>1000,'cantidadIngresos'=>1,'cantidadGastos'=>2,'gastosFijos'=>0,'gastosVariables'=>500,
            'porcentajeVariable'=>100,'gastosSinClasificar'=>0,'cantidadGastosSinClasificar'=>0,'movimientosSinHora'=>0,'estadoDatos'=>'CON_MOVIMIENTOS',
            'contextoActual'=>['consultadoEn'=>'2026-12-06T12:00:00','capacidadAhorro'=>['estado'=>'INCOMPLETA','capacidadMensual'=>null],'saldoDisponible'=>null,'fechaReferenciaSaldo'=>null]];
        $categoria = ['categoriaId'=>1,'nombre'=>'Alimentación','total'=>500,'cantidad'=>2,'fijos'=>0,'variables'=>500,'diasConGastos'=>2,'diasConGastosVariables'=>2,'promedioPorRegistro'=>250,'porcentajeGastos'=>100,'totalAnterior'=>null,'variacionMonto'=>null,'variacionPorcentaje'=>null];
        return ['patrones'=>['resumen'=>$resumen,'diasPeriodo'=>30,'categorias'=>[$categoria],'comparacion'=>null,'oportunidades'=>[]],
            'recomendaciones'=>$periodo + ['fuente'=>'REGLAS_INTERNAS','moneda'=>'COP','advertencias'=>['Verifica tus registros.'],'recomendaciones'=>[['codigo'=>'REVISAR_CONCENTRACION','prioridad'=>'MEDIA','titulo'=>'Revisar alimentación','accion'=>'Revisa el presupuesto.','explicacion'=>'Categoría con concentración.','categoriaId'=>1,'evidencias'=>[['indicador'=>'montoCategoria','valor'=>500,'unidad'=>'COP']]]]],'datosSuficientesIa'=>true];
    }

    private function preparar(array $datos, int $status = 200): void
    {
        Http::fake(fn($r)=>match(parse_url($r->url(), PHP_URL_PATH)) {
            '/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),
            '/api/v1/perfil'=>Http::response(['usuarioId'=>123,'nombreUsuario'=>'Johana']),
            '/api/v1/analisis-financiero'=>Http::response($datos,$status),
            default=>Http::response([],404),
        });
    }

    public function test_consulta_autenticada_con_periodo_y_evidencias(): void
    {
        $this->get('/analisis-financiero')->assertRedirect(route('login'));
        Http::assertNothingSent();
        $this->preparar($this->datos());
        $this->withSession($this->sesion())->get('/analisis-financiero?inicio=2026-11-01&fin=2026-11-30&usuarioId=999')
            ->assertOk()->assertSee('Johana')->assertSee('Alimentación')->assertSee('Revisar alimentación')->assertSee('Desconocida (perfil incompleto)')->assertSee('No calculable')->assertSee('aria-label="Frecuencia y variación por categoría"', false)->assertSee('finanzas-progreso', false)->assertSee('Prioridad Media')->assertSee('data-theme-toggle', false);
        Http::assertSent(function($r) {
            parse_str(parse_url($r->url(), PHP_URL_QUERY) ?? '', $q);
            return $r->method()==='GET' && parse_url($r->url(),PHP_URL_PATH)==='/api/v1/analisis-financiero'
                && $q===['inicio'=>'2026-11-01','fin'=>'2026-11-30'] && $r->hasHeader('Authorization','Bearer access-prueba');
        });
    }

    public function test_periodos_invalidos_no_consultan_el_analisis(): void
    {
        $this->preparar($this->datos());
        foreach (['inicio=2026-11-01','inicio=2026-02-30&fin=2026-03-01','inicio=2026-12-01&fin=2026-11-01','inicio[]=2026-11-01&fin=2026-11-30'] as $q) {
            $this->withSession($this->sesion())->get('/analisis-financiero?'.$q)->assertStatus(400);
        }
        Http::assertNotSent(fn($r)=>parse_url($r->url(), PHP_URL_PATH)==='/api/v1/analisis-financiero');
    }

    public function test_rechaza_identidad_distinta(): void
    {
        $this->preparar($this->datos(999));
        $this->withSession($this->sesion())->get('/analisis-financiero')->assertStatus(502)->assertDontSee('Revisar alimentación');
    }

    public function test_mes_actual_vacio_y_capacidad_cero_no_se_confunde_con_null(): void
    {
        $d = $this->datos();
        $d['patrones']['resumen'] = array_replace($d['patrones']['resumen'], ['ingresos'=>0,'gastos'=>0,'balance'=>0,'cantidadIngresos'=>0,'cantidadGastos'=>0,'gastosVariables'=>0,'porcentajeVariable'=>null,'estadoDatos'=>'SIN_MOVIMIENTOS']);
        $d['patrones']['resumen']['contextoActual']['capacidadAhorro'] = ['estado'=>'CERO','capacidadMensual'=>0];
        $d['patrones']['categorias']=[]; $d['recomendaciones']['recomendaciones']=[]; $d['datosSuficientesIa']=false;
        $this->preparar($d);
        $this->withSession($this->sesion())->get('/analisis-financiero')->assertOk()->assertSee('Sin movimientos registrados')->assertSee('Igual a cero')->assertSee('No hay gastos por categoría');
        Http::assertSent(fn($r)=>$r->url()==='http://127.0.0.1:8080/api/v1/analisis-financiero');
    }

    public function test_api_no_disponible_no_muestra_datos(): void
    {
        $this->preparar([],503);
        $this->withSession($this->sesion())->get('/analisis-financiero')->assertStatus(503)->assertDontSee('Revisar alimentación');
    }

    public function test_rbac_analisis_sin_perfil_conserva_recomendaciones_sin_consulta_auxiliar(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response(array_replace($this->identidadFinanciera(), ['roles'=>[['codigo'=>'PERSONALIZADO','nombre'=>'Personalizado']], 'permisos'=>['FIN_ANALISIS']])),
            '*/api/v1/analisis-financiero?*'=>Http::response($this->datos())]);
        $this->withSession($this->sesion())->get('/analisis-financiero?inicio=2026-11-01&fin=2026-11-30')->assertOk()
            ->assertSee('Revisar alimentación')->assertDontSee('href="'.route('perfil.edit').'"',false);
        Http::assertSentCount(2);
    }
}
