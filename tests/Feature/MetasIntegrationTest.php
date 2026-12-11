<?php

namespace Tests\Feature;

use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class MetasIntegrationTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url' => 'http://127.0.0.1:8080', 'session.block_store' => 'array']);
        Http::preventStrayRequests();
    }

    private function sesion(): array
    {
        return ['spring_auth' => ['user_id' => 123, 'access_token' => 'access-prueba', 'refresh_token' => str_repeat('a',43), 'expires_at' => time()+500, 'refresh_expires_at' => time()+3600]];
    }

    private function meta(array $cambios = []): array
    {
        return array_replace(['usuarioId'=>123,'id'=>7,'nombreMeta'=>'Viaje','montoActual'=>'200.00','montoObjetivo'=>'1000.00','montoPendiente'=>'800.00','fechaInicio'=>'2026-12-06','plazoMeses'=>6,'fechaLimite'=>'2027-06-06','estadoMeta'=>'en_progreso','progreso'=>20,'tieneImagen'=>false], $cambios);
    }

    private function datos(): array
    {
        return ['nombre_meta'=>'Viaje','monto_objetivo'=>'1000.00','monto_inicial'=>'200.00','plazo_meses'=>'6','clave_idempotencia'=>'550e8400-e29b-41d4-a716-446655440000'];
    }

    private function confirmacion(bool $repetida = false): array
    {
        return ['usuarioId'=>123,'movimientoId'=>7,'tipo'=>'meta','confirmado'=>true,'solicitudRepetida'=>$repetida];
    }

    public function test_rutas_protegidas_y_operaciones_pendientes_bloqueadas(): void
    {
        $this->get('/metas')->assertRedirect(route('login'));
        $this->get('/metas/7/imagen')->assertRedirect(route('login'));
        $this->post('/metas/7/aportar', ['monto'=>'100'])->assertRedirect(route('login'));
        $this->delete('/metas/7')->assertStatus(503);
        Http::assertNothingSent();
    }

    public function test_listado_paginado_y_detalle_api(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()), '*/api/v1/metas/7'=>Http::response($this->meta()),
            '*/api/v1/metas?*'=>Http::response(['usuarioId'=>123,'contenido'=>[$this->meta()],'pagina'=>1,'tamano'=>10,'totalElementos'=>11,'totalPaginas'=>2])]);
        $this->withSession($this->sesion())->get('/metas?page=2')->assertOk()->assertSee('Viaje')->assertSee('200,00');
        $this->get('/metas/7')->assertOk()->assertSee('800,00')->assertSee('Editar meta');
        Http::assertSent(fn($r)=>str_contains($r->url(),'/metas?page=1&size=10') && $r->hasHeader('Authorization','Bearer access-prueba'));
    }

    public function test_encabezado_metas_muestra_nombre_del_usuario_autenticado(): void
    {
        Http::fake([
            '*/api/v1/auth/me' => Http::response($this->identidadFinanciera()),
            '*/api/v1/perfil' => Http::response(['usuarioId' => 123, 'nombreUsuario' => 'Nombre de prueba']),
            '*/api/v1/metas?*' => Http::response(['usuarioId'=>123,'contenido'=>[$this->meta()],'pagina'=>0,'tamano'=>10,'totalElementos'=>1,'totalPaginas'=>1]),
            '*/api/v1/metas/7' => Http::response($this->meta()),
        ]);
        $this->withSession($this->sesion())->get('/metas')->assertOk()->assertSee('Nombre de prueba');
        $this->get('/metas/create')->assertOk()->assertSee('Nombre de prueba');
        $this->get('/metas/7')->assertOk()->assertSee('Nombre de prueba');
        Http::assertSent(fn($r) => $r->method() === 'GET' && str_ends_with($r->url(), '/api/v1/perfil')
            && $r->hasHeader('Authorization', 'Bearer access-prueba'));
    }

    public function test_encabezado_no_muestra_nombre_ajeno_ni_impide_consultar_metas(): void
    {
        Http::fake([
            '*/api/v1/auth/me' => Http::response(array_replace($this->identidadFinanciera(), [
                'nombre' => 'Titular verificado',
            ])),
            '*/api/v1/perfil' => Http::sequence()
                ->push(['usuarioId' => 999, 'nombreUsuario' => 'Identidad ajena'], 200)
                ->push([], 503),
            '*/api/v1/metas/7' => Http::response($this->meta()),
        ]);
        // Si el perfil financiero no es confiable, usar la identidad validada por /auth/me.
        $this->withSession($this->sesion())->get('/metas/7')->assertOk()->assertSee('Viaje')
            ->assertSee('<h3>Titular verificado</h3>', false)->assertDontSee('Identidad ajena');
        $this->get('/metas/7')->assertOk()->assertSee('Viaje')
            ->assertSee('<h3>Titular verificado</h3>', false)->assertDontSee('Identidad ajena');
        $this->assertCount(2, Http::recorded(fn($r) => $r->method() === 'GET'
            && str_ends_with($r->url(), '/api/v1/perfil')
            && $r->hasHeader('Authorization', 'Bearer access-prueba')));
    }

    public function test_creacion_y_reintento_con_misma_clave(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()), '*/api/v1/metas'=>Http::sequence()->push([],503)->push($this->confirmacion(true),200)]);
        $this->withSession($this->sesion())->post('/metas',$this->datos())->assertRedirect(route('metas.create'))->assertSessionHas('metas.pendiente');
        $this->get('/metas/create')->assertOk()->assertSee('Reintentar creación');
        $this->post('/metas',array_replace($this->datos(),['nombre_meta'=>'Otra']))->assertRedirect(route('metas.create'))->assertSessionHasErrors('meta');
        $this->post('/metas',$this->datos())->assertRedirect(route('metas.show',7))->assertSessionMissing('metas.pendiente');
        Http::assertSent(fn($r)=>$r->method()==='POST' && str_ends_with($r->url(),'/metas') && $r['montoInicial']==='200.00' && $r['claveIdempotencia']===$this->datos()['clave_idempotencia']);
        $this->assertCount(2, Http::recorded(fn($r)=>$r->method()==='POST' && str_ends_with($r->url(),'/metas')));
    }

    public function test_edicion_y_propiedad(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/metas/7'=>Http::response($this->meta()), '*/api/v1/metas/8'=>Http::response([],404), '*/api/v1/metas/9'=>Http::response($this->meta(['usuarioId'=>999,'id'=>9]))]);
        $this->withSession($this->sesion())->get('/metas/7/edit')->assertOk()->assertSee('Guardar cambios');
        $datos=$this->datos(); unset($datos['monto_inicial'],$datos['clave_idempotencia']);
        $this->put('/metas/7',$datos)->assertRedirect(route('metas.show',7));
        $this->get('/metas/8')->assertNotFound();
        $this->get('/metas/9')->assertStatus(502)->assertDontSee('Viaje');
        Http::assertSent(fn($r)=>$r->method()==='PUT' && $r->data()===['nombreMeta'=>'Viaje','montoObjetivo'=>'1000.00','plazoMeses'=>6]);
    }

    public function test_validacion_no_envia_creacion_invalida(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera())]);
        $this->withSession($this->sesion())->from('/metas/create')->post('/metas',array_replace($this->datos(),['monto_inicial'=>'2000.00']))->assertRedirect('/metas/create')->assertSessionHasErrors('monto_inicial');
        Http::assertNotSent(fn($r)=>$r->method()==='POST');
    }

    private function png(): string
    {
        return base64_decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/lZkAAAAASUVORK5CYII=');
    }

    public function test_imagen_privada_y_tipo_de_contenido(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()), '*/api/v1/metas/7/imagen'=>Http::response($this->png(),200,['Content-Type'=>'image/png']), '*/api/v1/metas/8/imagen'=>Http::response([],404), '*/api/v1/metas/9/imagen'=>Http::response('<html>no</html>',200,['Content-Type'=>'text/html'])]);
        $this->withSession($this->sesion())->get('/metas/7/imagen')->assertOk()->assertHeader('Content-Type','image/png')->assertHeader('X-Content-Type-Options','nosniff');
        $this->get('/metas/8/imagen')->assertNotFound();
        $this->get('/metas/9/imagen')->assertStatus(502);
    }

    public function test_fallo_imagen_no_repite_creacion(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/metas'=>Http::response($this->confirmacion(),201),'*/api/v1/metas/7/imagen'=>Http::response([],503)]);
        $archivo = UploadedFile::fake()->createWithContent('meta.png', $this->png());
        $this->withSession($this->sesion())->post('/metas', $this->datos()+['imagen'=>$archivo])->assertRedirect(route('metas.show',7))->assertSessionHasErrors('imagen')->assertSessionMissing('metas.pendiente');
        $this->assertCount(1, Http::recorded(fn($r)=>$r->method()==='POST' && str_ends_with($r->url(),'/metas')));
    }

    public function test_rbac_meta_sin_permisos_asociados_oculta_acciones_y_no_consulta_perfil(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response(array_replace($this->identidadFinanciera(), ['roles'=>[['codigo'=>'PERSONALIZADO','nombre'=>'Personalizado']], 'permisos'=>['FIN_METAS']])),
            '*/api/v1/metas/7'=>Http::response($this->meta())]);
        $r=$this->withSession($this->sesion())->get('/metas/7')->assertOk()->assertSee('Viaje')->assertSee('Editar meta')
            ->assertSee('<h3>Usuario de prueba</h3>',false);
        foreach (['metas.planes.index','metas.aportes.index','metas.simulacion.index'] as $ruta) {
            $r->assertDontSee('href="'.route($ruta,7).'"',false);
        }
        Http::assertSentCount(2);
    }
}
