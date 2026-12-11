<?php
namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class MovimientosIntegrationTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url'=>'http://127.0.0.1:8080','session.block_store'=>'array']);
        Http::preventStrayRequests();
    }
    private function sesion(): array
    {
        return ['spring_auth'=>['user_id'=>123,'access_token'=>'access-prueba','refresh_token'=>str_repeat('a',43),
            'expires_at'=>time()+500,'refresh_expires_at'=>time()+3600]];
    }
    private function saldo(): array
    {
        return ['usuarioId'=>123,'nombreUsuario'=>'Usuario de prueba','montoInicialVigente'=>500,'saldoActual'=>500,
            'fechaReferencia'=>'2026-01-01','fechaHoraReferencia'=>'2026-01-01T10:00:00.123456'];
    }
    private function datos(): array
    {
        return ['monto'=>'100.25','fecha_ingreso'=>'2026-01-02','hora_ingreso'=>'10:00:00.123457',
            'descripcion'=>'Pago','origen_ingreso'=>'Salario','clave_idempotencia'=>'550e8400-e29b-41d4-a716-446655440000'];
    }
    private function ingreso(): array
    {
        return ['usuarioId'=>123,'id'=>7,'monto'=>'100.25','fechaIngreso'=>'2026-01-02','horaIngreso'=>'10:00:00.123457','descripcion'=>'Pago','origenIngreso'=>'Salario'];
    }
    public function test_movimientos_requiere_sesion(): void
    {
        $this->get('/movimientos')->assertRedirect(route('login'));
        $this->get('/ingresos/create')->assertRedirect(route('login'));
        Http::assertNothingSent();
    }
    public function test_historial_muestra_api_y_paginacion(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/saldo-inicial'=>Http::response($this->saldo()),
            '*/api/v1/ingresos*'=>Http::response(['usuarioId'=>123,'contenido'=>[$this->ingreso()],'pagina'=>1,'tamano'=>10,'totalElementos'=>11,'totalPaginas'=>2])]);
        $this->withSession($this->sesion())->get('/movimientos?tab=ingresos&page=2')->assertOk()->assertSee('100,25')->assertSee('Salario')->assertSee('10:00:00.123457');
        Http::assertSent(fn($r)=>str_contains($r->url(),'/ingresos?page=1&size=10') && $r->hasHeader('Authorization','Bearer access-prueba'));
    }
    public function test_registro_usa_token_y_no_envia_usuario_del_formulario(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/ingresos'=>Http::response(['usuarioId'=>123,'movimientoId'=>7,'tipo'=>'ingreso','confirmado'=>true,'solicitudRepetida'=>false],201)]);
        $this->withSession($this->sesion())->post('/ingresos',$this->datos()+['usuarioId'=>999])->assertRedirect(route('movimientos.index',['tab'=>'ingresos']))->assertSessionHas('status');
        Http::assertSent(fn($r)=>$r->method()==='POST' && str_ends_with($r->url(),'/ingresos') && $r['monto']==='100.25' && $r['claveIdempotencia']===$this->datos()['clave_idempotencia'] && !isset($r['usuarioId']));
    }
    public function test_reintento_conserva_clave_y_datos(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/saldo-inicial'=>Http::response($this->saldo()),
            '*/api/v1/ingresos'=>Http::sequence()->push([],503)->push(['usuarioId'=>123,'movimientoId'=>7,'tipo'=>'ingreso','confirmado'=>true,'solicitudRepetida'=>true],200)]);
        $this->withSession($this->sesion())->post('/ingresos',$this->datos())->assertRedirect(route('ingresos.create'))->assertSessionHasErrors('movimiento');
        $this->get('/ingresos/create')->assertOk()->assertSee('Reintentar registro')->assertSee($this->datos()['clave_idempotencia']);
        $this->post('/ingresos',$this->datos())->assertRedirect(route('movimientos.index',['tab'=>'ingresos']))->assertSessionMissing('movimientos.pendiente.ingresos');
    }
    public function test_gasto_insuficiente_y_catalogo_sin_eloquent(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/saldo-inicial'=>Http::response($this->saldo()),
            '*/api/v1/categorias'=>Http::response([['id'=>8,'nombreCategoria'=>'Otros','descripcion'=>'Gastos varios']]),
            '*/api/v1/gastos'=>Http::response(['error'=>'SALDO_INSUFICIENTE'],409)]);
        $this->withSession($this->sesion())->get('/gastos/create')->assertOk()->assertSee('Otros')->assertDontSee('crea una categoría nueva');
        $this->post('/gastos',['monto'=>'600','fecha_gasto'=>'2026-01-02','hora_gasto'=>'12:00','descripcion'=>'Compra','tipo_gasto'=>'variable','categoria_idcategoria'=>'8','clave_idempotencia'=>$this->datos()['clave_idempotencia']])
            ->assertRedirect(route('gastos.create'))->assertSessionHasErrors('movimiento');
        Http::assertSent(fn($r)=>$r->method()==='POST' && str_ends_with($r->url(),'/gastos') && $r['categoriaId']===8);
    }
    public function test_editar_eliminar_y_respetar_404(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/ingresos/7'=>Http::sequence()->push($this->ingreso())->pushStatus(204),
            '*/api/v1/ingresos/99'=>Http::response([],404)]);
        $datos=$this->datos(); unset($datos['clave_idempotencia']);
        $this->withSession($this->sesion())->put('/ingresos/7',$datos)->assertRedirect(route('movimientos.index',['tab'=>'ingresos']));
        $this->delete('/ingresos/7')->assertRedirect(route('movimientos.index',['tab'=>'ingresos']));
        $this->get('/ingresos/99/edit')->assertNotFound();
        Http::assertSent(fn($r)=>$r->method()==='PUT' && str_ends_with($r->url(),'/ingresos/7'));
        Http::assertSent(fn($r)=>$r->method()==='DELETE' && str_ends_with($r->url(),'/ingresos/7'));
    }
    public function test_hora_historica_solo_envia_hora(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/ingresos/7'=>Http::response($this->ingreso())]);
        $this->withSession($this->sesion())->put('/ingresos/7',['aclarar_hora'=>'1','hora_ingreso'=>'10:00:00.123457'])->assertRedirect(route('movimientos.index',['tab'=>'ingresos']));
        Http::assertSent(fn($r)=>$r->method()==='PUT' && $r->data()===['horaIngreso'=>'10:00:00.123457']);
    }
    public function test_falla_api_no_inventa_saldo_ni_movimientos(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),'*/api/v1/saldo-inicial'=>Http::response([],503)]);
        $this->withSession($this->sesion())->get('/movimientos')->assertStatus(503)->assertDontSee('$0,00');
    }
}
