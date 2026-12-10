<?php

namespace Tests\Feature;

use Illuminate\Http\Client\Request;
use Illuminate\Support\Facades\Http;
use Tests\TestCase;

final class AdminDashboardRbacTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url' => 'http://127.0.0.1:8080', 'session.block_store' => 'array']);
        Http::preventStrayRequests();
        $this->withSession(['spring_auth' => ['user_id' => 123, 'access_token' => 'jwt-ficticio',
            'refresh_token' => str_repeat('a',43), 'expires_at' => time()+500, 'refresh_expires_at' => time()+3600]]);
    }

    private function identidad(): array
    {
        // La autorización depende del permiso efectivo, no del nombre del rol.
        return array_replace($this->identidadFinanciera(), ['roles'=>[['codigo'=>'CONSULTOR','nombre'=>'Consultor']],
            'permisos'=>['ADM_ESTADISTICAS']]);
    }

    private function datos(): array
    {
        return ['usuariosTotal'=>12, 'usuariosActivos'=>9, 'usuariosInactivos'=>3,
            'rolesTotal'=>5, 'rolesActivos'=>4, 'rolesInactivos'=>1];
    }

    private function preparar(mixed $respuesta): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidad()),
            '*/api/v1/admin/estadisticas'=>$respuesta]);
    }

    private function verificarError(int $status, string $mensaje): void
    {
        $r = $this->get('/admin')->assertStatus($status)->assertSee($mensaje)
            ->assertDontSee('data-estadistica=', false)->assertDontSee('Detalle interno');
        $this->assertStringContainsString('no-store', $r->baseResponse->headers->get('Cache-Control'));
    }

    public function test_dashboard_muestra_seis_conteos_y_solo_datos_permitidos(): void
    {
        $this->preparar(Http::response($this->datos()+['saldo'=>'Dato financiero privado', 'email'=>'ajeno@example.com']));
        $r = $this->get('/admin')->assertOk()->assertSee('Dashboard administrativo')
            ->assertDontSee('Dato financiero privado')->assertDontSee('ajeno@example.com')
            ->assertDontSee('data-rbac-route="dashboard"', false);
        foreach ($this->datos() as $clave=>$valor) {
            $r->assertSee('data-estadistica="'.$clave.'">'.$valor.'</dd>', false);
        }
        $this->assertStringContainsString('no-store', $r->baseResponse->headers->get('Cache-Control'));
        Http::assertSent(fn (Request $r) => $r->method()==='GET'
            && str_ends_with($r->url(), '/api/v1/admin/estadisticas')
            && $r->hasHeader('Authorization','Bearer jwt-ficticio'));
        Http::assertSentCount(2);
    }

    public function test_estadisticas_en_cero_validas_no_se_confunden_con_error(): void
    {
        $this->preparar(Http::response(array_fill_keys(array_keys($this->datos()),0)));
        $r = $this->get('/admin')->assertOk();
        foreach (array_keys($this->datos()) as $clave) $r->assertSee('data-estadistica="'.$clave.'">0</dd>',false);
    }

    public function test_respuesta_incompleta_o_tipo_invalido_no_muestra_conteos(): void
    {
        $incompleta = $this->datos(); unset($incompleta['rolesTotal']);
        $this->preparar(Http::sequence()->push($incompleta)->push(array_replace($this->datos(),['usuariosTotal'=>'12']))
            ->push(array_replace($this->datos(),['rolesActivos'=>-1])));
        for ($i=0; $i<3; $i++) $this->verificarError(502,'La respuesta de estadísticas no es válida.');
    }

    public function test_totales_incoherentes_no_muestran_estadisticas(): void
    {
        $this->preparar(Http::response(array_replace($this->datos(),['usuariosInactivos'=>4])));
        $this->verificarError(502,'La respuesta de estadísticas no es válida.');
    }

    public function test_401_de_estadisticas_invalida_sesion(): void
    {
        $this->preparar(Http::response([],401));
        $r = $this->get('/admin')->assertRedirect(route('login'))->assertSessionMissing('spring_auth.access_token');
        $this->assertStringContainsString('no-store', $r->baseResponse->headers->get('Cache-Control'));
    }

    public function test_403_de_api_prevalece_sobre_identidad_previa(): void
    {
        $this->preparar(Http::response(['message'=>'Detalle interno'],403));
        $this->verificarError(403,'No tienes autorización para consultar las estadísticas.');
    }

    public function test_429_se_conserva(): void
    {
        $this->preparar(Http::response([],429));
        $this->verificarError(429,'Demasiadas solicitudes.');
    }

    public function test_503_no_inventa_estadisticas(): void
    {
        $this->preparar(Http::response([],503));
        $this->verificarError(503,'El servicio de estadísticas no está disponible.');
    }

    public function test_conexion_fallida_no_inventa_estadisticas(): void
    {
        $this->preparar(Http::failedConnection());
        $this->verificarError(503,'El servicio de estadísticas no está disponible.');
    }

    public function test_error_inesperado_no_expone_detalles_internos(): void
    {
        $this->preparar(Http::response(['message'=>'Detalle interno'],500));
        $this->verificarError(502,'No fue posible consultar las estadísticas.');
    }
}
