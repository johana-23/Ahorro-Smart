<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class DashboardIntegrationTest extends TestCase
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
            'refresh_token' => str_repeat('a',43), 'expires_at' => time()+($expired?-1:500), 'refresh_expires_at' => time()+3600]];
    }
    private function datos(): array
    {
        return ['nombreUsuario'=>'Usuario de prueba', 'perfil'=>['ingresosAproximados'=>2000000,'gastosMensuales'=>1200000,
            'dineroBolsilloEstimado'=>800000,'saldoActual'=>550000,'fechaReferencia'=>'2026-11-01','ahorroReservado'=>310000],
            'semaforo'=>['color'=>'indeterminado','mensaje'=>'Información insuficiente','inicio'=>'2026-08-01','fin'=>'2026-10-31'],
            'planta'=>['emoji'=>'🪴','estadoPlanta'=>'sin_aportes','mensaje'=>'Registra tu primer aporte'],
            'analisis'=>['inicio'=>'2026-11-01','fin'=>'2026-11-30','ingresos_mes'=>300000,'gastos_mes'=>100000,'balance_mes'=>200000],
            'metas'=>[['nombreMeta'=>'Meta de prueba','estadoMeta'=>'en_progreso','montoActual'=>100,'montoObjetivo'=>1000,'progreso'=>33]],
            'movimientos'=>[['tipo'=>'Ingreso','descripcion'=>'Pago','monto'=>300000,'fecha'=>'2026-11-10']],
            'recomendacion'=>'Revisa tu presupuesto','notificacionesNuevas'=>2];
    }
    private function fakeDashboard(mixed $payload, int $status = 200): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response(['userId'=>123]), '*/api/v1/dashboard'=>Http::response($payload,$status)]);
    }
    public function test_dashboard_requires_session(): void
    {
        $this->get('/dashboard')->assertRedirect(route('login'));
        Http::assertNothingSent();
    }
    public function test_dashboard_presents_api_data_without_recalculating(): void
    {
        $this->fakeDashboard($this->datos());
        $response = $this->withSession($this->sesion())->get('/dashboard')->assertOk()
            ->assertSee('Usuario de prueba')->assertSee('Saldo disponible')->assertSee('550.000,00')
            ->assertDontSee('Dinero de bolsillo')->assertDontSee('800.000,00')
            ->assertSee('Ahorro reservado en metas')->assertSee('310.000,00')
            ->assertSeeTextInOrder(['Ingresos', '$300.000,00', 'Gastos', '$100.000,00', 'Resultado del mes', '$200.000,00'])
            ->assertSee('No es un saldo adicional.')
            ->assertSee('Del 1 al 30 de noviembre de 2026')
            ->assertSee('Del 1 de agosto de 2026 al 31 de octubre de 2026')
            ->assertSee('10 de noviembre de 2026')->assertDontSee('Fecha de referencia:')
            ->assertSee('Semáforo financiero')->assertSee('Información insuficiente')
            ->assertSee('Planta de ahorro')->assertSee('Registra tu primer aporte')
            ->assertSee('33%')->assertSee('Meta de prueba')->assertSee('Últimos movimientos')
            ->assertSee('Pago')->assertSee('Revisa tu presupuesto');
        $this->assertStringContainsString('no-store', $response->headers->get('Cache-Control'));
        Http::assertSent(fn($r)=>str_ends_with($r->url(),'/dashboard') && $r->hasHeader('Authorization','Bearer access-prueba'));
    }
    public function test_empty_dashboard_does_not_invent_balance(): void
    {
        $d=$this->datos(); foreach(['ingresosAproximados','gastosMensuales','dineroBolsilloEstimado','saldoActual','fechaReferencia'] as $k) $d['perfil'][$k]=null;
        $d['perfil']['ahorroReservado']=0; $d['metas']=[]; $d['movimientos']=[];
        $d['planta']['estadoPlanta']='sin_metas'; $d['planta']['mensaje']='Crea una meta';
        $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertOk()->assertSee('Sin saldo inicial disponible registrado')->assertSee('Crea una meta')->assertSee('indeterminado')
            ->assertSee('href="'.route('perfil.edit').'"', false)
            ->assertDontSee('Dinero de bolsillo')->assertDontSee('Saldo disponible no calculable');
    }
    public function test_dashboard_configured_zero_is_a_valid_balance(): void
    {
        $d = $this->datos();
        $d['perfil']['saldoActual'] = 0;
        $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertOk()
            ->assertSee('Saldo disponible')->assertSee('$0,00')->assertDontSee('Fecha de referencia:')
            ->assertDontSee('Sin saldo inicial disponible registrado')->assertDontSee('Saldo disponible no calculable');
    }
    public function test_dashboard_preserves_negative_balance_warning(): void
    {
        $d = $this->datos();
        $d['perfil']['saldoActual'] = -125000.50;
        $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertOk()
            ->assertSee('-125.000,50')->assertSee('Tu saldo disponible es negativo.')
            ->assertDontSee('Dinero de bolsillo');
    }
    public function test_dashboard_does_not_invent_balance_when_reference_exists(): void
    {
        $d = $this->datos();
        $d['perfil']['saldoActual'] = null;
        $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertOk()
            ->assertSee('Saldo disponible no calculable con la información actual.')
            ->assertSee('href="'.route('perfil.saldo.edit').'"', false)
            ->assertDontSee('$0,00')->assertDontSee('Sin saldo inicial disponible registrado')
            ->assertDontSee('Dinero de bolsillo');
    }
    public function test_expired_token_refreshes_before_dashboard(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response(['userId'=>123]), '*/api/v1/auth/refresh'=>Http::response(['accessToken'=>'nuevo','tokenType'=>'Bearer','expiresIn'=>900,'refreshToken'=>str_repeat('b',43),'refreshExpiresIn'=>604800]), '*/api/v1/dashboard'=>Http::response($this->datos())]);
        $this->withSession($this->sesion(true))->get('/dashboard')->assertOk()->assertSessionHas('spring_auth.access_token','nuevo');
        Http::assertSent(fn($r)=>str_ends_with($r->url(),'/dashboard') && $r->hasHeader('Authorization','Bearer nuevo'));
        $this->assertSame(30, app('router')->getRoutes()->getByName('dashboard')->locksFor());
    }
    public function test_dashboard_401_invalidates_session(): void
    {
        $this->fakeDashboard([],401);
        $this->withSession($this->sesion())->get('/dashboard')->assertRedirect(route('login'))->assertSessionMissing('spring_auth.access_token');
    }
    public function test_dashboard_rejects_invalid_contract(): void
    {
        $d=$this->datos(); unset($d['perfil']['saldoActual']); $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertStatus(502)->assertSee('no es válida');
    }
    public function test_dashboard_handles_api_error(): void
    {
        $this->fakeDashboard([],500);
        $this->withSession($this->sesion())->get('/dashboard')->assertStatus(502)->assertSee('No fue posible obtener');
    }
    public function test_dashboard_handles_connection_failure(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response(['userId'=>123]), '*/api/v1/dashboard'=>Http::failedConnection()]);
        $this->withSession($this->sesion())->get('/dashboard')->assertStatus(503)->assertSee('no está disponible');
    }
    public function test_other_module_remains_blocked(): void
    {
        $this->get('/ingresos')->assertStatus(503);
        Http::assertNothingSent();
    }
}
