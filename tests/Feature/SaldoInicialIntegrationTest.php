<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class SaldoInicialIntegrationTest extends TestCase
{
    private const RUTA = '/perfil/saldo-inicial';
    private const CLAVE = '7b761d40-ec30-4b4f-9867-7fc856dd4193';

    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url' => 'http://127.0.0.1:8080', 'session.block_store' => 'array']);
        Http::preventStrayRequests();
    }

    private function sesion(): array
    {
        return ['spring_auth' => ['user_id' => 123, 'access_token' => 'access-prueba',
            'refresh_token' => str_repeat('a', 43), 'expires_at' => time() + 500,
            'refresh_expires_at' => time() + 3600]];
    }

    private function saldo(bool $existe = true): array
    {
        return ['usuarioId' => 123, 'nombreUsuario' => 'Usuario Saldo',
            'montoInicialVigente' => $existe ? 300000 : null,
            'fechaReferencia' => $existe ? '2026-12-01' : null,
            'fechaHoraReferencia' => $existe ? '2026-12-01T10:00:00.123456' : null, 'saldoActual' => $existe ? -100000.25 : null];
    }

    private function ajuste(): array
    {
        return ['id' => 10, 'usuarioResponsableId' => 123, 'montoAnterior' => 500000,
            'montoNuevo' => 300000, 'motivo' => 'Corrección del inicio', 'fechaAjuste' => '2026-12-03T12:00:00'];
    }

    private function entrada(): array
    {
        return ['monto' => '300000.00', 'motivo' => 'Corrección del inicio', 'clave_idempotencia' => self::CLAVE];
    }

    public function test_protege_todas_las_rutas(): void
    {
        $this->get(self::RUTA)->assertRedirect(route('login'));
        $this->post(self::RUTA, ['monto' => '0'])->assertRedirect(route('login'));
        $this->post(self::RUTA.'/ajustes', $this->entrada())->assertRedirect(route('login'));
        Http::assertNothingSent();
    }

    public function test_muestra_registro_ausente_sin_inventar_saldo(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidadFinanciera()),
            '*/api/v1/saldo-inicial' => Http::response($this->saldo(false)),
            '*/api/v1/saldo-inicial/ajustes' => Http::response(['usuarioId' => 123, 'ajustes' => []])]);
        $r = $this->withSession($this->sesion())->get(self::RUTA)->assertOk()
            ->assertSee('Registrar saldo inicial')->assertSee('Aún no hay ajustes registrados.');
        $this->assertStringContainsString('no-store', $r->headers->get('Cache-Control'));
        Http::assertSent(fn($r) => str_ends_with($r->url(), '/saldo-inicial') && $r->method() === 'GET' && $r->hasHeader('Authorization', 'Bearer access-prueba'));
    }

    public function test_presenta_historial_y_advertencia_negativa(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidadFinanciera()),
            '*/api/v1/saldo-inicial' => Http::response($this->saldo()),
            '*/api/v1/saldo-inicial/ajustes' => Http::response(['usuarioId' => 123, 'ajustes' => [$this->ajuste()]])]);
        $this->withSession($this->sesion())->get(self::RUTA)->assertOk()
            ->assertSee('300.000,00')->assertSee('-100.000,25')->assertSee('Tu saldo disponible es negativo')
            ->assertSeeTextInOrder(['Saldo disponible', '-100.000,25'])->assertDontSee('Saldo disponible real')
            ->assertSee('Corrección del inicio')->assertSee('500.000,00')
            ->assertSee('Fecha de registro del saldo inicial')->assertSee('1 de diciembre de 2026')->assertSee('10:00 a. m.')
            ->assertSee('3 de diciembre de 2026')->assertSee('12:00 p. m.')
            ->assertDontSee('2026-12-01 10:00:00.123456')->assertDontSee('2026-12-03 12:00:00');
    }

    public function test_saldo_historico_sin_hora_conserva_referencia(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidadFinanciera()),
            '*/api/v1/saldo-inicial' => Http::response(array_replace($this->saldo(), ['fechaHoraReferencia' => null])),
            '*/api/v1/saldo-inicial/ajustes' => Http::response(['usuarioId' => 123, 'ajustes' => []])]);
        $this->withSession($this->sesion())->get(self::RUTA)->assertOk()
            ->assertSee('1 de diciembre de 2026')->assertSee('Registro anterior sin hora')->assertDontSee('12:00 a. m.');
    }

    public function test_referencia_exacta_que_no_coincide_con_fecha_es_rechazada(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidadFinanciera()),
            '*/api/v1/saldo-inicial' => Http::response(array_replace($this->saldo(), ['fechaHoraReferencia' => '2026-12-02T10:00:00']))]);
        $this->withSession($this->sesion())->get(self::RUTA)->assertStatus(502);
    }

    public function test_registro_envia_solo_monto_y_acepta_cero(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidadFinanciera()),
            '*/api/v1/saldo-inicial' => Http::response(array_replace($this->saldo(), ['montoInicialVigente' => 0, 'saldoActual' => 0]), 201)]);
        $this->withSession($this->sesion())->post(self::RUTA, ['monto' => '0', 'usuarioId' => 999, 'fechaReferencia' => '2000-01-01'])
            ->assertRedirect(route('perfil.edit'))->assertSessionHas('status');
        Http::assertSent(fn($r) => str_ends_with($r->url(), '/saldo-inicial') && $r->method() === 'POST' && $r->data() === ['monto' => '0']);
    }

    public function test_ajuste_envia_clave_y_campos_autorizados(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidadFinanciera()),
            '*/api/v1/saldo-inicial/ajustes' => Http::response(['usuarioId' => 123, 'ajuste' => $this->ajuste()])]);
        $this->withSession($this->sesion())->post(self::RUTA.'/ajustes', $this->entrada() + ['usuarioId' => 999, 'montoAnterior' => '1'])
            ->assertRedirect(route('perfil.saldo.edit'))->assertSessionHas('status');
        Http::assertSent(fn($r) => str_ends_with($r->url(), '/ajustes') && $r->method() === 'POST'
            && $r->data() === ['montoNuevo' => '300000.00', 'motivo' => 'Corrección del inicio', 'claveIdempotencia' => self::CLAVE]);
    }

    public function test_rechaza_importes_invalidos_y_ajuste_sin_motivo(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidadFinanciera())]);
        foreach (['-1', '1.001', '10000000000'] as $monto) {
            $this->withSession($this->sesion())->from(self::RUTA)->post(self::RUTA, ['monto' => $monto])->assertSessionHasErrors('monto');
        }
        $this->withSession($this->sesion())->from(self::RUTA)->post(self::RUTA.'/ajustes', ['monto' => '1', 'motivo' => ' ', 'clave_idempotencia' => 'incorrecta'])
            ->assertSessionHasErrors(['motivo', 'clave_idempotencia']);
        Http::assertNotSent(fn($r) => str_contains($r->url(), '/saldo-inicial'));
    }

    public function test_rechaza_identidad_ajena(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidadFinanciera()),
            '*/api/v1/saldo-inicial' => Http::response(array_replace($this->saldo(), ['usuarioId' => 999]))]);
        $this->withSession($this->sesion())->get(self::RUTA)->assertStatus(502)->assertDontSee('300.000,00');
    }

    public function test_conflicto_no_reporta_exito(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidadFinanciera()),
            '*/api/v1/saldo-inicial/ajustes' => Http::response([], 409)]);
        $this->withSession($this->sesion())->post(self::RUTA.'/ajustes', $this->entrada())
            ->assertRedirect(route('perfil.saldo.edit'))->assertSessionHasErrors('saldo')->assertSessionMissing('status');
    }

    public function test_conexion_fallida_conserva_clave_para_reintento(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidadFinanciera()),
            '*/api/v1/saldo-inicial/ajustes' => Http::failedConnection()]);
        $this->withSession($this->sesion())->post(self::RUTA.'/ajustes', $this->entrada())
            ->assertRedirect(route('perfil.saldo.edit'))->assertSessionHasErrors('saldo')->assertSessionMissing('status')
            ->assertSessionHas('_old_input.clave_idempotencia', self::CLAVE);
    }

    public function test_401_invalida_sesion(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidadFinanciera()),
            '*/api/v1/saldo-inicial' => Http::response([], 401)]);
        $this->withSession($this->sesion())->get(self::RUTA)->assertRedirect(route('login'))->assertSessionMissing('spring_auth.access_token');
    }

    public function test_rutas_con_bloqueo_de_sesion_y_otros_modulos_protegidos(): void
    {
        foreach (['edit', 'registrar', 'ajustar'] as $ruta) {
            $this->assertSame(90, app('router')->getRoutes()->getByName('perfil.saldo.'.$ruta)->locksFor());
        }
        $this->get('/reportes')->assertRedirect(route('login'));
        Http::assertNothingSent();
    }

    public function test_rbac_saldo_independiente_registra_y_regresa_a_ruta_autorizada(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response(array_replace($this->identidadFinanciera(), ['roles'=>[['codigo'=>'PERSONALIZADO','nombre'=>'Personalizado']], 'permisos'=>['FIN_SALDO']])),
            '*/api/v1/saldo-inicial'=>Http::sequence()->push(array_replace($this->saldo(), ['montoInicialVigente'=>0,'saldoActual'=>0]),201)->push($this->saldo()),
            '*/api/v1/saldo-inicial/ajustes'=>Http::response(['usuarioId'=>123,'ajustes'=>[]])]);
        $this->withSession($this->sesion())->post(self::RUTA,['monto'=>'0'])->assertRedirect(route('perfil.saldo.edit'))->assertSessionHas('status');
        $this->get(self::RUTA)->assertOk()->assertDontSee('href="'.route('perfil.edit').'"',false);
        Http::assertNotSent(fn($r)=>str_ends_with($r->url(),'/api/v1/perfil'));
    }
}
