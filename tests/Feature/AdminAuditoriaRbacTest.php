<?php

namespace Tests\Feature;

use Illuminate\Http\Client\Request;
use Illuminate\Support\Facades\Http;
use Tests\TestCase;

final class AdminAuditoriaRbacTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url'=>'http://127.0.0.1:8080','session.block_store'=>'array']);
        Http::preventStrayRequests();
        $this->withSession(['spring_auth'=>['user_id'=>123,'access_token'=>'jwt-ficticio','refresh_token'=>str_repeat('a',43),
            'expires_at'=>time()+500,'refresh_expires_at'=>time()+3600]]);
    }

    private function evento(array $cambios = []): array
    {
        return array_replace(['id'=>7,'actorId'=>123,'accion'=>'ESTADO_USUARIO_CAMBIADO','objetivoTipo'=>'USUARIO','objetivoId'=>9,
            'antes'=>['activo'=>true],'despues'=>['activo'=>false],'motivo'=>'Prueba autorizada','fecha'=>'2026-12-09T22:30:15.123456',
            'origen'=>'ADMINISTRACION','resultado'=>'EXITOSO'],$cambios);
    }

    private function pagina(array $items, int $pagina=1, ?int $total=null): array
    {
        return ['items'=>$items,'pagina'=>$pagina,'tamano'=>20,'total'=>$total ?? count($items)];
    }

    private function preparar(array $respuestas = [], array $permisos = ['ADM_AUDITORIA']): void
    {
        $identidad = array_replace($this->identidadFinanciera(),['roles'=>[['codigo'=>'OPERADOR','nombre'=>'Operador']],'permisos'=>$permisos]);
        Http::fake(['*/api/v1/auth/me'=>Http::response($identidad)]+$respuestas);
    }

    public function test_listado_detalle_y_menu_autorizado_sin_secretos(): void
    {
        $evento=$this->evento(['password'=>'HASH_NO_VISIBLE','antes'=>['activo'=>true,'token'=>'TOKEN_NO_VISIBLE']]);
        $this->preparar(['*/api/v1/admin/auditoria*'=>Http::response($this->pagina([$evento]))]);
        $r=$this->get('/admin/auditoria')->assertOk()->assertSee('ESTADO_USUARIO_CAMBIADO')->assertSee('Prueba autorizada')
            ->assertSee('Antes')->assertSee('Después')->assertSee('2026-12-09T22:30:15.123456')->assertSee('data-rbac-route="admin.auditoria.index"',false)
            ->assertDontSee('HASH_NO_VISIBLE')->assertDontSee('TOKEN_NO_VISIBLE')->assertDontSee('data-rbac-route="dashboard"',false);
        $this->assertSame(['activo'=>true],$r->viewData('eventos')[7]['antes']);
        $this->assertArrayNotHasKey('password',$r->viewData('eventos')[7]);
        $this->assertStringContainsString('no-store',$r->baseResponse->headers->get('Cache-Control'));
        Http::assertSent(fn(Request $r)=>$r->method()==='GET' && str_contains($r->url(),'/api/v1/admin/auditoria?') && $r->hasHeader('Authorization','Bearer jwt-ficticio'));
        Http::assertSentCount(2);
    }

    public function test_filtros_normalizados_fechas_utc_y_paginacion(): void
    {
        $this->preparar(['*/api/v1/admin/auditoria*'=>Http::response($this->pagina([$this->evento()],2,60))]);
        $q=['actorId'=>123,'objetivoId'=>9,'accion'=>'estado_usuario_cambiado','objetivoTipo'=>'usuario','resultado'=>'exitoso','desde'=>'2026-12-09T20:00','hasta'=>'2026-12-09T23:00:30','pagina'=>2,'tamano'=>100];
        $this->get('/admin/auditoria?'.http_build_query($q))->assertOk()->assertSee('Página 2 de 3')->assertSee('rel="prev"',false)->assertSee('rel="next"',false);
        Http::assertSent(function(Request $r) {
            parse_str(parse_url($r->url(),PHP_URL_QUERY) ?? '',$q);
            return str_contains($r->url(),'/api/v1/admin/auditoria?') && $q==['actorId'=>'123','accion'=>'ESTADO_USUARIO_CAMBIADO','objetivoTipo'=>'USUARIO',
                'objetivoId'=>'9','desde'=>'2026-12-09T20:00:00Z','hasta'=>'2026-12-09T23:00:30Z','resultado'=>'EXITOSO','pagina'=>'2','tamano'=>'20'];
        });
    }

    public function test_filtros_invalidos_no_consultan_auditoria(): void
    {
        $this->preparar();
        foreach ([['actorId'=>0],['pagina'=>0],['accion'=>'ROL-CREADO'],['desde'=>'2026-02-30T10:00'],['desde'=>'2026-12-09T23:00','hasta'=>'2026-12-09T20:00'],['desde'=>'2026-12-09T10:00Z']] as $q) {
            $this->get('/admin/auditoria?'.http_build_query($q))->assertStatus(400);
        }
        Http::assertSentCount(6);
    }

    public function test_eventos_del_sistema_y_datos_historicos_sql(): void
    {
        $e=$this->evento(['actorId'=>null,'accion'=>'ROL_BASE_CREADO','objetivoTipo'=>'ROL','objetivoId'=>1,'antes'=>null,'despues'=>['codigo'=>'USUARIO','activo'=>1,'protegido'=>1,'permisos'=>['FIN_DASHBOARD']],'motivo'=>null,'origen'=>'SISTEMA']);
        $this->preparar(['*/api/v1/admin/auditoria*'=>Http::response($this->pagina([$e]))]);
        $r=$this->get('/admin/auditoria')->assertOk()->assertSee('Sistema')->assertSee('Sin estado registrado')->assertSee('FIN_DASHBOARD')->assertSee('Sin motivo registrado');
        $this->assertTrue($r->viewData('eventos')[7]['despues']['activo']);
    }

    public function test_catalogo_vacio_y_pagina_invalida(): void
    {
        $this->preparar(['*/api/v1/admin/auditoria*'=>Http::sequence()->push($this->pagina([]))->push($this->pagina([],2))]);
        $this->get('/admin/auditoria')->assertOk()->assertSee('No se encontraron eventos.');
        $this->get('/admin/auditoria')->assertStatus(502);
    }

    public function test_rechaza_eventos_duplicados_y_campos_invalidos(): void
    {
        $this->preparar(['*/api/v1/admin/auditoria*'=>Http::sequence()->push($this->pagina([$this->evento(),$this->evento()]))
            ->push($this->pagina([$this->evento(['actorId'=>'123'])]))->push($this->pagina([$this->evento(['fecha'=>'2026-02-30T10:00:00'])]))
            ->push($this->pagina([$this->evento(['despues'=>['activo'=>'false']])]))]);
        for ($i=0;$i<4;$i++) $this->get('/admin/auditoria')->assertStatus(502);
    }

    public function test_escapa_motivo_y_detalle_de_auditoria(): void
    {
        $e=$this->evento(['motivo'=>'<script>alert(1)</script>','despues'=>['nombre'=>'<img src=x onerror=alert(1)>']]);
        $this->preparar(['*/api/v1/admin/auditoria*'=>Http::response($this->pagina([$e]))]);
        $this->get('/admin/auditoria')->assertOk()->assertSee('<script>alert(1)</script>')->assertSee('<img src=x onerror=alert(1)>')
            ->assertDontSee('<script>alert(1)</script>',false)->assertDontSee('<img src=x onerror=alert(1)>',false);
    }

    public function test_solo_lectura_y_permiso_independiente(): void
    {
        $this->preparar([],['ADM_ESTADISTICAS']);
        $this->get('/admin/auditoria')->assertForbidden();
        $this->post('/admin/auditoria')->assertStatus(405);
        $this->patch('/admin/auditoria')->assertStatus(405);
        $this->delete('/admin/auditoria')->assertStatus(405);
        Http::assertSentCount(1);
    }

    public function test_denegacion_backend_y_sesion_revocada(): void
    {
        $this->preparar(['*/api/v1/admin/auditoria*'=>Http::sequence()->push([],403)->push([],401)]);
        $this->get('/admin/auditoria')->assertForbidden();
        $this->get('/admin/auditoria')->assertRedirect(route('login'))->assertSessionMissing('spring_auth.access_token');
    }

    public function test_errores_api_no_exponen_detalles_internos(): void
    {
        $this->preparar(['*/api/v1/admin/auditoria*'=>Http::sequence()->push(['message'=>'DETALLE_INTERNO'],429)->push(['message'=>'DETALLE_INTERNO'],503)->push(['message'=>'DETALLE_INTERNO'],500)]);
        foreach ([429,503,502] as $status) $this->get('/admin/auditoria')->assertStatus($status)->assertDontSee('DETALLE_INTERNO');
    }
}
