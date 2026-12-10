<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Illuminate\Http\Client\Request;
use Tests\TestCase;

final class MovimientosRbacTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url'=>'http://127.0.0.1:8080','session.block_store'=>'array']);
        Http::preventStrayRequests();
        $this->withSession(['spring_auth'=>['user_id'=>123,'access_token'=>'jwt-prueba',
            'refresh_token'=>str_repeat('a',43),'expires_at'=>time()+500,'refresh_expires_at'=>time()+3600]]);
    }

    private function identidad(string ...$permisos): array
    {
        return array_replace($this->identidadFinanciera(), [
            'roles'=>[['codigo'=>'PERSONALIZADO','nombre'=>'Personalizado']], 'permisos'=>$permisos,
        ]);
    }

    private function pagina(): array
    {
        return ['usuarioId'=>123,'contenido'=>[],'pagina'=>0,'tamano'=>10,'totalElementos'=>0,'totalPaginas'=>0];
    }

    private function gasto(): array
    {
        return ['usuarioId'=>123,'id'=>7,'monto'=>'20.00','fechaGasto'=>'2026-01-02',
            'horaGasto'=>'10:00:00','descripcion'=>'Compra histórica','tipoGasto'=>'variable',
            'categoriaId'=>9,'categoriaNombre'=>'Categoría anterior'];
    }

    private function catalogo(): array
    {
        return [['id'=>8,'nombreCategoria'=>'Otros','descripcion'=>'Gastos varios']];
    }

    private function datos(): array
    {
        return ['monto'=>'20.00','fecha_gasto'=>'2026-01-02','hora_gasto'=>'10:00:00',
            'descripcion'=>'Compra histórica','tipo_gasto'=>'variable','categoria_idcategoria'=>'9'];
    }

    private function sinConsultaSaldo(): void
    {
        Http::assertNotSent(fn(Request $r)=>str_ends_with($r->url(),'/api/v1/saldo-inicial'));
    }

    public function test_ingresos_sin_permiso_saldo_muestra_solo_pestana_autorizada(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidad('FIN_INGRESOS')),
            '*/api/v1/ingresos*'=>Http::response($this->pagina())]);
        $this->get('/movimientos')->assertOk()->assertSee('Historial de ingresos')
            ->assertSee('No tienes permiso para consultar el saldo disponible')
            ->assertSee('data-rbac-route="movimientos.index"',false)
            ->assertDontSee(route('movimientos.index',['tab'=>'gastos']),false)
            ->assertDontSee('$0,00');
        $this->sinConsultaSaldo();
        Http::assertSentCount(2);
    }

    public function test_gastos_sin_permiso_saldo_selecciona_pestana_autorizada(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidad('FIN_GASTOS')),
            '*/api/v1/gastos*'=>Http::response($this->pagina())]);
        $this->get('/movimientos')->assertOk()->assertSee('Historial de gastos')->assertSee('Nuevo gasto')
            ->assertSee('data-rbac-route="gastos.index"',false)
            ->assertDontSee(route('movimientos.index',['tab'=>'ingresos']),false);
        $this->sinConsultaSaldo();
        Http::assertSentCount(2);
    }

    public function test_pestana_explicita_no_amplia_permisos(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidad('FIN_GASTOS'))]);
        $this->getJson('/movimientos?tab=ingresos')->assertForbidden();
        $this->getJson('/ingresos/create')->assertForbidden();
        $this->getJson('/perfil/saldo-inicial')->assertForbidden();
        Http::assertSentCount(3);
    }

    public function test_formulario_ingreso_no_consulta_saldo_sin_permiso(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidad('FIN_INGRESOS'))]);
        $this->get('/ingresos/create')->assertOk()->assertSee('Guardar ingreso')
            ->assertSee('No tienes permiso para consultar el saldo disponible');
        $this->sinConsultaSaldo();
        Http::assertSentCount(1);
    }

    public function test_edicion_conserva_categoria_historica_y_envia_identificador_original(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidad('FIN_GASTOS')),
            '*/api/v1/gastos/7'=>Http::response($this->gasto()),
            '*/api/v1/categorias'=>Http::response($this->catalogo())]);
        $this->get('/gastos/7/edit')->assertOk()
            ->assertSee('Categoría anterior (histórica, no disponible para nuevos gastos)')
            ->assertSee('value="9" selected',false)->assertSee('Otros');
        $this->put('/gastos/7',$this->datos())->assertRedirect(route('movimientos.index',['tab'=>'gastos']));
        Http::assertSent(fn(Request $r)=>$r->method()==='PUT' && str_ends_with($r->url(),'/gastos/7')
            && $r['categoriaId']===9 && $r->hasHeader('Authorization','Bearer jwt-prueba'));
        $this->sinConsultaSaldo();
    }

    public function test_nuevo_gasto_muestra_solo_catalogo_activo_y_no_inventa_saldo(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidad('FIN_GASTOS')),
            '*/api/v1/categorias'=>Http::response($this->catalogo())]);
        $this->get('/gastos/create')->assertOk()->assertSee('Guardar gasto')->assertSee('Otros')
            ->assertDontSee('value="9"',false)->assertDontSee('Categoría anterior')->assertDontSee('$0,00');
        $this->sinConsultaSaldo();
        Http::assertSentCount(2);
    }

    public function test_reintento_pendiente_conserva_categoria_que_ya_no_esta_en_catalogo(): void
    {
        $datos=$this->datos()+['clave_idempotencia'=>'550e8400-e29b-41d4-a716-446655440000'];
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidad('FIN_GASTOS')),
            '*/api/v1/categorias'=>Http::response($this->catalogo()),
            '*/api/v1/gastos'=>Http::sequence()->push([],503)->push(['usuarioId'=>123,'movimientoId'=>7,
                'tipo'=>'gasto','confirmado'=>true,'solicitudRepetida'=>true],200)]);
        $this->post('/gastos',$datos)->assertRedirect(route('gastos.create'))->assertSessionHasErrors('movimiento');
        $this->get('/gastos/create')->assertOk()->assertSee('Reintentar registro')
            ->assertSee('Categoría de la solicitud pendiente (no disponible actualmente)')
            ->assertSee('name="categoria_idcategoria" value="9"',false)->assertSee($datos['clave_idempotencia']);
        $this->post('/gastos',$datos)->assertRedirect(route('movimientos.index',['tab'=>'gastos']))
            ->assertSessionMissing('movimientos.pendiente.gastos');
        Http::assertSent(fn(Request $r)=>$r->method()==='POST' && str_ends_with($r->url(),'/gastos')
            && $r['categoriaId']===9 && $r['claveIdempotencia']===$datos['clave_idempotencia']);
        $this->sinConsultaSaldo();
    }

    public function test_saldo_no_configurado_con_permiso_mantiene_bloqueo_y_enlace_autorizado(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidad('FIN_GASTOS','FIN_SALDO')),
            '*/api/v1/categorias'=>Http::response($this->catalogo()),
            '*/api/v1/saldo-inicial'=>Http::response(['usuarioId'=>123,'nombreUsuario'=>'Usuario de prueba',
                'montoInicialVigente'=>null,'saldoActual'=>null,'fechaReferencia'=>null,'fechaHoraReferencia'=>null])]);
        $this->get('/gastos/create')->assertOk()->assertSee('Debes configurar el saldo inicial antes de registrar gastos')
            ->assertSee(route('perfil.saldo.edit'),false)->assertDontSee(route('perfil.edit').'"',false)
            ->assertDontSee('Guardar gasto');
    }
}
