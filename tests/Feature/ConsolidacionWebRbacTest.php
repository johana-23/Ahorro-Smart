<?php

namespace Tests\Feature;

use App\Http\Middleware\BlockLegacyModules;
use App\Support\NavegacionRbac;
use Illuminate\Support\Facades\Route;
use Tests\TestCase;

final class ConsolidacionWebRbacTest extends TestCase
{
    /** Inventario explícito de las rutas web implementadas hasta ROL-08-T02B2. */
    private function politica(): array
    {
        $grupos = [
            '' => ['auth.session', 'cuenta.edit', 'cuenta.update'],
            'ADM_ESTADISTICAS' => ['admin.index'],
            'ADM_USUARIOS_LEER' => ['admin.usuarios.index', 'admin.usuarios.show'],
            'ADM_USUARIOS_ESTADO' => ['admin.usuarios.estado'],
            'ADM_ROLES_LEER' => ['admin.roles.index', 'admin.roles.show'],
            'ADM_ROLES_GESTIONAR' => ['admin.roles.create', 'admin.roles.store', 'admin.roles.update'],
            'ADM_PERMISOS_LEER' => ['admin.permisos.index'],
            'ADM_ROLES_LEER,ADM_PERMISOS_LEER,ADM_PERMISOS_GESTIONAR' => ['admin.roles.permisos.edit'],
            'ADM_PERMISOS_GESTIONAR' => ['admin.roles.permisos.update'],
            'ADM_USUARIOS_LEER,ADM_ROLES_LEER,ADM_ASIGNAR_ROLES' => ['admin.usuarios.roles.edit'],
            'ADM_ASIGNAR_ROLES' => ['admin.usuarios.roles.update'],
            'ADM_CATEGORIAS' => ['admin.categorias.index', 'admin.categorias.store', 'admin.categorias.update'],
            'ADM_AUDITORIA' => ['admin.auditoria.index'],
            'FIN_DASHBOARD' => ['dashboard'],
            'FIN_PERFIL' => ['perfil.edit', 'perfil.update'],
            'FIN_SALDO' => ['perfil.saldo.edit', 'perfil.saldo.registrar', 'perfil.saldo.ajustar'],
            'MOVIMIENTO_TAB' => ['movimientos.index'],
            'FIN_INGRESOS' => ['ingresos.index', 'ingresos.create', 'ingresos.store', 'ingresos.edit', 'ingresos.update', 'ingresos.destroy'],
            'FIN_GASTOS' => ['gastos.index', 'gastos.create', 'gastos.store', 'gastos.edit', 'gastos.update', 'gastos.destroy'],
            'FIN_METAS' => ['metas.index', 'metas.create', 'metas.store', 'metas.show', 'metas.edit', 'metas.update', 'metas.imagen', 'metas.imagen.guardar'],
            'FIN_APORTES' => ['metas.acceso.aportes', 'metas.aportes.index', 'metas.aportar', 'metas.cancelar', 'metas.aportes.devolver', 'metas.aportes.ajustar', 'metas.aportes.revertir', 'metas.aportes.compensar', 'metas.aportes.reintentar'],
            'FIN_PLANES' => ['metas.acceso.planes', 'metas.planes.index', 'metas.planes.propuesta', 'metas.planes.confirmar', 'planes.detalle', 'planes.pausa', 'planes.finalizacion'],
            'FIN_SIMULACIONES' => ['metas.acceso.simulaciones', 'metas.simulacion.index', 'metas.simulacion.comparar'],
            'FIN_NOTIFICACIONES' => ['notificaciones.index', 'notificaciones.leida', 'notificaciones.preferencias'],
            'FIN_ANALISIS' => ['analisis.index'],
            'FIN_HISTORIAL' => ['historial.index', 'historial.exportar'],
            'FIN_REPORTES' => ['reportes.index', 'reportes.exportar'],
        ];
        $politica = [];
        foreach ($grupos as $permisos => $rutas) {
            foreach ($rutas as $ruta) $politica[$ruta] = $permisos;
        }
        return $politica;
    }

    public function test_inventario_de_rutas_protegidas_con_permisos_exactos(): void
    {
        $politica = $this->politica();
        $vistas = [];
        foreach (Route::getRoutes() as $ruta) {
            // Detectar rutas nuevas incluso si se olvidó añadirles spring.auth.
            $segmento = explode('/', $ruta->uri())[0];
            $protegida = in_array($segmento, ['admin', 'auth', 'cuenta', 'dashboard', 'perfil', 'movimientos',
                'ingresos', 'gastos', 'metas', 'planes', 'notificaciones', 'analisis-financiero', 'historial', 'reportes'], true);
            $middleware = $ruta->gatherMiddleware();
            if ($ruta->getName() === 'metas.destroy') {
                $this->assertContains(BlockLegacyModules::class, $middleware);
                $this->assertSame(['DELETE'], $ruta->methods());
                continue;
            }
            if (!$protegida && !in_array('spring.auth', $middleware, true)) continue;
            $nombre = $ruta->getName();
            $this->assertNotNull($nombre);
            $this->assertArrayHasKey($nombre, $politica, 'Ruta no inventariada: '.$nombre);
            $this->assertNotContains($nombre, $vistas, 'Ruta duplicada: '.$nombre);
            $vistas[] = $nombre;
            $this->assertContains('spring.auth', $middleware, $nombre);
            $permisos = array_values(array_filter($middleware, static fn ($m) => is_string($m) && str_starts_with($m, 'spring.permiso:')));
            $this->assertSame($politica[$nombre] === '' ? [] : ['spring.permiso:'.$politica[$nombre]], $permisos, $nombre);
        }
        $this->assertEqualsCanonicalizing(array_keys($politica), $vistas);
    }

    public function test_destinos_y_menu_coherentes_para_permisos_individuales_y_combinados(): void
    {
        $politica = $this->politica();
        $catalogo = array_values(array_filter(array_unique(explode(',', implode(',', $politica))),
            static fn ($p) => $p !== '' && $p !== 'MOVIMIENTO_TAB'));
        $this->assertCount(23, $catalogo);
        $admin = array_values(array_filter($catalogo, static fn ($p) => str_starts_with($p, 'ADM_')));
        $fin = array_values(array_filter($catalogo, static fn ($p) => str_starts_with($p, 'FIN_')));
        $this->assertCount(10, $admin);
        $this->assertCount(13, $fin);
        $escenarios = [[], $admin, $fin, $catalogo];
        foreach ($catalogo as $p) $escenarios[] = [$p];
        foreach ($escenarios as $permisos) {
            $identidad = ['activo' => true, 'permisos' => $permisos];
            $destino = NavegacionRbac::inicio($identidad);
            $rutas = array_column(NavegacionRbac::menu($identidad), 'ruta');
            $this->assertContains('cuenta.edit', $rutas);
            $this->assertCount(count(array_unique($rutas)), $rutas);
            foreach (array_unique([$destino, ...$rutas]) as $nombre) {
                $this->assertArrayHasKey($nombre, $politica);
                $ruta = Route::getRoutes()->getByName($nombre);
                $this->assertNotNull($ruta);
                $this->assertContains('GET', $ruta->methods());
                $requeridos = $politica[$nombre];
                if ($requeridos === 'MOVIMIENTO_TAB') {
                    $requeridos = NavegacionRbac::pestanaMovimientos($identidad, null) === 'gastos' ? 'FIN_GASTOS' : 'FIN_INGRESOS';
                }
                foreach ($requeridos === '' ? [] : explode(',', $requeridos) as $requerido) {
                    $this->assertContains($requerido, $permisos, 'Destino no autorizado: '.$nombre);
                }
            }
        }
        $this->assertSame('admin.index', NavegacionRbac::inicio(['activo'=>true, 'permisos'=>$catalogo]));
        $this->assertSame('dashboard', NavegacionRbac::inicio(['activo'=>true, 'permisos'=>$fin]));
        $this->assertSame('cuenta.edit', NavegacionRbac::inicio(['activo'=>true, 'permisos'=>[]]));
        $this->assertSame([], NavegacionRbac::menu(['activo'=>false, 'permisos'=>$catalogo]));
        $this->assertSame([], NavegacionRbac::menu(null));
    }

    public function test_laravel_no_reactiva_persistencia_ni_autenticacion_locales(): void
    {
        $this->assertSame('disabled', config('database.default'));
        $this->assertSame([], config('database.connections'));
        $this->assertSame([], config('database.redis'));
        $this->assertSame(['web' => ['driver' => 'presentation-only']], config('auth.guards'));
        $this->assertSame([], config('auth.providers'));
        $this->assertSame([], config('auth.passwords'));
        $this->assertSame('array', config('session.driver'));
        $this->assertTrue(config('session.encrypt'));
        $this->assertTrue(config('session.http_only'));
        $this->assertSame([], array_diff(array_keys(config('cache.stores')), ['array', 'file']));
        $this->assertSame([], array_diff(array_keys(config('queue.connections')), ['sync']));
    }
}
