<?php

namespace Tests\Feature;

use Illuminate\Http\Client\Request;
use Illuminate\Support\Facades\Http;
use Tests\TestCase;

final class AdminUsuariosRbacTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url'=>'http://127.0.0.1:8080','session.block_store'=>'array']);
        Http::preventStrayRequests();
        $this->withSession(['spring_auth'=>['user_id'=>123,'access_token'=>'jwt-ficticio','refresh_token'=>str_repeat('a',43),
            'expires_at'=>time()+500,'refresh_expires_at'=>time()+3600]]);
    }

    private function identidad(array $permisos): array
    {
        return array_replace($this->identidadFinanciera(), ['roles'=>[['codigo'=>'GESTOR','nombre'=>'Gestor']], 'permisos'=>$permisos]);
    }

    private function usuario(array $cambios = []): array
    {
        return array_replace(['id'=>7,'nombre'=>'Cuenta de prueba','email'=>'cuenta@example.com','activo'=>true,
            'fechaAlta'=>'2026-12-09T10:00:00','roles'=>[['id'=>2,'codigo'=>'USUARIO','nombre'=>'Usuario','activo'=>true]]], $cambios);
    }

    private function preparar(array $permisos, array $respuestas = []): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidad($permisos))]+$respuestas);
    }

    public function test_listado_filtra_y_pagina_sin_exponer_campos_adicionales(): void
    {
        $this->preparar(['ADM_USUARIOS_LEER'], ['*/api/v1/admin/usuarios*'=>Http::response(['items'=>[$this->usuario(['password'=>'HASH_NO_VISIBLE','saldo'=>999])], 'pagina'=>2,'tamano'=>20,'total'=>60])]);
        $r = $this->get('/admin/usuarios?busqueda=Cuenta&activo=0&rol=usuario&pagina=2')->assertOk()
            ->assertSee('Cuenta de prueba')->assertSee('cuenta@example.com')->assertSee('Página 2 de 3')
            ->assertSee('data-rbac-route="admin.usuarios.index"',false)->assertDontSee('HASH_NO_VISIBLE')
            ->assertDontSee('data-rbac-route="dashboard"',false);
        $this->assertArrayNotHasKey('password',$r->viewData('usuarios')[7]);
        $this->assertArrayNotHasKey('saldo',$r->viewData('usuarios')[7]);
        $this->assertStringContainsString('no-store',$r->baseResponse->headers->get('Cache-Control'));
        Http::assertSent(function (Request $r) {
            parse_str(parse_url($r->url(),PHP_URL_QUERY) ?? '',$q);
            return $r->method()==='GET' && str_contains($r->url(),'/api/v1/admin/usuarios?')
                && $q==['busqueda'=>'Cuenta','rol'=>'USUARIO','pagina'=>'2','tamano'=>'20','activo'=>'false']
                && $r->hasHeader('Authorization','Bearer jwt-ficticio');
        });
        Http::assertSentCount(2);
    }

    public function test_filtros_invalidos_no_consultan_usuarios(): void
    {
        $this->preparar(['ADM_USUARIOS_LEER']);
        $this->get('/admin/usuarios?pagina=0')->assertStatus(400);
        $this->get('/admin/usuarios?activo=otro')->assertStatus(400);
        Http::assertSentCount(2);
    }

    public function test_lista_vacia_y_respuesta_invalida(): void
    {
        $this->preparar(['ADM_USUARIOS_LEER'],['*/api/v1/admin/usuarios*'=>Http::sequence()
            ->push(['items'=>[],'pagina'=>1,'tamano'=>20,'total'=>0])->push(['items'=>[],'pagina'=>2,'tamano'=>20,'total'=>0])]);
        $this->get('/admin/usuarios')->assertOk()->assertSee('No se encontraron usuarios.');
        $this->get('/admin/usuarios')->assertStatus(502);
    }

    public function test_detalle_solo_lectura_sin_formulario_de_estado(): void
    {
        $this->preparar(['ADM_USUARIOS_LEER'],['*/api/v1/admin/usuarios/7'=>Http::response($this->usuario())]);
        $this->get('/admin/usuarios/7')->assertOk()->assertSee('Cuenta de prueba')->assertSee('2026-12-09T10:00:00')->assertDontSee('data-rbac-estado',false);
        $this->patch('/admin/usuarios/7/estado',['activo'=>'0','motivo'=>'Prueba'])->assertForbidden();
        Http::assertSentCount(3);
    }

    public function test_detalle_de_otro_id_se_rechaza(): void
    {
        $this->preparar(['ADM_USUARIOS_LEER'],['*/api/v1/admin/usuarios/7'=>Http::response($this->usuario(['id'=>8,'nombre'=>'Respuesta ajena']))]);
        $this->get('/admin/usuarios/7')->assertStatus(502)->assertDontSee('Respuesta ajena');
    }

    public function test_formulario_y_patch_envian_solo_estado_y_motivo(): void
    {
        $this->preparar(['ADM_USUARIOS_LEER','ADM_USUARIOS_ESTADO'],['*/api/v1/admin/usuarios/7/estado'=>Http::response($this->usuario(['activo'=>false])),
            '*/api/v1/admin/usuarios/7'=>Http::response($this->usuario())]);
        $this->get('/admin/usuarios/7')->assertOk()->assertSee('data-rbac-estado',false)->assertSee('Confirmar desactivación');
        $this->patch('/admin/usuarios/7/estado',['activo'=>'0','motivo'=>'Validación','roles'=>['ADMINISTRADOR'],'email'=>'otro@example.com'])
            ->assertRedirect(route('admin.usuarios.show',7))->assertSessionHas('status','Estado confirmado correctamente.');
        Http::assertSent(fn(Request $r)=>$r->method()==='PATCH' && str_ends_with($r->url(),'/api/v1/admin/usuarios/7/estado')
            && $r->data()===['activo'=>false,'motivo'=>'Validación'] && $r->hasHeader('Authorization','Bearer jwt-ficticio'));
        Http::assertSentCount(4);
    }

    public function test_estado_independiente_de_lectura(): void
    {
        $this->preparar(['ADM_USUARIOS_ESTADO'],['*/api/v1/admin/usuarios/7/estado'=>Http::response($this->usuario())]);
        $this->get('/admin/usuarios')->assertForbidden();
        $this->patch('/admin/usuarios/7/estado',['activo'=>'1','motivo'=>'Reactivar'])->assertRedirect(route('cuenta.edit'));
        Http::assertSentCount(3);
    }

    public function test_no_autodesactivacion_ni_estado_invalido(): void
    {
        $this->preparar(['ADM_USUARIOS_ESTADO']);
        $this->patch('/admin/usuarios/123/estado',['activo'=>'0','motivo'=>'Prueba'])->assertForbidden();
        $this->patch('/admin/usuarios/7/estado',['activo'=>'0','motivo'=>''])->assertStatus(400);
        $this->patch('/admin/usuarios/7/estado',['activo'=>'2','motivo'=>'Prueba'])->assertStatus(400);
        Http::assertSentCount(3);
    }

    public function test_gestor_delegado_no_ve_formulario_de_administrador_base(): void
    {
        $this->preparar(['ADM_USUARIOS_LEER','ADM_USUARIOS_ESTADO'],['*/api/v1/admin/usuarios/7'=>Http::response($this->usuario(['roles'=>[['id'=>1,'codigo'=>'ADMINISTRADOR','nombre'=>'Administrador','activo'=>true]]]))]);
        $this->get('/admin/usuarios/7')->assertOk()->assertDontSee('data-rbac-estado',false);
    }

    public function test_denegacion_y_conflicto_del_backend_prevalecen(): void
    {
        $this->preparar(['ADM_USUARIOS_ESTADO'],['*/api/v1/admin/usuarios/7/estado'=>Http::sequence()->push(['message'=>'Detalle interno'],403)->push(['error'=>'ULTIMO_ADMINISTRADOR'],409)]);
        $datos = ['activo'=>'0','motivo'=>'Prueba'];
        $this->patch('/admin/usuarios/7/estado',$datos)->assertForbidden()->assertDontSee('Detalle interno');
        $this->patch('/admin/usuarios/7/estado',$datos)->assertStatus(409)->assertSee('El cambio no está permitido');
    }

    public function test_respuesta_incierta_no_confirma_mutacion(): void
    {
        $this->preparar(['ADM_USUARIOS_ESTADO'],['*/api/v1/admin/usuarios/7/estado'=>Http::sequence()->push($this->usuario())->push([],503)]);
        $datos=['activo'=>'0','motivo'=>'Prueba'];
        $this->patch('/admin/usuarios/7/estado',$datos)->assertStatus(502)->assertSee('No fue posible confirmar el cambio')->assertSessionMissing('status');
        $this->patch('/admin/usuarios/7/estado',$datos)->assertStatus(503)->assertSessionMissing('status');
    }

    public function test_401_invalida_sesion_y_404_no_expone_detalles(): void
    {
        $this->preparar(['ADM_USUARIOS_LEER'],['*/api/v1/admin/usuarios/7'=>Http::sequence()->push(['message'=>'Detalle interno'],404)->push([],401)]);
        $this->get('/admin/usuarios/7')->assertNotFound()->assertDontSee('Detalle interno');
        $this->get('/admin/usuarios/7')->assertRedirect(route('login'))->assertSessionMissing('spring_auth.access_token');
    }
}
