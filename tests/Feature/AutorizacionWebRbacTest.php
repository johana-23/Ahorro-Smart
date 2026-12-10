<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Tests\TestCase;

final class AutorizacionWebRbacTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url' => 'http://127.0.0.1:8080', 'session.block_store' => 'array']);
        Http::preventStrayRequests();
    }

    private function identidad(array $permisos, array $roles = []): array
    {
        if ($roles === [] && $permisos !== []) $roles = [['codigo'=>'PERSONALIZADO','nombre'=>'Personalizado']];
        return array_replace($this->identidadFinanciera(), ['roles' => $roles, 'permisos' => $permisos]);
    }

    private function sesion(): array
    {
        return ['spring_auth' => ['user_id' => 123, 'access_token' => 'jwt-ficticio',
            'refresh_token' => str_repeat('a', 43), 'expires_at' => time()+500,
            'refresh_expires_at' => time()+3600]];
    }

    private function prepararLogin(array $identidad): void
    {
        Http::fake([
            '*/api/v1/auth/login' => Http::response(['accessToken' => 'jwt-ficticio', 'tokenType' => 'Bearer',
                'expiresIn' => 900, 'refreshToken' => str_repeat('a', 43), 'refreshExpiresIn' => 604800]),
            '*/api/v1/auth/me' => Http::response($identidad),
        ]);
    }

    private function iniciarSesion()
    {
        return $this->post('/login', ['email' => 'prueba@example.com', 'password' => 'ClaveDePrueba']);
    }

    public function test_login_administrativo_prioriza_panel(): void
    {
        $this->prepararLogin($this->identidad(['ADM_ESTADISTICAS'], [['codigo'=>'ADMINISTRADOR','nombre'=>'Administrador']]));
        $this->iniciarSesion()->assertRedirect(route('admin.index'))->assertSessionMissing('spring_auth.permisos');
    }

    public function test_doble_perfil_prioriza_administracion(): void
    {
        $this->prepararLogin($this->identidad(['FIN_DASHBOARD', 'ADM_ESTADISTICAS']));
        $this->iniciarSesion()->assertRedirect(route('admin.index'));
    }

    public function test_login_parcial_elige_primera_ruta_disponible(): void
    {
        $this->prepararLogin($this->identidad(['FIN_REPORTES', 'FIN_HISTORIAL']));
        $this->iniciarSesion()->assertRedirect(route('historial.index'));
    }

    public function test_login_solo_con_planes_va_a_acceso_independiente(): void
    {
        $this->prepararLogin($this->identidad(['FIN_PLANES']));
        $this->iniciarSesion()->assertRedirect(route('metas.acceso.planes'));
    }

    public function test_login_sin_permisos_va_a_cuenta(): void
    {
        $this->prepararLogin($this->identidad([]));
        $this->iniciarSesion()->assertRedirect(route('cuenta.edit'));
    }

    public function test_admin_no_puede_entrar_en_rutas_financieras_ni_enviar_mutaciones(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidad(['ADM_ESTADISTICAS']))]);
        $this->withSession($this->sesion());
        $rutas = [
            ['GET','/dashboard'], ['GET','/perfil'], ['POST','/perfil'], ['GET','/perfil/saldo-inicial'],
            ['POST','/perfil/saldo-inicial/ajustes'], ['GET','/movimientos'], ['GET','/movimientos?tab=gastos'],
            ['GET','/ingresos/create'], ['POST','/ingresos'], ['PUT','/gastos/1'], ['DELETE','/gastos/1'],
            ['GET','/metas'], ['POST','/metas'], ['GET','/metas/1/imagen'], ['POST','/metas/1/aportar'],
            ['GET','/metas/1/planes'], ['POST','/planes/1/pausa'], ['POST','/metas/1/simulacion'],
            ['GET','/notificaciones'], ['POST','/notificaciones/1/leida'], ['GET','/analisis-financiero'],
            ['GET','/historial/exportar/pdf'], ['GET','/reportes/exportar/xlsx'],
        ];
        foreach ($rutas as [$metodo,$ruta]) {
            $respuesta = $this->json($metodo,$ruta)->assertForbidden();
            $this->assertStringContainsString('no-store', $respuesta->baseResponse->headers->get('Cache-Control'));
        }
        Http::assertSentCount(count($rutas));
    }

    public function test_usuario_financiero_no_puede_entrar_en_admin(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidadFinanciera())]);
        $this->withSession($this->sesion())->get('/admin')->assertForbidden()->assertSee('Acceso no permitido');
        Http::assertSentCount(1);
    }

    public function test_sin_roles_puede_ver_cuenta_y_cerrar_sesion(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidad([])),
            '*/api/v1/cuenta/perfil' => Http::response(['userId'=>123, 'nombre'=>'Usuario de prueba', 'email'=>'prueba@example.com']),
            '*/api/v1/auth/logout' => Http::response(null,204)]);
        $this->withSession($this->sesion())->get('/cuenta')->assertOk()->assertSee('Mi cuenta')->assertSee('Cerrar sesión');
        $this->get('/dashboard')->assertForbidden();
        $this->post('/logout')->assertRedirect(route('login'))->assertSessionMissing('spring_auth.access_token');
    }

    public function test_revocacion_de_permiso_se_refleja_en_siguiente_solicitud(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::sequence()->push($this->identidad(['ADM_ESTADISTICAS']))->push($this->identidad([])),
            '*/api/v1/admin/estadisticas' => Http::response(['usuariosTotal'=>2, 'usuariosActivos'=>2, 'usuariosInactivos'=>0, 'rolesTotal'=>2, 'rolesActivos'=>2, 'rolesInactivos'=>0])]);
        $this->withSession($this->sesion())->get('/admin')->assertOk()->assertSee('Dashboard administrativo');
        $this->get('/admin')->assertForbidden()->assertSessionHas('spring_auth.user_id',123);
        Http::assertSentCount(3);
    }

    public function test_nombre_de_rol_y_permisos_en_sesion_no_autorizan(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidad([], [['codigo'=>'ADMINISTRADOR','nombre'=>'Administrador']]))]);
        $sesion = $this->sesion();
        $sesion['spring_auth']['permisos'] = ['ADM_ESTADISTICAS'];
        $this->withSession($sesion)->getJson('/admin')->assertForbidden();
        Http::assertSentCount(1);
    }

    public function test_pestana_gastos_no_autoriza_ingresos(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidad(['FIN_GASTOS','FIN_SALDO']))]);
        $this->withSession($this->sesion())->get('/gastos')->assertRedirect(route('movimientos.index',['tab'=>'gastos']));
        $this->getJson('/movimientos?tab=ingresos')->assertForbidden();
        $this->getJson('/ingresos/create')->assertForbidden();
        Http::assertSentCount(3);
    }

    public function test_sin_sesion_no_accede_a_admin_ni_a_cuenta(): void
    {
        Http::fake();
        $this->get('/admin')->assertRedirect(route('login'));
        $this->getJson('/cuenta')->assertUnauthorized();
        Http::assertNothingSent();
    }
}
