<?php

namespace Tests\Feature;

use Illuminate\Http\Client\Request;
use Illuminate\Support\Facades\Http;
use Tests\TestCase;

final class AdminCategoriasRbacTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url'=>'http://127.0.0.1:8080','session.block_store'=>'array']);
        Http::preventStrayRequests();
        $this->withSession(['spring_auth'=>['user_id'=>123,'access_token'=>'jwt-ficticio','refresh_token'=>str_repeat('a',43),
            'expires_at'=>time()+500,'refresh_expires_at'=>time()+3600]]);
    }

    private function categoria(array $cambios = []): array
    {
        return array_replace(['id'=>7,'nombre'=>'Transporte','descripcion'=>null,'activa'=>true],$cambios);
    }

    private function preparar(array $respuestas = [], array $permisos = ['ADM_CATEGORIAS']): void
    {
        $identidad = array_replace($this->identidadFinanciera(),['roles'=>[['codigo'=>'OPERADOR','nombre'=>'Operador']],'permisos'=>$permisos]);
        Http::fake(['*/api/v1/auth/me'=>Http::response($identidad)]+$respuestas);
    }

    public function test_catalogo_administrativo_muestra_categorias_activas_e_inactivas(): void
    {
        $this->preparar(['*/api/v1/admin/categorias'=>Http::response([$this->categoria(['secreto'=>'NO_VISIBLE']),$this->categoria(['id'=>8,'nombre'=>'Histórica','activa'=>false])])]);
        $r = $this->get('/admin/categorias')->assertOk()->assertSee('Transporte')->assertSee('Histórica')->assertSee('Inactiva')
            ->assertSee('data-rbac-route="admin.categorias.index"',false)->assertSee('data-rbac-crear-categoria',false)->assertSee('data-rbac-editar-categoria',false)->assertDontSee('NO_VISIBLE');
        $this->assertArrayNotHasKey('secreto',$r->viewData('categorias')[7]);
        $this->assertStringContainsString('no-store',$r->baseResponse->headers->get('Cache-Control'));
        Http::assertSent(fn(Request $r)=>$r->method()==='GET' && str_ends_with($r->url(),'/api/v1/admin/categorias') && $r->hasHeader('Authorization','Bearer jwt-ficticio'));
        Http::assertSentCount(2);
    }

    public function test_catalogo_vacio_y_respuestas_invalidas(): void
    {
        $this->preparar(['*/api/v1/admin/categorias'=>Http::sequence()->push([])->push([$this->categoria(),$this->categoria()])->push([$this->categoria(['activa'=>'true'])])]);
        $this->get('/admin/categorias')->assertOk()->assertSee('No se encontraron categorías.');
        $this->get('/admin/categorias')->assertStatus(502);
        $this->get('/admin/categorias')->assertStatus(502);
    }

    public function test_usuario_sin_permiso_no_puede_consultar_ni_modificar(): void
    {
        $this->preparar([],['FIN_GASTOS']);
        $this->get('/admin/categorias')->assertForbidden();
        $this->post('/admin/categorias',['nombre'=>'Otra'])->assertForbidden();
        $this->patch('/admin/categorias/7',['activa'=>'0'])->assertForbidden();
        Http::assertSentCount(3);
    }

    public function test_crear_categoria_envia_solo_campos_autorizados(): void
    {
        $this->preparar(['*/api/v1/admin/categorias'=>Http::response($this->categoria(),201)]);
        $this->post('/admin/categorias',['nombre'=>'Transporte','motivo'=>'Prueba','activa'=>false,'id'=>99])
            ->assertRedirect(route('admin.categorias.index'))->assertSessionHas('status','Categoría creada correctamente.');
        Http::assertSent(fn(Request $r)=>$r->method()==='POST' && str_ends_with($r->url(),'/api/v1/admin/categorias')
            && $r->data()===['nombre'=>'Transporte','descripcion'=>null,'motivo'=>'Prueba'] && $r->hasHeader('Authorization','Bearer jwt-ficticio'));
        Http::assertSentCount(2);
    }

    public function test_validacion_local_no_envia_mutaciones_invalidas(): void
    {
        $this->preparar();
        $this->post('/admin/categorias',['nombre'=>str_repeat('a',51),'motivo'=>'Prueba'])->assertStatus(400);
        $this->post('/admin/categorias',['nombre'=>'Nueva'])->assertStatus(400);
        $this->patch('/admin/categorias/7',['activa'=>'2','motivo'=>'Prueba'])->assertStatus(400);
        $this->patch('/admin/categorias/7',['motivo'=>'Prueba'])->assertStatus(400);
        $this->patch('/admin/categorias/0',['activa'=>'0','motivo'=>'Prueba'])->assertNotFound();
        Http::assertSentCount(5);
    }

    public function test_desactivar_y_reactivar_sin_modificar_nombre(): void
    {
        $this->preparar(['*/api/v1/admin/categorias/7'=>Http::sequence()->push($this->categoria(['activa'=>false]))->push($this->categoria())]);
        $this->patch('/admin/categorias/7',['activa'=>'0','motivo'=>'Retirar'])->assertRedirect(route('admin.categorias.index'))->assertSessionHas('status');
        $this->patch('/admin/categorias/7',['activa'=>'1','motivo'=>'Reactivar'])->assertRedirect(route('admin.categorias.index'));
        Http::assertSent(fn(Request $r)=>$r->method()==='PATCH' && $r->data()===['motivo'=>'Retirar','activa'=>false]);
        Http::assertSent(fn(Request $r)=>$r->method()==='PATCH' && $r->data()===['motivo'=>'Reactivar','activa'=>true]);
        Http::assertSentCount(4);
    }

    public function test_editar_y_limpiar_descripcion(): void
    {
        $this->preparar(['*/api/v1/admin/categorias/7'=>Http::response($this->categoria(['nombre'=>'Movilidad']))]);
        $this->patch('/admin/categorias/7',['nombre'=>'Movilidad','descripcion'=>'','motivo'=>'Prueba','id'=>8])
            ->assertRedirect(route('admin.categorias.index'))->assertSessionHas('status');
        Http::assertSent(fn(Request $r)=>$r->method()==='PATCH' && str_ends_with($r->url(),'/api/v1/admin/categorias/7')
            && $r->data()===['motivo'=>'Prueba','nombre'=>'Movilidad','descripcion'=>'']);
    }

    public function test_conflictos_de_nombre_y_categoria_en_uso(): void
    {
        $this->preparar(['*/api/v1/admin/categorias/7'=>Http::sequence()->push(['error'=>'CATEGORIA_EN_USO','message'=>'DETALLE_INTERNO'],409)
            ->push(['error'=>'CATEGORIA_DUPLICADA'],409)]);
        $d=['nombre'=>'Otro','motivo'=>'Prueba'];
        $this->patch('/admin/categorias/7',$d)->assertStatus(409)->assertSee('No puedes renombrar una categoría con gastos asociados')->assertDontSee('DETALLE_INTERNO');
        $this->patch('/admin/categorias/7',$d)->assertStatus(409)->assertSee('Ya existe una categoría con ese nombre.');
    }

    public function test_no_confirma_respuesta_ajena_o_incierta(): void
    {
        $this->preparar(['*/api/v1/admin/categorias/7'=>Http::sequence()->push($this->categoria(['id'=>8,'activa'=>false]))->push($this->categoria())->push([],503)]);
        $d=['activa'=>'0','motivo'=>'Prueba'];
        $this->patch('/admin/categorias/7',$d)->assertStatus(502)->assertSessionMissing('status');
        $this->patch('/admin/categorias/7',$d)->assertStatus(502)->assertSessionMissing('status');
        $this->patch('/admin/categorias/7',$d)->assertStatus(503)->assertSee('No fue posible confirmar el cambio')->assertSessionMissing('status');
    }

    public function test_backend_rechaza_acceso_y_sesion_revocada(): void
    {
        $this->preparar(['*/api/v1/admin/categorias'=>Http::sequence()->push([],403)->push([],401)]);
        $this->get('/admin/categorias')->assertForbidden();
        $this->get('/admin/categorias')->assertRedirect(route('login'))->assertSessionMissing('spring_auth.access_token');
    }
}
