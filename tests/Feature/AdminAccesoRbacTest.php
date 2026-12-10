<?php

namespace Tests\Feature;

use Illuminate\Http\Client\Request;
use Illuminate\Support\Facades\Http;
use Tests\TestCase;

final class AdminAccesoRbacTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url'=>'http://127.0.0.1:8080','session.block_store'=>'array']);
        Http::preventStrayRequests();
        $this->withSession(['spring_auth'=>['user_id'=>123,'access_token'=>'jwt-ficticio','refresh_token'=>str_repeat('a',43),'expires_at'=>time()+500,'refresh_expires_at'=>time()+3600]]);
    }
    private function preparar(array $permisos,array $respuestas=[],string $rol='OPERADOR'): void
    {
        $identidad = array_replace($this->identidadFinanciera(),['roles'=>[['codigo'=>$rol,'nombre'=>$rol]],'permisos'=>$permisos]);
        Http::fake(['*/api/v1/auth/me'=>Http::response($identidad)]+$respuestas);
    }
    private function permiso(int $id=5,string $codigo='FIN_GASTOS'): array
    {
        return ['id'=>$id,'codigo'=>$codigo,'nombre'=>$codigo,'descripcion'=>'Consulta','modulo'=>'FINANZAS'];
    }
    private function rol(array $cambios=[]): array
    {
        return array_replace(['id'=>7,'codigo'=>'GESTOR','nombre'=>'Gestor','descripcion'=>null,'activo'=>true,'protegido'=>false,'permisos'=>[]],$cambios);
    }
    private function usuario(array $roles=[],int $id=8): array
    {
        return ['id'=>$id,'nombre'=>'Cuenta objetivo','email'=>'objetivo@example.com','activo'=>true,'fechaAlta'=>null,'roles'=>$roles];
    }
    private function asignado(array $rol): array
    {
        return array_intersect_key($rol,array_flip(['id','codigo','nombre','activo']));
    }
    private function datos(array $extras=[]): array
    {
        return $extras+['motivo'=>'Prueba','confirmar'=>'1','seleccion_completa'=>'1'];
    }
    public function test_catalogo_solo_lectura_y_proyeccion(): void
    {
        $this->preparar(['ADM_PERMISOS_LEER'],['*/api/v1/admin/permisos'=>Http::response([$this->permiso()+['secreto'=>'NO_VISIBLE']])]);
        $r=$this->get('/admin/permisos')->assertOk()->assertSee('FIN_GASTOS')->assertSee('data-rbac-route="admin.permisos.index"',false)->assertDontSee('NO_VISIBLE');
        $this->assertArrayNotHasKey('secreto',$r->viewData('permisos')[5]);
        $this->assertStringContainsString('no-store',$r->baseResponse->headers->get('Cache-Control'));
        $this->put('/admin/roles/7/permisos',$this->datos())->assertForbidden();
        Http::assertSentCount(3);
    }
    public function test_catalogo_rechaza_duplicados(): void
    {
        $this->preparar(['ADM_PERMISOS_LEER'],['*/api/v1/admin/permisos'=>Http::response([$this->permiso(),$this->permiso()])]);
        $this->get('/admin/permisos')->assertStatus(502);
    }
    public function test_formulario_permisos_solo_ofrece_delegables(): void
    {
        $p=$this->permiso();
        $this->preparar(['ADM_ROLES_LEER','ADM_PERMISOS_LEER','ADM_PERMISOS_GESTIONAR','FIN_GASTOS'],[
            '*/api/v1/admin/roles/7'=>Http::response($this->rol(['permisos'=>[$p]])),
            '*/api/v1/admin/permisos'=>Http::response([$p,$this->permiso(6,'FIN_METAS')])]);
        $this->get('/admin/roles/7')->assertOk()->assertSee('data-rbac-gestionar-permisos',false);
        $r=$this->get('/admin/roles/7/permisos')->assertOk()->assertSee('data-rbac-form-permisos',false)->assertSee('FIN_GASTOS')->assertDontSee('FIN_METAS');
        $this->assertSame([5],$r->viewData('actuales'));
        Http::assertSentCount(5);
    }
    public function test_roles_protegidos_propios_y_superiores_sin_formulario(): void
    {
        $this->preparar(['ADM_ROLES_LEER','ADM_PERMISOS_LEER','ADM_PERMISOS_GESTIONAR'],[
            '*/api/v1/admin/roles/7'=>Http::sequence()->push($this->rol(['codigo'=>'USUARIO','protegido'=>true]))
                ->push($this->rol(['codigo'=>'OPERADOR']))->push($this->rol(['permisos'=>[$this->permiso()]]))]);
        for($i=0;$i<3;$i++) $this->get('/admin/roles/7/permisos')->assertForbidden();
        Http::assertSentCount(6);
    }
    public function test_formulario_rechaza_catalogo_incompleto(): void
    {
        $this->preparar(['ADM_ROLES_LEER','ADM_PERMISOS_LEER','ADM_PERMISOS_GESTIONAR','FIN_GASTOS'],[
            '*/api/v1/admin/roles/7'=>Http::response($this->rol(['permisos'=>[$this->permiso()]])),
            '*/api/v1/admin/permisos'=>Http::response([])]);
        $this->get('/admin/roles/7/permisos')->assertStatus(502);
    }
    public function test_permisos_put_independiente_y_conjunto_exacto_incluso_vacio(): void
    {
        $this->preparar(['ADM_PERMISOS_GESTIONAR'],['*/api/v1/admin/roles/7/permisos'=>Http::sequence()->push($this->rol(['permisos'=>[$this->permiso()]]))->push($this->rol())]);
        $this->get('/admin/roles/7/permisos')->assertForbidden();
        $this->put('/admin/roles/7/permisos',$this->datos(['permisoIds'=>['5'],'codigo'=>'USUARIO']))->assertRedirect(route('cuenta.edit'));
        $this->put('/admin/roles/7/permisos',$this->datos())->assertRedirect(route('cuenta.edit'));
        Http::assertSent(fn(Request $r)=>$r->method()==='PUT' && str_ends_with($r->url(),'/api/v1/admin/roles/7/permisos') && $r->data()===['permisoIds'=>[5],'motivo'=>'Prueba'] && $r->hasHeader('Authorization','Bearer jwt-ficticio'));
        Http::assertSent(fn(Request $r)=>$r->method()==='PUT' && $r->data()===['permisoIds'=>[],'motivo'=>'Prueba']);
        Http::assertSentCount(5);
    }
    public function test_seleccion_invalida_no_envia_cambios(): void
    {
        $this->preparar(['ADM_PERMISOS_GESTIONAR','ADM_ASIGNAR_ROLES']);
        $this->put('/admin/roles/7/permisos',['motivo'=>'Prueba'])->assertStatus(400);
        $this->put('/admin/roles/7/permisos',$this->datos(['permisoIds'=>['5',5]]))->assertStatus(400);
        $this->put('/admin/roles/7/permisos',$this->datos(['permisoIds'=>range(1,24)]))->assertStatus(400);
        $this->put('/admin/usuarios/8/roles',$this->datos(['rolIds'=>['x'=>2]]))->assertStatus(400);
        $this->put('/admin/usuarios/8/roles',$this->datos(['rolIds'=>[0]]))->assertStatus(400);
        Http::assertSentCount(5);
    }
    public function test_admin_base_puede_asignar_usuario_y_no_nuevos_roles_inactivos(): void
    {
        $usuario=$this->rol(['id'=>2,'codigo'=>'USUARIO','nombre'=>'Usuario','protegido'=>true,'permisos'=>[$this->permiso()]]);
        $inactivo=$this->rol(['id'=>9,'codigo'=>'INACTIVO','activo'=>false]);
        $this->preparar(['ADM_USUARIOS_LEER','ADM_ROLES_LEER','ADM_ASIGNAR_ROLES'],[
            '*/api/v1/admin/usuarios/8'=>Http::response($this->usuario()),'*/api/v1/admin/roles'=>Http::response([$usuario,$inactivo])],'ADMINISTRADOR');
        $this->get('/admin/usuarios/8')->assertOk()->assertSee('data-rbac-asignar-roles',false);
        $r=$this->get('/admin/usuarios/8/roles')->assertOk()->assertSee('data-rbac-form-roles',false)->assertSee('Usuario (USUARIO)')->assertDontSee('INACTIVO');
        $this->assertSame([2],array_column(array_column($r->viewData('opciones'),'rol'),'id'));
    }
    public function test_asignaciones_no_delegables_se_conservan_y_no_se_ofrece_admin(): void
    {
        $r=$this->rol(['id'=>9,'codigo'=>'INACTIVO','activo'=>false,'permisos'=>[$this->permiso()]]);
        $admin=$this->rol(['id'=>1,'codigo'=>'ADMINISTRADOR','protegido'=>true]);
        $this->preparar(['ADM_USUARIOS_LEER','ADM_ROLES_LEER','ADM_ASIGNAR_ROLES'],[
            '*/api/v1/admin/usuarios/8'=>Http::response($this->usuario([$this->asignado($r)])),
            '*/api/v1/admin/roles'=>Http::response([$r,$admin,$this->rol()])]);
        $resp=$this->get('/admin/usuarios/8/roles')->assertOk()->assertSee('Asignación conservada')->assertDontSee('(ADMINISTRADOR)');
        $op=$resp->viewData('opciones');
        $this->assertTrue($op[0]['asignado']); $this->assertFalse($op[0]['editable']);
        $this->assertTrue($op[1]['editable']);
    }
    public function test_no_permite_autoasignacion_ni_cuenta_superior(): void
    {
        $r=$this->rol(['permisos'=>[$this->permiso(12,'ADM_AUDITORIA')]]);
        $this->preparar(['ADM_USUARIOS_LEER','ADM_ROLES_LEER','ADM_ASIGNAR_ROLES'],[
            '*/api/v1/admin/usuarios/8'=>Http::response($this->usuario([$this->asignado($r)])),
            '*/api/v1/admin/roles'=>Http::response([$r])]);
        $this->get('/admin/usuarios/123/roles')->assertForbidden();
        $this->put('/admin/usuarios/123/roles',$this->datos())->assertForbidden();
        $this->get('/admin/usuarios/8/roles')->assertForbidden();
        Http::assertSentCount(5);
    }
    public function test_asignar_roles_envia_solo_conjunto_y_motivo(): void
    {
        $r=$this->rol();
        $this->preparar(['ADM_ASIGNAR_ROLES','ADM_USUARIOS_LEER'],['*/api/v1/admin/usuarios/8/roles'=>Http::response($this->usuario([$this->asignado($r)]))]);
        $this->put('/admin/usuarios/8/roles',$this->datos(['rolIds'=>['7'],'activo'=>false]))->assertRedirect(route('admin.usuarios.show',8))->assertSessionHas('status','Roles de la cuenta actualizados.');
        Http::assertSent(fn(Request $r)=>$r->method()==='PUT' && str_ends_with($r->url(),'/api/v1/admin/usuarios/8/roles') && $r->data()===['rolIds'=>[7],'motivo'=>'Prueba'] && $r->hasHeader('Authorization','Bearer jwt-ficticio'));
        Http::assertSentCount(2);
    }
    public function test_rechazos_y_respuestas_inciertas_no_confirman_cambios(): void
    {
        $this->preparar(['ADM_ASIGNAR_ROLES'],['*/api/v1/admin/usuarios/8/roles'=>Http::sequence()->push(['message'=>'NO_VISIBLE'],403)->push([],409)->push($this->usuario([],9))->push([],503)->push([],401)]);
        $d=$this->datos();
        $this->put('/admin/usuarios/8/roles',$d)->assertForbidden()->assertDontSee('NO_VISIBLE');
        $this->put('/admin/usuarios/8/roles',$d)->assertStatus(409);
        $this->put('/admin/usuarios/8/roles',$d)->assertStatus(502)->assertSessionMissing('status');
        $this->put('/admin/usuarios/8/roles',$d)->assertStatus(503)->assertSee('No fue posible confirmar el cambio');
        $this->put('/admin/usuarios/8/roles',$d)->assertRedirect(route('login'))->assertSessionMissing('spring_auth.access_token');
    }

    public function test_asignacion_agrupa_roles_sin_cambiar_seleccion_ni_permisos(): void
    {
        $base=$this->rol(['id'=>2,'codigo'=>'USUARIO','nombre'=>'Usuario','protegido'=>true]);
        $inactivo=$this->rol(['id'=>9,'codigo'=>'HISTORICO','activo'=>false,'permisos'=>[$this->permiso()]]);
        $noAsignado=$this->rol(['id'=>10,'codigo'=>'OTRO_INACTIVO','activo'=>false]);
        $this->preparar(['ADM_USUARIOS_LEER','ADM_ROLES_LEER','ADM_ASIGNAR_ROLES'],[
            '*/api/v1/admin/usuarios/8'=>Http::response($this->usuario([$this->asignado($base),$this->asignado($inactivo)])),
            '*/api/v1/admin/roles'=>Http::response([$inactivo,$this->rol(),$base,$noAsignado]),
        ],'ADMINISTRADOR');
        $resp=$this->get('/admin/usuarios/8/roles')->assertOk()
            ->assertSeeInOrder(['data-rbac-grupo-asignacion="base"','Usuario (USUARIO)',
                'data-rbac-grupo-asignacion="personalizados"','Gestor (GESTOR)',
                'data-rbac-grupo-asignacion="inactivos"','Asignación conservada'],false)
            ->assertDontSee('OTRO_INACTIVO');
        $html=$resp->getContent();
        $this->assertMatchesRegularExpression('/<input type="checkbox" name="rolIds\[\]" value="2"[^>]*\bchecked\b/',$html);
        $this->assertMatchesRegularExpression('/<input type="checkbox" name="rolIds\[\]" value="7"(?![^>]*\bchecked\b)[^>]*>/',$html);
        $this->assertSeeHiddenRolConservado($html);
        Http::assertSentCount(3);
    }

    private function assertSeeHiddenRolConservado(string $html): void
    {
        $this->assertStringContainsString('<input type="hidden" name="rolIds[]" value="9">',$html);
        $this->assertMatchesRegularExpression('/<input type="checkbox" name="rolIds\[\]" value="9"[^>]*\bchecked\b[^>]*\bdisabled\b/',$html);
    }

}
