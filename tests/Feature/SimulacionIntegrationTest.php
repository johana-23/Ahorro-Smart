<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class SimulacionIntegrationTest extends TestCase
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
    private function meta(): array
    {
        return ['usuarioId'=>123,'id'=>7,'nombreMeta'=>'Viaje','montoActual'=>'0.00','montoObjetivo'=>'300.00','montoPendiente'=>'300.00','fechaInicio'=>'2026-12-06','plazoMeses'=>3,'fechaLimite'=>'2027-03-06','estadoMeta'=>'en_progreso','progreso'=>0,'tieneImagen'=>false];
    }
    private function datos(array $alternativas = []): array
    {
        return ['usuarioId'=>123,'metaId'=>7,'estadoMeta'=>'en_progreso','fechaBase'=>'2026-12-06','fechaInicio'=>'2026-12-06','fechaLimite'=>'2027-03-06','montoObjetivo'=>300,'montoReservado'=>0,'montoPendiente'=>300,'capacidad'=>['estado'=>'POSITIVA','capacidadMensual'=>200],'planVigente'=>null,'alternativas'=>$alternativas,'supuestos'=>['Sin escrituras.']];
    }
    public function test_autenticacion_y_consulta_inicial(): void
    {
        $this->get('/metas/7/simulacion')->assertRedirect(route('login'));
        Http::assertNothingSent();
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/metas/7'=>Http::response($this->meta()),'*/api/v1/metas/7/simulacion'=>Http::response($this->datos())]);
        $this->withSession($this->sesion())->get('/metas/7/simulacion')->assertOk()->assertSee('No hay un plan activo');
        Http::assertSent(fn($r)=>$r->method()==='GET' && str_ends_with($r->url(),'/metas/7/simulacion') && $r->hasHeader('Authorization','Bearer access-prueba'));
    }
    public function test_comparacion_envia_solo_escenarios_sin_confirmar_plan(): void
    {
        $p=['fechaBase'=>'2026-12-06','fechaLimite'=>'2027-03-06','montoObjetivo'=>300,'montoReservado'=>0,'montoPendiente'=>300,'frecuencia'=>'mensual','aportePeriodico'=>100,'aportesNecesarios'=>3,'fechaEstimada'=>'2027-03-06','diasEstimados'=>90,'programadoAlVencimiento'=>300,'faltanteAlVencimiento'=>0,'estado'=>'EN_PLAZO','supuestos'=>[]];
        $a=['numero'=>1,'plazoMeses'=>3,'proyeccion'=>$p,'evaluacion'=>['viabilidad'=>'VIABLE','meses'=>[['periodo'=>'2027-01','otrosPlanes'=>0,'capacidadRestante'=>200,'aporteEvaluado'=>100]]]];
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/metas/7'=>Http::response($this->meta()),'*/api/v1/metas/7/simulacion'=>Http::response($this->datos([$a]))]);
        $this->withSession($this->sesion())->post('/metas/7/simulacion',['escenarios'=>[['frecuencia'=>'mensual','montoAporte'=>'100.00'],['frecuencia'=>'mensual','montoAporte'=>'']]])->assertOk()->assertSee('Resultado alternativa 1');
        Http::assertSent(fn($r)=>$r->method()==='POST' && str_ends_with($r->url(),'/metas/7/simulacion') && $r->data()===['escenarios'=>[['montoObjetivo'=>null,'plazoMeses'=>null,'frecuencia'=>'mensual','montoAporte'=>'100.00']]]);
        Http::assertNotSent(fn($r)=>$r->method()==='POST' && !str_ends_with($r->url(),'/metas/7/simulacion'));
    }
    public function test_rechaza_alternativas_invalidas_y_respuestas_ajenas(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/metas/7'=>Http::response($this->meta()),'*/api/v1/metas/7/simulacion'=>Http::response(array_replace($this->datos(),['usuarioId'=>999]))]);
        $this->withSession($this->sesion())->from('/metas/7/simulacion')->post('/metas/7/simulacion',['escenarios'=>[['frecuencia'=>'mensual','montoAporte'=>'-1']]])->assertSessionHasErrors();
        Http::assertNotSent(fn($r)=>str_ends_with($r->url(),'/metas/7/simulacion'));
        $this->get('/metas/7/simulacion')->assertStatus(502);
    }

    public function test_rbac_simulacion_sin_metas_consulta_solamente_datos_autorizados(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response(array_replace($this->identidadFinanciera(), ['roles'=>[['codigo'=>'PERSONALIZADO','nombre'=>'Personalizado']], 'permisos'=>['FIN_SIMULACIONES']])),
            '*/api/v1/metas/7/simulacion'=>Http::response($this->datos())]);
        $this->withSession($this->sesion())->get('/metas/7/simulacion')->assertOk()->assertSee('Meta #7')->assertSee('Comparar alternativas')
            ->assertDontSee('href="'.route('metas.show',7).'"',false)
            ->assertDontSee('href="'.route('metas.planes.index',7).'"',false);
        Http::assertSentCount(2);
    }
}
