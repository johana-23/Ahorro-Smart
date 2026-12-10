<?php

namespace Tests\Feature;

use App\Services\Api\AuthApiService;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Http;
use Illuminate\Support\Facades\Route;
use Tests\TestCase;

final class IdentidadRbacTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url' => 'http://127.0.0.1:8080', 'session.block_store' => 'array']);
        Http::preventStrayRequests();
        Route::middleware(['web', 'spring.auth'])->get('/__prueba_identidad_rbac',
            fn (Request $request) => response()->json($request->attributes->get('spring_identity')));
    }

    private function sesion(): array
    {
        return ['spring_auth' => ['user_id' => 123, 'access_token' => 'jwt-ficticio',
            'refresh_token' => str_repeat('a', 43), 'expires_at' => time()+500,
            'refresh_expires_at' => time()+3600]];
    }

    public function test_conserva_identidad_y_permisos_administrativos_sin_secretos(): void
    {
        $datos = array_replace($this->identidadFinanciera(), [
            'roles' => [['codigo' => 'ADMINISTRADOR', 'nombre' => 'Administrador']],
            'permisos' => ['ADM_ESTADISTICAS'], 'password' => 'no-exponer',
        ]);
        Http::fake(['*/api/v1/auth/me' => Http::response($datos)]);
        unset($datos['password']);
        $this->assertSame($datos, app(AuthApiService::class)->me('jwt-ficticio'));
    }

    public function test_cuenta_sin_roles_activos_conserva_identidad(): void
    {
        $datos = array_replace($this->identidadFinanciera(), ['roles' => [], 'permisos' => []]);
        Http::fake(['*/api/v1/auth/me' => Http::response($datos)]);
        $this->withSession($this->sesion())->getJson('/__prueba_identidad_rbac')->assertOk()
            ->assertExactJson($datos);
    }

    public function test_identidad_se_revalida_y_no_se_guarda_en_sesion(): void
    {
        $datos = $this->identidadFinanciera();
        $actualizada = array_replace($datos, ['permisos' => ['FIN_PERFIL']]);
        Http::fake(['*/api/v1/auth/me' => Http::sequence()->push($datos)->push($actualizada)]);
        $this->withSession($this->sesion())->getJson('/__prueba_identidad_rbac')->assertOk()
            ->assertExactJson($datos)->assertSessionMissing('spring_auth.permisos');
        $this->getJson('/__prueba_identidad_rbac')->assertOk()->assertExactJson($actualizada)
            ->assertSessionMissing('spring_auth.roles');
        Http::assertSentCount(2);
    }

    public function test_identidad_antigua_incompleta_falla_cerrada(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response(['userId' => 123])]);
        $this->withSession($this->sesion())->getJson('/__prueba_identidad_rbac')->assertStatus(503);
    }

    public function test_permisos_invalidos_fallan_cerrados(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response(array_replace($this->identidadFinanciera(),
            ['permisos' => ['FIN_DASHBOARD', ['ADM_ESTADISTICAS']]]))]);
        $this->withSession($this->sesion())->getJson('/__prueba_identidad_rbac')->assertStatus(503);
    }

    public function test_cuenta_inactiva_invalida_sesion(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response(array_replace($this->identidadFinanciera(), ['activo' => false]))]);
        $this->withSession($this->sesion())->getJson('/__prueba_identidad_rbac')->assertUnauthorized()
            ->assertSessionMissing('spring_auth.access_token');
    }

    public function test_identidad_ajena_invalida_sesion(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidadFinanciera(999))]);
        $this->withSession($this->sesion())->getJson('/__prueba_identidad_rbac')->assertUnauthorized()
            ->assertSessionMissing('spring_auth.access_token');
    }

    public function test_limite_de_solicitudes_se_conserva(): void
    {
        Http::fake(['*/api/v1/auth/me' => Http::response([], 429)]);
        $this->withSession($this->sesion())->getJson('/__prueba_identidad_rbac')->assertStatus(429);
    }
}
