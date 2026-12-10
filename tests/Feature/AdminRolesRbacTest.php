<?php

namespace Tests\Feature;

use Illuminate\Http\Client\Request;
use Illuminate\Support\Facades\Http;
use Tests\TestCase;

final class AdminRolesRbacTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url'=>'http://127.0.0.1:8080','session.block_store'=>'array']);
        Http::preventStrayRequests();
        $this->withSession(['spring_auth'=>['user_id'=>123,'access_token'=>'jwt-ficticio','refresh_token'=>str_repeat('a',43),
            'expires_at'=>time()+500,'refresh_expires_at'=>time()+3600]]);
    }

    private function rol(array $cambios = []): array
    {
        return array_replace(['id'=>7,'codigo'=>'GESTOR','nombre'=>'Gestor','descripcion'=>null,'activo'=>true,'protegido'=>false,'permisos'=>[]],$cambios);
    }

    private function preparar(array $permisos, array $respuestas = []): void
    {
        $identidad = array_replace($this->identidadFinanciera(),['roles'=>[['codigo'=>'OPERADOR','nombre'=>'Operador']],'permisos'=>$permisos]);
        Http::fake(['*/api/v1/auth/me'=>Http::response($identidad)]+$respuestas);
    }

    public function test_listado_de_roles_y_menu_sin_campos_adicionales(): void
    {
        $this->preparar(['ADM_ROLES_LEER'],['*/api/v1/admin/roles'=>Http::response([$this->rol(['secreto'=>'NO_VISIBLE']),$this->rol(['id'=>1,'codigo'=>'ADMINISTRADOR','protegido'=>true])])]);
        $r = $this->get('/admin/roles')->assertOk()->assertSee('Gestor')->assertSee('Protegido')->assertSee('data-rbac-route="admin.roles.index"',false)
            ->assertDontSee('data-rbac-crear-rol',false)->assertDontSee('NO_VISIBLE');
        $this->assertArrayNotHasKey('secreto',$r->viewData('roles')[7]);
        $this->assertStringContainsString('no-store',$r->baseResponse->headers->get('Cache-Control'));
        Http::assertSent(fn(Request $r)=>$r->method()==='GET' && str_ends_with($r->url(),'/api/v1/admin/roles') && $r->hasHeader('Authorization','Bearer jwt-ficticio'));
        Http::assertSentCount(2);
    }

    public function test_listado_invalido_y_vacio(): void
    {
        $this->preparar(['ADM_ROLES_LEER'],['*/api/v1/admin/roles'=>Http::sequence()->push([])->push([$this->rol(),$this->rol()])]);
        $this->get('/admin/roles')->assertOk()->assertSee('No se encontraron roles.');
        $this->get('/admin/roles')->assertStatus(502);
    }

    public function test_solo_lectura_no_puede_crear_ni_editar(): void
    {
        $this->preparar(['ADM_ROLES_LEER'],['*/api/v1/admin/roles/7'=>Http::response($this->rol())]);
        $this->get('/admin/roles/7')->assertOk()->assertDontSee('data-rbac-editar-rol',false);
        $this->get('/admin/roles/crear')->assertForbidden();
        $this->post('/admin/roles',['codigo'=>'NUEVO'])->assertForbidden();
        $this->patch('/admin/roles/7',['nombre'=>'Otro'])->assertForbidden();
        Http::assertSentCount(5);
    }

    public function test_roles_protegidos_y_propios_no_ofrecen_cambios_de_estado(): void
    {
        $this->preparar(['ADM_ROLES_LEER','ADM_ROLES_GESTIONAR'],['*/api/v1/admin/roles/7'=>Http::sequence()
            ->push($this->rol(['codigo'=>'USUARIO','protegido'=>true]))->push($this->rol(['codigo'=>'OPERADOR']))]);
        $this->get('/admin/roles/7')->assertOk()->assertDontSee('data-rbac-editar-rol',false);
        $this->get('/admin/roles/7')->assertOk()->assertSee('data-rbac-editar-rol',false)->assertDontSee('name="activo"',false)->assertSee('No puedes cambiar el estado de un rol propio.');
    }

    public function test_no_ofrece_edicion_si_no_posee_permisos_del_rol(): void
    {
        $p=['id'=>5,'codigo'=>'FIN_GASTOS','nombre'=>'Gastos','descripcion'=>'Consulta','modulo'=>'FINANZAS'];
        $this->preparar(['ADM_ROLES_LEER','ADM_ROLES_GESTIONAR'],['*/api/v1/admin/roles/7'=>Http::response($this->rol(['permisos'=>[$p]]))]);
        $this->get('/admin/roles/7')->assertOk()->assertSee('FIN_GASTOS')->assertDontSee('data-rbac-editar-rol',false);
    }

    public function test_creacion_independiente_de_lectura_y_payload_exacto(): void
    {
        $this->preparar(['ADM_ROLES_GESTIONAR'],['*/api/v1/admin/roles'=>Http::response($this->rol(),201)]);
        $this->get('/admin/roles/crear')->assertOk()->assertSee('data-rbac-route="admin.roles.create"',false);
        $this->get('/admin/roles')->assertForbidden();
        $this->post('/admin/roles',['codigo'=>'GESTOR','nombre'=>'Gestor','motivo'=>'Prueba','protegido'=>true,'activo'=>false,'permisos'=>[1]])
            ->assertRedirect(route('admin.roles.create'))->assertSessionHas('status','Rol creado correctamente.');
        Http::assertSent(fn(Request $r)=>$r->method()==='POST' && str_ends_with($r->url(),'/api/v1/admin/roles')
            && $r->data()===['codigo'=>'GESTOR','nombre'=>'Gestor','descripcion'=>null,'motivo'=>'Prueba'] && $r->hasHeader('Authorization','Bearer jwt-ficticio'));
        Http::assertSentCount(4);
    }

    public function test_creacion_invalida_y_codigo_reservado_no_envian_mutacion(): void
    {
        $this->preparar(['ADM_ROLES_GESTIONAR']);
        $this->post('/admin/roles',['codigo'=>'gestor','nombre'=>'Gestor','motivo'=>'Prueba'])->assertStatus(400);
        $this->post('/admin/roles',['codigo'=>'USUARIO','nombre'=>'Otro','motivo'=>'Prueba'])->assertStatus(409);
        $this->post('/admin/roles',['codigo'=>'GESTOR','nombre'=>'Gestor'])->assertStatus(400);
        Http::assertSentCount(3);
    }

    public function test_edicion_envia_solo_campos_permitidos_y_limpia_descripcion(): void
    {
        $this->preparar(['ADM_ROLES_LEER','ADM_ROLES_GESTIONAR'],['*/api/v1/admin/roles/7'=>Http::sequence()->push($this->rol(['descripcion'=>'Anterior']))
            ->push($this->rol(['nombre'=>'Nuevo','activo'=>false]))]);
        $this->get('/admin/roles/7')->assertOk()->assertSee('data-rbac-editar-rol',false)->assertSee('name="activo"',false)->assertDontSee('name="codigo"',false);
        $this->patch('/admin/roles/7',['nombre'=>'Nuevo','descripcion'=>'','activo'=>'0','motivo'=>'Prueba','codigo'=>'ADMINISTRADOR','protegido'=>true])
            ->assertRedirect(route('admin.roles.show',7))->assertSessionHas('status','Rol actualizado correctamente.');
        Http::assertSent(fn(Request $r)=>$r->method()==='PATCH' && str_ends_with($r->url(),'/api/v1/admin/roles/7')
            && $r->data()===['motivo'=>'Prueba','nombre'=>'Nuevo','descripcion'=>'','activo'=>false]);
        Http::assertSentCount(4);
    }

    public function test_backend_rechaza_cambios_y_no_se_confirma_respuesta_incierta(): void
    {
        $this->preparar(['ADM_ROLES_GESTIONAR'],['*/api/v1/admin/roles/7'=>Http::sequence()->push(['message'=>'Detalle interno'],403)
            ->push([],409)->push($this->rol(['id'=>8]))->push([],503)]);
        $d=['activo'=>'0','motivo'=>'Prueba'];
        $this->patch('/admin/roles/7',$d)->assertForbidden()->assertDontSee('Detalle interno');
        $this->patch('/admin/roles/7',$d)->assertStatus(409);
        $this->patch('/admin/roles/7',$d)->assertStatus(502)->assertSessionMissing('status');
        $this->patch('/admin/roles/7',$d)->assertStatus(503)->assertSee('No fue posible confirmar el cambio')->assertSessionMissing('status');
    }

    public function test_respuesta_ajena_y_sesion_revocada(): void
    {
        $this->preparar(['ADM_ROLES_LEER'],['*/api/v1/admin/roles/7'=>Http::sequence()->push($this->rol(['id'=>8]))->push([],401)]);
        $this->get('/admin/roles/7')->assertStatus(502);
        $this->get('/admin/roles/7')->assertRedirect(route('login'))->assertSessionMissing('spring_auth.access_token');
    }

    public function test_listado_separa_roles_base_activos_e_inactivos_sin_ocultar_historial(): void
    {
        $this->preparar(['ADM_ROLES_LEER'],['*/api/v1/admin/roles'=>Http::response([
            $this->rol(['id'=>9,'codigo'=>'HISTORICO','nombre'=>'Histórico','activo'=>false]),
            $this->rol(['id'=>1,'codigo'=>'ADMINISTRADOR','nombre'=>'Administrador','protegido'=>true]),
            $this->rol(['id'=>2,'codigo'=>'USUARIO','nombre'=>'Usuario','protegido'=>true]),
            $this->rol(),
        ])]);
        $this->get('/admin/roles')->assertOk()
            ->assertSee('Roles base: 2 · Personalizados activos: 1 · Personalizados inactivos: 1')
            ->assertSeeInOrder(['data-rbac-grupo-roles="base"','ADMINISTRADOR','USUARIO',
                'data-rbac-grupo-roles="activos"','GESTOR','<details data-rbac-grupo-roles="inactivos">','HISTORICO'],false)
            ->assertSee(route('admin.roles.show',9),false)->assertDontSee('data-rbac-crear-rol',false);
        Http::assertSentCount(2);
    }

}
