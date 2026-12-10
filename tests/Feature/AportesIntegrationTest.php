<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class AportesIntegrationTest extends TestCase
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
        return ['usuarioId'=>123,'id'=>7,'nombreMeta'=>'Viaje','montoActual'=>'30.00','montoObjetivo'=>'100.00','montoPendiente'=>'70.00','fechaInicio'=>'2026-12-06','plazoMeses'=>3,'fechaLimite'=>'2027-03-06','estadoMeta'=>'en_progreso','progreso'=>30,'tieneImagen'=>false];
    }
    private function historial(array $cambios=[]): array
    {
        return array_replace(['usuarioId'=>123,'metaId'=>7,'pagina'=>0,'tamano'=>10,'totalElementos'=>1,'totalPaginas'=>1,'reservaConciliada'=>true,
            'ahorroInicial'=>'20.00','aportesNetos'=>'10.00','disponible'=>'90.00','contenido'=>[['id'=>9,'metaId'=>7,'cuotaId'=>null,'monto'=>'10.00','fecha'=>'2026-12-06T18:00:00','descripcion'=>'Aporte','tipo'=>'normal','origenId'=>null,'tipoOrigen'=>null,'motivo'=>null]]],$cambios);
    }
    private function confirmacion(bool $repetida=false,string $tipo='aporte',int $id=9): array
    {
        return ['usuarioId'=>123,'movimientoId'=>$id,'tipo'=>$tipo,'confirmado'=>true,'solicitudRepetida'=>$repetida];
    }
    private function datos(array $extra=[]): array
    {
        return array_replace(['monto'=>'10.00','clave_idempotencia'=>'550e8400-e29b-41d4-a716-446655440000','confirmar'=>'1'],$extra);
    }
    public function test_autenticacion_y_eliminacion_fisica_bloqueada(): void
    {
        $this->get('/metas/7/aportes')->assertRedirect(route('login'));
        $this->post('/metas/7/aportar',$this->datos())->assertRedirect(route('login'));
        $this->post('/metas/7/cancelacion')->assertRedirect(route('login'));
        $this->delete('/metas/7')->assertStatus(503);
        Http::assertNothingSent();
    }
    public function test_historial_y_respuesta_de_otro_usuario(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/metas/7'=>Http::response($this->meta()),
            '*/api/v1/metas/7/aportes?*'=>Http::sequence()->push($this->historial())->push($this->historial(['usuarioId'=>456]))]);
        $this->withSession($this->sesion())->get('/metas/7/aportes')->assertOk()->assertSee('Historial de aportes')->assertSee('Revertir aporte');
        $this->get('/metas/7/aportes')->assertStatus(502);
    }
    public function test_reintento_conserva_datos_y_bloquea_otra_operacion(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/metas/7/aportes'=>Http::sequence()->push([],503)->push($this->confirmacion(true))]);
        $this->withSession($this->sesion())->post('/metas/7/aportar',$this->datos(['cuota_id'=>'5']))
            ->assertRedirect(route('metas.aportes.index',7))->assertSessionHas('aportes.pendiente');
        $this->post('/metas/7/cancelacion',['devolver_aportes'=>'1'])->assertRedirect(route('metas.aportes.index',7))->assertSessionHas('aportes.pendiente');
        $this->post('/metas/7/aportes/reintentar',['monto'=>'999'])->assertRedirect(route('metas.aportes.index',7))->assertSessionMissing('aportes.pendiente');
        $envios=Http::recorded(fn($r)=>$r->method()==='POST')->values();
        $this->assertCount(2,$envios);
        $this->assertSame($envios[0][0]->data(),$envios[1][0]->data());
        $this->assertSame(5,$envios[0][0]['cuotaId']);
        $this->assertSame('10.00',$envios[0][0]['monto']);
    }
    public function test_cancelacion_y_correcciones_solo_consumen_api(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/metas/7/cancelacion'=>Http::response($this->confirmacion(false,'meta',7)),
            '*/api/v1/metas/7/aportes/9/reversion'=>Http::response($this->confirmacion(),201),
            '*/api/v1/metas/7/aportes/10/compensacion'=>Http::response($this->confirmacion(),201),
            '*/api/v1/metas/7/devoluciones'=>Http::response($this->confirmacion(),201),
            '*/api/v1/metas/7/ajustes-ahorro-inicial'=>Http::response($this->confirmacion(),201)]);
        $this->withSession($this->sesion())->post('/metas/7/cancelacion',$this->datos(['devolver_aportes'=>'0']))->assertRedirect(route('metas.aportes.index',7));
        $this->post('/metas/7/aportes/9/reversion',$this->datos(['motivo'=>'Corrección','clave_idempotencia'=>(string) \Illuminate\Support\Str::uuid()]))->assertRedirect(route('metas.aportes.index',7));
        $this->post('/metas/7/aportes/10/compensacion',$this->datos(['motivo'=>'Corrección','clave_idempotencia'=>(string) \Illuminate\Support\Str::uuid()]))->assertRedirect(route('metas.aportes.index',7));
        $this->post('/metas/7/devoluciones',$this->datos(['motivo'=>'Recuperar','clave_idempotencia'=>(string) \Illuminate\Support\Str::uuid()]))->assertRedirect(route('metas.aportes.index',7));
        $this->post('/metas/7/ajustes-ahorro-inicial',$this->datos(['motivo'=>'Ajuste','operacion'=>'aumento','clave_idempotencia'=>(string) \Illuminate\Support\Str::uuid()]))->assertRedirect(route('metas.aportes.index',7));
        Http::assertSent(fn($r)=>str_ends_with($r->url(),'/cancelacion') && $r['devolverAportes'] === false && !isset($r['monto']));
        Http::assertSent(fn($r)=>str_ends_with($r->url(),'/ajustes-ahorro-inicial') && $r['operacion']==='aumento' && $r['motivo']==='Ajuste');
        $this->assertCount(5,Http::recorded(fn($r)=>$r->method()==='POST'));
    }
    public function test_validacion_y_conflicto_financiero_explicito(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/metas/7/aportes'=>Http::response(['status'=>409,'error'=>'SALDO_INSUFICIENTE','path'=>'/api/v1/metas/7/aportes'],409)]);
        $this->withSession($this->sesion())->from('/metas/7/aportes')->post('/metas/7/aportar',$this->datos(['monto'=>'-10']))->assertSessionHasErrors('monto');
        Http::assertNotSent(fn($r)=>$r->method()==='POST');
        $this->post('/metas/7/aportar',$this->datos())->assertRedirect(route('metas.aportes.index',7))->assertSessionHasErrors('aporte')->assertSessionMissing('aportes.pendiente');
    }
    public function test_reintento_disponible_si_falla_consulta_del_historial(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/metas/7'=>Http::response([],503),
            '*/api/v1/metas/7/aportes'=>Http::sequence()->push([],503)->push($this->confirmacion(true))]);
        $this->withSession($this->sesion())->post('/metas/7/aportar',$this->datos())->assertSessionHas('aportes.pendiente');
        $this->get('/metas/7/aportes')->assertStatus(503)->assertSee('Reintentar confirmación');
        $this->post('/metas/7/aportes/reintentar')->assertSessionMissing('aportes.pendiente');
    }


    public function test_rbac_historial_aportes_sin_metas_no_inventa_estado_ni_ofrece_operaciones_nuevas(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response(array_replace($this->identidadFinanciera(), ['roles'=>[['codigo'=>'PERSONALIZADO','nombre'=>'Personalizado']], 'permisos'=>['FIN_APORTES']])),
            '*/api/v1/metas/7/aportes?*'=>Http::response($this->historial())]);
        $this->withSession($this->sesion())->get('/metas/7/aportes')->assertOk()->assertSee('Meta #7')->assertSee('Historial de aportes')
            ->assertSee('Detalle de la meta no autorizado')->assertSee('Aporte real')
            ->assertDontSee('Registrar aporte libre')->assertDontSee('Cancelar meta')->assertDontSee('Revertir aporte')
            ->assertDontSee('href="'.route('metas.show',7).'"',false);
        Http::assertSentCount(2);
    }
}
