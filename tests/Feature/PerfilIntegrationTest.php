<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class PerfilIntegrationTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url' => 'http://127.0.0.1:8080', 'session.block_store' => 'array']);
        Http::preventStrayRequests();
    }

    private function sesion(bool $expired = false): array
    {
        return ['spring_auth' => ['user_id' => 123, 'access_token' => 'access-prueba',
            'refresh_token' => str_repeat('a', 43), 'expires_at' => time() + ($expired ? -1 : 500),
            'refresh_expires_at' => time() + 3600]];
    }

    private function datos(): array
    {
        return ['usuarioId'=>123, 'nombreUsuario'=>'Usuario Perfil', 'email'=>'perfil@example.invalid',
            'ingresosAproximados'=>2000000.10, 'gastosMensuales'=>1200000.05, 'dineroBolsilloEstimado'=>800000.05,
            'saldoActual'=>550000.25, 'fechaReferencia'=>'2026-12-01',
            'compromisosMensuales'=>200000, 'capacidadAhorro'=>['capacidadMensual'=>600000.05,'estado'=>'POSITIVA']];
    }

    private function entrada(): array
    {
        return ['nombre'=>'Nombre actualizado', 'ingresos_aproximados'=>'2000000.10', 'gastos_mensuales'=>'1200000.05'];
    }

    private function fakePerfil(mixed $datos, int $status = 200): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()), '*/api/v1/perfil'=>Http::response($datos,$status)]);
    }

    public function test_perfil_requires_session(): void
    {
        $this->get('/perfil')->assertRedirect(route('login'));
        $this->post('/perfil', $this->entrada())->assertRedirect(route('login'));
        Http::assertNothingSent();
    }

    public function test_perfil_renders_api_values_and_identity(): void
    {
        $this->fakePerfil($this->datos());
        $response = $this->withSession($this->sesion())->get('/perfil')->assertOk()
            ->assertSee('Usuario Perfil')->assertSee('perfil@example.invalid')
            ->assertSee('Planificación financiera')->assertSee('Ingresos mensuales aproximados')
            ->assertSee('Gastos mensuales aproximados')->assertSee('No modifican tu saldo disponible.')
            ->assertSee('Compromisos financieros adicionales al mes')->assertSee('600.000,05')
            ->assertSee('value="2000000.1"', false)->assertSee('value="1200000.05"', false)
            ->assertDontSee('Dinero de bolsillo')->assertDontSee('800.000,05')->assertDontSee('550.000,25')
            ->assertSee('Saldo inicial configurado')->assertSee('Consultar o corregir saldo inicial')
            ->assertSee('href="'.route('perfil.saldo.edit').'"', false)
            ->assertSee('class="perfil-lateral"', false)
            ->assertSeeTextInOrder(['Saldo inicial configurado', 'Consultar o corregir saldo inicial', 'Información personal y financiera'])
            ->assertDontSee('Registrar saldo inicial');
        $this->assertStringContainsString('no-store', $response->headers->get('Cache-Control'));
        Http::assertSent(fn($r) => str_ends_with($r->url(), '/perfil') && $r->method() === 'GET' && $r->hasHeader('Authorization','Bearer access-prueba'));
    }

    public function test_perfil_missing_data_is_not_zero(): void
    {
        $d = $this->datos();
        foreach (['ingresosAproximados','gastosMensuales','dineroBolsilloEstimado','saldoActual','fechaReferencia','compromisosMensuales'] as $k) $d[$k] = null;
        $d['capacidadAhorro'] = ['capacidadMensual'=>null,'estado'=>'INCOMPLETA'];
        $this->fakePerfil($d);
        $response = $this->withSession($this->sesion())->get('/perfil')->assertOk()
            ->assertSee('Registrar saldo inicial')->assertSee('¿Cuánto dinero tienes disponible actualmente')
            ->assertDontSee('Saldo inicial configurado')->assertDontSee('Dinero de bolsillo')->assertDontSee('550.000,25');
        $response->assertSeeTextInOrder(['Registrar saldo inicial', 'Información personal y financiera'])
            ->assertSee('action="'.route('perfil.saldo.registrar').'"', false)
            ->assertSee('action="'.route('perfil.update').'"', false);
        $this->assertMatchesRegularExpression('/<input\b[^>]*\bname="ingresos_aproximados"[^>]*\bvalue=""/s', $response->getContent());
        $this->assertMatchesRegularExpression('/<input\b[^>]*\bname="gastos_mensuales"[^>]*\bvalue=""/s', $response->getContent());
    }

    public function test_saldo_cero_oculta_formulario_inicial(): void
    {
        $this->fakePerfil(array_replace($this->datos(), ['saldoActual'=>0]));
        $this->withSession($this->sesion())->get('/perfil')->assertOk()
            ->assertSee('Saldo inicial configurado')->assertSee('Consultar o corregir saldo inicial')
            ->assertDontSee('Registrar saldo inicial');
    }

    public function test_perfil_preserves_negative_balance_warning(): void
    {
        $this->fakePerfil(array_replace($this->datos(), ['saldoActual'=>-125000.50]));
        $this->withSession($this->sesion())->get('/perfil')->assertOk()
            ->assertSee('Tu saldo disponible es negativo.')
            ->assertSee('Consultar o corregir saldo inicial')->assertDontSee('Registrar saldo inicial')
            ->assertDontSee('125.000,50')->assertDontSee('Dinero de bolsillo');
    }

    public function test_perfil_configured_reference_with_unknown_balance(): void
    {
        $this->fakePerfil(array_replace($this->datos(), ['saldoActual'=>null]));
        $this->withSession($this->sesion())->get('/perfil')->assertOk()
            ->assertSee('Saldo inicial configurado')->assertSee('No es posible calcular el saldo disponible')
            ->assertSee('Consultar o corregir saldo inicial')->assertDontSee('Registrar saldo inicial')
            ->assertDontSee('Dinero de bolsillo');
    }

    public function test_perfil_update_sends_only_allowed_fields(): void
    {
        $this->fakePerfil(array_replace($this->datos(), ['nombreUsuario'=>'Nombre actualizado']));
        $this->withSession($this->sesion())->post('/perfil', $this->entrada() + ['usuarioId'=>999,'email'=>'otro@example.invalid','saldoActual'=>1])
            ->assertRedirect(route('perfil.edit'))->assertSessionHas('status','Perfil actualizado correctamente.');
        Http::assertSent(fn($r) => str_ends_with($r->url(), '/perfil') && $r->method() === 'POST'
            && $r->hasHeader('Authorization','Bearer access-prueba') && $r->data() === [
                'nombre'=>'Nombre actualizado','ingresosAproximados'=>'2000000.10','gastosMensuales'=>'1200000.05']);
    }

    public function test_perfil_sends_explicit_zero_commitments(): void
    {
        $this->fakePerfil(array_replace($this->datos(), ['compromisosMensuales'=>0,
            'capacidadAhorro'=>['capacidadMensual'=>800000.05,'estado'=>'POSITIVA']]));
        $this->withSession($this->sesion())->post('/perfil', $this->entrada() + ['compromisos_mensuales'=>'0'])
            ->assertRedirect(route('perfil.edit'))->assertSessionHas('status');
        Http::assertSent(fn($r) => str_ends_with($r->url(), '/perfil') && $r->method() === 'POST'
            && ($r->data()['compromisosMensuales'] ?? null) === '0');
    }

    public function test_perfil_rejects_negative_commitments(): void
    {
        $this->fakePerfil($this->datos());
        $this->withSession($this->sesion())->from('/perfil')->post('/perfil', $this->entrada() + ['compromisos_mensuales'=>'-1'])
            ->assertRedirect('/perfil')->assertSessionHasErrors('compromisos_mensuales');
        Http::assertNotSent(fn($r) => str_ends_with($r->url(), '/perfil'));
    }

    public function test_perfil_displays_incomplete_capacity_without_inventing_zero(): void
    {
        $this->fakePerfil(array_replace($this->datos(), ['compromisosMensuales'=>null,
            'capacidadAhorro'=>['capacidadMensual'=>null,'estado'=>'INCOMPLETA']]));
        $this->withSession($this->sesion())->get('/perfil')->assertOk()
            ->assertSee('Estimación incompleta')->assertDontSee('600.000,05');
    }

    public function test_perfil_rejects_invalid_capacity_contract(): void
    {
        $this->fakePerfil(array_replace($this->datos(), ['capacidadAhorro'=>['capacidadMensual'=>-1,'estado'=>'POSITIVA']]));
        $this->withSession($this->sesion())->get('/perfil')->assertStatus(502);
    }

    public function test_perfil_rejects_invalid_input_before_api_write(): void
    {
        $this->fakePerfil($this->datos());
        $this->withSession($this->sesion())->from('/perfil')->post('/perfil', ['nombre'=>'A','ingresos_aproximados'=>'-1','gastos_mensuales'=>'10000000000'])
            ->assertRedirect('/perfil')->assertSessionHasErrors(['nombre','ingresos_aproximados','gastos_mensuales']);
        Http::assertNotSent(fn($r) => str_ends_with($r->url(), '/perfil'));
    }

    public function test_perfil_rejects_other_identity(): void
    {
        $this->fakePerfil(array_replace($this->datos(), ['usuarioId'=>999]));
        $this->withSession($this->sesion())->get('/perfil')->assertStatus(502)->assertDontSee('perfil@example.invalid');
    }

    public function test_perfil_401_invalidates_session(): void
    {
        $this->fakePerfil([],401);
        $this->withSession($this->sesion())->get('/perfil')->assertRedirect(route('login'))->assertSessionMissing('spring_auth.access_token');
    }

    public function test_perfil_refreshes_before_api(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),
            '*/api/v1/auth/refresh'=>Http::response(['accessToken'=>'nuevo','tokenType'=>'Bearer','expiresIn'=>900,'refreshToken'=>str_repeat('b',43),'refreshExpiresIn'=>604800]),
            '*/api/v1/perfil'=>Http::response($this->datos())]);
        $this->withSession($this->sesion(true))->get('/perfil')->assertOk()->assertSessionHas('spring_auth.access_token','nuevo');
        Http::assertSent(fn($r)=>str_ends_with($r->url(),'/perfil') && $r->hasHeader('Authorization','Bearer nuevo'));
        $this->assertSame(60, app('router')->getRoutes()->getByName('perfil.edit')->locksFor());
        $this->assertSame(60, app('router')->getRoutes()->getByName('perfil.update')->locksFor());
    }

    public function test_perfil_api_validation_error_does_not_report_success(): void
    {
        $this->fakePerfil([],400);
        $this->withSession($this->sesion())->post('/perfil',$this->entrada())->assertRedirect(route('perfil.edit'))
            ->assertSessionHasErrors('perfil')->assertSessionMissing('status');
    }

    public function test_perfil_handles_connection_failure(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()), '*/api/v1/perfil'=>Http::failedConnection()]);
        $this->withSession($this->sesion())->post('/perfil',$this->entrada())->assertStatus(503)->assertSee('No fue posible confirmar');
    }

    public function test_reportes_requiere_autenticacion(): void
    {
        $this->get('/reportes')->assertRedirect(route('login'));
        Http::assertNothingSent();
    }

    public function test_rbac_perfil_sin_permiso_saldo_no_ofrece_registro_ni_correccion(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response(array_replace($this->identidadFinanciera(), ['roles'=>[['codigo'=>'PERSONALIZADO','nombre'=>'Personalizado']], 'permisos'=>['FIN_PERFIL']])),
            '*/api/v1/perfil'=>Http::response(array_replace($this->datos(), ['fechaReferencia'=>null,'saldoActual'=>null]))]);
        $this->withSession($this->sesion())->get('/perfil')->assertOk()->assertSee('Planificación financiera')
            ->assertDontSee('Registrar saldo inicial')->assertDontSee('Consultar o corregir saldo inicial')
            ->assertDontSee('action="'.route('perfil.saldo.registrar').'"',false)
            ->assertDontSee('href="'.route('perfil.saldo.edit').'"',false);
        Http::assertSentCount(2);
    }
}
