<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class AparienciaIntegrationTest extends TestCase
{
    public function test_paginas_publicas_comparten_selector_e_inicializacion(): void
    {
        Http::preventStrayRequests();
        foreach (['/', '/login', '/register', '/forgot-password', '/reset-password/'.str_repeat('a', 43).'?email=prueba@example.com'] as $ruta) {
            $this->get($ruta)->assertOk()
                ->assertSee('data-theme-toggle', false)
                ->assertSee('smart-ahorro-theme', false)
                ->assertSee('js/theme-and-currency.js', false)
                ->assertSee('css/theme.css', false);
        }
        Http::assertNothingSent();
    }

    public function test_sesion_verificada_conserva_selector_y_cierre_de_sesion(): void
    {
        config(['services.smart_ahorro_api.url' => 'http://127.0.0.1:8080', 'session.block_store' => 'array']);
        Http::preventStrayRequests();
        Http::fake(['*/api/v1/auth/me' => Http::response($this->identidadFinanciera())]);
        $this->withSession(['spring_auth' => ['user_id' => 123, 'access_token' => 'access-prueba',
            'refresh_token' => str_repeat('a', 43), 'expires_at' => time()+500, 'refresh_expires_at' => time()+3600]])
            ->get('/auth/session')->assertOk()->assertSee('data-theme-toggle', false)
            ->assertSee('Ir al dashboard')->assertSee('Cerrar sesión');
    }

    public function test_layout_incluye_navegacion_accesible_y_tema_compartido(): void
    {
        Http::preventStrayRequests();
        $this->view('layouts.app', ['nombreUsuario' => 'Usuario de prueba'])
            ->assertSee('data-theme-toggle', false)
            ->assertSee('aria-controls="menu-principal"', false)
            ->assertSee('id="menu-principal"', false)
            ->assertSee('id="contenido-principal"', false)
            ->assertSee('Saltar al contenido')
            ->assertSee('Usuario de prueba');
        Http::assertNothingSent();
    }
    public function test_componentes_compartidos_exponen_roles_y_conservan_contenido(): void
    {
        $html = \Illuminate\Support\Facades\Blade::render(<<<'BLADE'
            <x-card titulo="Resumen" class="ejemplo">
                <x-slot:acciones><a href="/">Volver</a></x-slot:acciones>
                <x-alerta tipo="error">Error de prueba</x-alerta>
                <x-alerta tipo="exito">Guardado</x-alerta>
                <x-badge tipo="cancelada">Cancelada</x-badge>
                <x-progress-bar :porcentaje="130" etiqueta="Meta de prueba" />
            </x-card>
            BLADE);
        foreach (['tarjeta ejemplo', 'tarjeta-encabezado', 'Resumen', 'Volver',
            'role="alert"', 'role="status"', 'badge-cancelada', 'Cancelada',
            'role="progressbar"', 'aria-label="Meta de prueba"', 'aria-valuenow="100"'] as $texto) {
            $this->assertStringContainsString($texto, $html);
        }
    }

    public function test_progreso_acota_valor_visual_y_etiquetas_desconocidas_son_neutras(): void
    {
        $html = \Illuminate\Support\Facades\Blade::render('<x-progress-bar :porcentaje="-5" /><x-badge tipo="desconocido">Estado</x-badge>');
        $this->assertStringContainsString('aria-valuenow="0"', $html);
        $this->assertStringContainsString('badge-neutro', $html);
    }
    public function test_autenticacion_tiene_controles_nativos_para_contrasenas(): void
    {
        Http::preventStrayRequests();
        foreach (['/login', '/register', '/reset-password/'.str_repeat('a', 43).'?email=prueba@example.com'] as $ruta) {
            $this->get($ruta)->assertOk()
                ->assertSee('data-password-toggle', false)
                ->assertSee('aria-controls="password"', false)
                ->assertSee('type="button"', false)
                ->assertSee('aria-pressed="false"', false);
        }
        Http::assertNothingSent();
    }

    public function test_paginacion_de_movimientos_conserva_la_pestana_y_las_paginas(): void
    {
        $paginador = new \Illuminate\Pagination\LengthAwarePaginator([], 30, 10, 2,
            ['path' => route('movimientos.index'), 'query' => ['tab' => 'gastos']]);
        $this->view('partials.paginacion-movimientos', compact('paginador'))
            ->assertSee('Página 2 de 3')->assertSee('Anterior')->assertSee('Siguiente')
            ->assertSee('tab=gastos&amp;page=1', false)->assertSee('tab=gastos&amp;page=3', false);
    }
    public function test_paginacion_de_metas_tiene_etiqueta_propia(): void
    {
        $paginador = new \Illuminate\Pagination\LengthAwarePaginator([], 30, 10, 2,
            ['path' => route('metas.index')]);
        $this->view('partials.paginacion-movimientos', ['paginador' => $paginador,
            'etiquetaPaginacion' => 'Paginación de metas'])
            ->assertSee('aria-label="Paginación de metas"', false)
            ->assertSee('Página 2 de 3')->assertSee('Anterior')->assertSee('Siguiente');
    }
    public function test_errores_generales_conservan_estado_http_y_tema_sin_consultar_api(): void
    {
        config(['app.debug' => false]);
        Http::preventStrayRequests();
        \Illuminate\Support\Facades\Route::get('/__prueba-apariencia-error/{codigo}', function (string $codigo) {
            abort((int) $codigo, 'DETALLE_INTERNO_NO_VISIBLE');
        });
        foreach ([400, 401, 402, 403, 404, 405, 419, 429, 500, 502, 503] as $codigo) {
            $this->get('/__prueba-apariencia-error/'.$codigo)->assertStatus($codigo)
                ->assertSee('data-theme-toggle', false)
                ->assertSee('smart-ahorro-theme', false)
                ->assertSee('css/theme.css', false)
                ->assertSee('js/theme-and-currency.js', false)
                ->assertSee('Error '.$codigo)
                ->assertDontSee('DETALLE_INTERNO_NO_VISIBLE');
        }
        $this->get('/__pagina-smart-ahorro-inexistente')->assertNotFound()
            ->assertSee('Página no encontrada')->assertSee('data-theme-toggle', false);
        $this->getJson('/__prueba-apariencia-error/403')->assertForbidden()->assertJsonStructure(['message']);
        Http::assertNothingSent();
    }
}
