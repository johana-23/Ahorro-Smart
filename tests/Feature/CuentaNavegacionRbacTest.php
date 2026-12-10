<?php

namespace Tests\Feature;

use Illuminate\Http\Client\Request;
use Illuminate\Support\Facades\Http;
use Tests\TestCase;

final class CuentaNavegacionRbacTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url' => 'http://127.0.0.1:8080', 'session.block_store' => 'array']);
        Http::preventStrayRequests();
        $this->withSession(['spring_auth' => ['user_id' => 123, 'access_token' => 'jwt-ficticio',
            'refresh_token' => str_repeat('a',43), 'expires_at' => time()+500, 'refresh_expires_at' => time()+3600]]);
    }

    private function identidad(array $permisos): array
    {
        return array_replace($this->identidadFinanciera(), ['permisos' => $permisos,
            'roles' => $permisos ? [['codigo'=>'PERSONALIZADO','nombre'=>'Personalizado']] : []]);
    }

    private function perfil(array $cambios = []): array
    {
        return array_replace(['userId'=>123, 'nombre'=>'Usuario de prueba', 'email'=>'prueba@example.com'], $cambios);
    }

    private function preparar(array $identidad): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($identidad),
            '*/api/v1/cuenta/perfil' => Http::response($this->perfil()),
            '*/api/v1/admin/estadisticas' => Http::response(['usuariosTotal'=>2, 'usuariosActivos'=>2, 'usuariosInactivos'=>0, 'rolesTotal'=>2, 'rolesActivos'=>2, 'rolesInactivos'=>0])]);
    }

    public function test_perfil_comun_sin_roles_muestra_solo_cuenta(): void
    {
        $this->preparar($this->identidad([]));
        $this->get('/cuenta')->assertOk()->assertSee('Mi cuenta')->assertSee('No tienes roles activos asignados')
            ->assertSee('prueba@example.com')->assertSee('readonly', false)->assertSee('data-rbac-route="cuenta.edit"', false)
            ->assertDontSee('data-rbac-route="dashboard"', false)->assertDontSee('data-rbac-route="admin.index"', false)
            ->assertDontSee('class="header-notifications"', false)->assertSee('Cerrar sesión');
        Http::assertSentCount(2);
    }

    public function test_admin_ve_menu_administrativo_y_no_financiero(): void
    {
        $this->preparar($this->identidad(['ADM_ESTADISTICAS']));
        $this->get('/admin')->assertOk()->assertSee('data-rbac-route="admin.index"', false)
            ->assertSee('data-rbac-route="cuenta.edit"', false)->assertDontSee('data-rbac-route="dashboard"', false)
            ->assertDontSee('data-rbac-route="movimientos.index"', false)->assertDontSee('class="header-notifications"', false);
        Http::assertSentCount(2);
    }

    public function test_usuario_con_ambos_perfiles_puede_alternar(): void
    {
        $this->preparar($this->identidad(['ADM_ESTADISTICAS', 'FIN_DASHBOARD', 'FIN_NOTIFICACIONES']));
        $this->get('/cuenta')->assertOk()->assertSee('data-rbac-route="admin.index"', false)
            ->assertSee('data-rbac-route="dashboard"', false)->assertSee('class="header-notifications"', false)
            ->assertDontSee('data-rbac-route="metas.index"', false);
    }

    public function test_menu_financiero_completo_conserva_destinos_existentes(): void
    {
        $this->preparar($this->identidadFinanciera());
        $respuesta = $this->get('/cuenta')->assertOk()->assertDontSee('data-rbac-route="admin.index"', false);
        foreach (['dashboard','perfil.edit','movimientos.index','metas.index','analisis.index','reportes.index','historial.index','cuenta.edit'] as $ruta) {
            $respuesta->assertSee('data-rbac-route="'.$ruta.'"', false);
        }
    }

    public function test_menu_parcial_gastos_respeta_dependencias(): void
    {
        $this->preparar($this->identidad(['FIN_GASTOS','FIN_SALDO']));
        $this->get('/cuenta')->assertOk()->assertSee('data-rbac-route="gastos.index"', false)
            ->assertSee('data-rbac-route="perfil.saldo.edit"', false)->assertDontSee('data-rbac-route="movimientos.index"', false)
            ->assertDontSee('data-rbac-route="perfil.edit"', false);
    }

    public function test_menu_parcial_muestra_accesos_financieros_independientes(): void
    {
        $this->preparar($this->identidad(['FIN_PLANES', 'FIN_APORTES', 'FIN_SIMULACIONES']));
        $respuesta = $this->get('/cuenta')->assertOk()->assertDontSee('data-rbac-route="metas.index"', false);
        foreach (['planes', 'aportes', 'simulaciones'] as $modulo) {
            $respuesta->assertSee('data-rbac-route="metas.acceso.'.$modulo.'"', false);
        }
        Http::assertSentCount(2);
    }

    public function test_accesos_independientes_redirigen_solo_a_rutas_autorizadas(): void
    {
        $this->preparar($this->identidad(['FIN_PLANES', 'FIN_APORTES', 'FIN_SIMULACIONES']));
        foreach (['planes'=>'planes', 'aportes'=>'aportes', 'simulaciones'=>'simulacion'] as $modulo => $destino) {
            $ruta = '/metas/acceso/'.$modulo;
            $this->get($ruta)->assertOk()->assertSee('Identificador de la meta')->assertDontSee('Ver mis metas');
            $this->get($ruta.'?meta=7')->assertRedirect('/metas/7/'.$destino);
        }
        // Solo identidad vigente: ni catálogo de metas ni operaciones financieras.
        Http::assertSentCount(6);
        Http::assertNotSent(fn (Request $r) => !str_ends_with($r->url(), '/api/v1/auth/me'));
    }

    public function test_acceso_independiente_rechaza_identificadores_invalidos(): void
    {
        $this->preparar($this->identidad(['FIN_PLANES']));
        foreach (['0', '-1', '1.2', '2147483648', 'abc'] as $id) {
            $this->get('/metas/acceso/planes?meta='.$id)->assertStatus(400)->assertSee('identificador de meta válido');
        }
        Http::assertSentCount(5);
    }

    public function test_acceso_independiente_no_amplia_permisos(): void
    {
        $this->preparar($this->identidad(['FIN_PLANES']));
        $this->get('/metas/acceso/planes')->assertOk()->assertSee('data-rbac-route="metas.acceso.planes"', false)
            ->assertDontSee('data-rbac-route="metas.acceso.aportes"', false);
        $this->get('/metas/acceso/aportes?meta=7')->assertForbidden();
        $this->get('/metas/acceso/simulaciones')->assertForbidden();
        $this->get('/metas')->assertForbidden();
        Http::assertSentCount(4);
    }

    public function test_cuenta_explica_limitaciones_de_gestion_sin_lectura(): void
    {
        $this->preparar($this->identidad(['ADM_USUARIOS_ESTADO', 'ADM_ASIGNAR_ROLES', 'ADM_PERMISOS_GESTIONAR', 'ADM_ROLES_GESTIONAR']));
        $this->get('/cuenta')->assertOk()->assertSee('Accesos parciales')
            ->assertSee('Cambio de estado de usuarios: el formulario requiere acceso')
            ->assertSee('Gestión de roles: puedes crear roles')
            ->assertSee('Asignación de permisos: el formulario requiere acceso')
            ->assertSee('Asignación de roles: el formulario requiere acceso')
            ->assertDontSee('data-rbac-route="admin.usuarios.index"', false);
        Http::assertSentCount(2);
    }

    public function test_actualiza_solo_nombre_con_patch_y_jwt(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidad([])),
            '*/api/v1/cuenta/perfil' => Http::response($this->perfil(['nombre'=>'Nombre cambiado']))]);
        $this->patch('/cuenta', ['nombre'=>'Nombre cambiado','email'=>'otro@example.com','roles'=>['ADMINISTRADOR'], 'permisos'=>['ADM_ESTADISTICAS']])
            ->assertRedirect(route('cuenta.edit'))->assertSessionHas('status', 'Nombre actualizado correctamente.');
        Http::assertSent(fn (Request $r) => $r->method() === 'PATCH' && str_ends_with($r->url(), '/api/v1/cuenta/perfil')
            && $r->data() === ['nombre'=>'Nombre cambiado'] && $r->hasHeader('Authorization','Bearer jwt-ficticio'));
        Http::assertSentCount(2);
    }

    public function test_nombre_invalido_no_envia_mutacion(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidad([]))]);
        $this->patch('/cuenta', ['nombre'=>'abc'])->assertRedirect(route('cuenta.edit'))->assertSessionHasErrors('nombre');
        Http::assertSentCount(1);
    }

    public function test_respuesta_de_otra_cuenta_se_rechaza(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidad([])),
            '*/api/v1/cuenta/perfil' => Http::response($this->perfil(['userId'=>456, 'nombre'=>'Dato ajeno']))]);
        $this->get('/cuenta')->assertStatus(502)->assertDontSee('Dato ajeno');
    }

    public function test_401_del_perfil_invalida_sesion(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidad([])),
            '*/api/v1/cuenta/perfil' => Http::response([],401)]);
        $this->get('/cuenta')->assertRedirect(route('login'))->assertSessionMissing('spring_auth.access_token');
    }

    public function test_error_api_de_escritura_no_confirma_guardado(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidad([])),
            '*/api/v1/cuenta/perfil' => Http::response(['message'=>'Detalle interno'],503)]);
        $this->patch('/cuenta', ['nombre'=>'Nombre cambiado'])->assertStatus(503)
            ->assertSee('No fue posible confirmar la operación')->assertDontSee('Detalle interno')->assertSessionMissing('status');
    }
}
