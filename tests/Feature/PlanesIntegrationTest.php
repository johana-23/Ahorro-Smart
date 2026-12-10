<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class PlanesIntegrationTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url'=>'http://127.0.0.1:8080', 'session.block_store'=>'array']);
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
    private function plan(string $estado='activo'): array
    {
        return ['id'=>9,'metaId'=>7,'montoSugerido'=>100,'frecuenciaSugerida'=>'mensual','montoAporte'=>100,'frecuencia'=>'mensual','fechaInicio'=>'2026-12-06','fechaFin'=>'2027-03-06','capacidadEvaluada'=>200,'estado'=>$estado];
    }
    private function propuesta(): array
    {
        $c=['frecuencia'=>'mensual','inicio'=>'2026-12-06','limite'=>'2027-03-06','periodosDisponibles'=>3,'montoPendiente'=>300,'aporteRequerido'=>100,'aporteEvaluado'=>100,'cuotas'=>[['fecha'=>'2027-01-06','montoEsperado'=>100],['fecha'=>'2027-02-06','montoEsperado'=>100],['fecha'=>'2027-03-06','montoEsperado'=>100]],'totalProgramado'=>300,'faltanteAlVencimiento'=>0,'cubreObjetivo'=>true];
        return ['usuarioId'=>123,'metaId'=>7,'planActivoId'=>null,'evaluacion'=>['metaId'=>7,'capacidad'=>['capacidadMensual'=>200,'estado'=>'POSITIVA'],'compromisosVencidosOtrosPlanes'=>0,'aporteSugerido'=>100,'requerido'=>$c,'elegido'=>$c,'sugerido'=>$c,'viabilidadRequerido'=>'VIABLE','viabilidadElegido'=>'VIABLE','meses'=>[['periodo'=>'2027-01','otrosPlanes'=>0,'capacidadRestante'=>200,'aporteRequerido'=>100,'aporteElegido'=>100,'aporteSugerido'=>100]]]];
    }
    private function confirmacion(): array
    {
        return ['usuarioId'=>123,'movimientoId'=>9,'tipo'=>'plan','confirmado'=>true,'solicitudRepetida'=>true];
    }
    public function test_autenticacion_y_proteccion_de_aportes(): void
    {
        $this->get('/metas/7/planes')->assertRedirect(route('login'));
        $this->post('/metas/7/planes/propuesta')->assertRedirect(route('login'));
        $this->get('/planes/9')->assertRedirect(route('login'));
        $this->post('/metas/7/aportar')->assertRedirect(route('login'));
        Http::assertNothingSent();
    }
    public function test_propuesta_y_reintento_usan_el_mismo_contrato(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/metas/7'=>Http::response($this->meta()),
            '*/api/v1/metas/7/planes/propuesta'=>Http::response($this->propuesta()),
            '*/api/v1/metas/7/planes'=>Http::sequence()->push([],503)->push($this->confirmacion(),200)]);
        $this->withSession($this->sesion())->post('/metas/7/planes/propuesta',['frecuencia'=>'mensual'])->assertOk()->assertSee('Confirmar plan');
        $clave=session('planes.borrador.7.claveIdempotencia');
        $this->assertNotEmpty($clave);
        $this->post('/metas/7/planes',['clave_idempotencia'=>$clave])->assertRedirect(route('metas.planes.index',7))->assertSessionHas('planes.pendiente.7');
        $this->post('/metas/7/planes',['clave_idempotencia'=>$clave,'acepta_advertencias'=>'1'])->assertRedirect(route('planes.detalle',9))->assertSessionMissing('planes.pendiente.7');
        $envios=Http::recorded(fn($r)=>$r->method()==='POST' && str_ends_with($r->url(),'/metas/7/planes'))->values();
        $this->assertCount(2,$envios);
        $this->assertSame($envios[0][0]->data(),$envios[1][0]->data());
        $this->assertSame('100.00',$envios[0][0]['montoAporte']);
        $this->assertSame(false,$envios[0][0]['aceptaAdvertencias']);
    }
    public function test_historial_detalle_estado_y_respuesta_ajena(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/metas/7'=>Http::response($this->meta()),
            '*/api/v1/metas/7/planes'=>Http::response(['usuarioId'=>123,'metaId'=>7,'planes'=>[$this->plan()]]),
            '*/api/v1/planes/9/aportes-programados'=>Http::response(['usuarioId'=>123,'plan'=>$this->plan(),'cuotas'=>[['id'=>1,'planId'=>9,'fecha'=>'2027-01-06','montoEsperado'=>100,'estado'=>'pendiente','montoRegistrado'=>0,'montoPendiente'=>100]]]),
            '*/api/v1/planes/9/pausa'=>Http::response(['usuarioId'=>123,'plan'=>$this->plan('pausado')]),
            '*/api/v1/planes/10/aportes-programados'=>Http::response([],404),
            '*/api/v1/planes/11/aportes-programados'=>Http::response(['usuarioId'=>999,'plan'=>$this->plan(),'cuotas'=>[]])]);
        $this->withSession($this->sesion())->get('/metas/7/planes')->assertOk()->assertSee('Historial de planes');
        $this->get('/planes/9')->assertOk()->assertSee('Aportes programados');
        $this->post('/planes/9/pausa')->assertRedirect(route('metas.planes.index',7));
        $this->get('/planes/10')->assertNotFound();
        $this->get('/planes/11')->assertStatus(502);
    }
    public function test_confirmacion_sin_propuesta_no_envia_escritura(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera())]);
        $this->withSession($this->sesion())->post('/metas/7/planes',['clave_idempotencia'=>'550e8400-e29b-41d4-a716-446655440000'])->assertRedirect(route('metas.planes.index',7))->assertSessionHasErrors('plan');
        Http::assertNotSent(fn($r)=>$r->method()==='POST');
    }

    public function test_rbac_planes_sin_metas_permite_listar_y_evaluar_propuesta_sin_consulta_auxiliar(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response(array_replace($this->identidadFinanciera(), ['roles'=>[['codigo'=>'PERSONALIZADO','nombre'=>'Personalizado']], 'permisos'=>['FIN_PLANES']])),
            '*/api/v1/metas/7/planes'=>Http::response(['usuarioId'=>123,'metaId'=>7,'planes'=>[$this->plan()]]),
            '*/api/v1/metas/7/planes/propuesta'=>Http::response($this->propuesta())]);
        $this->withSession($this->sesion())->get('/metas/7/planes')->assertOk()->assertSee('Meta #7')
            ->assertSee('Historial de planes')->assertSee('Evaluar propuesta')->assertDontSee('href="'.route('metas.show',7).'"',false);
        $this->post('/metas/7/planes/propuesta',['frecuencia'=>'mensual'])->assertOk()->assertSee('Confirmar plan')
            ->assertDontSee('href="'.route('perfil.edit').'"',false);
        Http::assertSentCount(4);
    }

    public function test_rbac_detalle_plan_no_muestra_formulario_de_aporte_sin_permiso(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response(array_replace($this->identidadFinanciera(), ['roles'=>[['codigo'=>'PERSONALIZADO','nombre'=>'Personalizado']], 'permisos'=>['FIN_PLANES']])),
            '*/api/v1/planes/9/aportes-programados'=>Http::response(['usuarioId'=>123,'plan'=>$this->plan(),
                'cuotas'=>[['id'=>1,'planId'=>9,'fecha'=>'2027-01-06','montoEsperado'=>100,'estado'=>'pendiente','montoRegistrado'=>0,'montoPendiente'=>100]]])]);
        $this->withSession($this->sesion())->get('/planes/9')->assertOk()->assertSee('Pausar plan')->assertSee('Aportes programados')
            ->assertDontSee('action="'.route('metas.aportar',7).'"',false)
            ->assertDontSee('href="'.route('metas.aportes.index',7).'"',false)
            ->assertSee('href="'.route('metas.planes.index',7).'"',false);
        Http::assertSentCount(2);
    }
}
