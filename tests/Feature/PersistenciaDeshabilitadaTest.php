<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Auth;
use Illuminate\Support\Facades\Password;
use InvalidArgumentException;
use Tests\TestCase;

final class PersistenciaDeshabilitadaTest extends TestCase
{
    public function test_la_configuracion_web_no_ofrece_conexiones_sql(): void
    {
        $this->assertSame('disabled', config('database.default'));
        $this->assertSame([], config('database.connections'));
        $this->assertSame([], config('database.redis'));
        $this->assertSame('sync', config('queue.default'));
        $this->assertSame(['sync'], array_keys(config('queue.connections')));
        $this->assertSame('null', config('queue.failed.driver'));
        $this->assertEqualsCanonicalizing(['file', 'array'], array_keys(config('cache.stores')));
        $this->assertSame('array', config('cache.default'));
        $this->assertSame('array', config('session.driver'));
        $this->assertSame('array', config('session.block_store'));
        $this->assertSame('file', config('app.maintenance.driver'));
    }

    public function test_las_conexiones_sql_se_rechazan_antes_de_abrir_pdo(): void
    {
        foreach ([null, 'mysql', 'mariadb', 'sqlite', 'pgsql', 'sqlsrv'] as $name) {
            try {
                DB::connection($name);
                $this->fail('Laravel no debe resolver conexiones SQL.');
            } catch (InvalidArgumentException $exception) {
                $this->assertStringContainsString('not configured', $exception->getMessage());
            }
        }
        $this->assertSame([], DB::getConnections());
    }
    public function test_autenticacion_nativa_no_resuelve_usuarios_ni_broker_sql(): void
    {
        $this->assertSame([], config('auth.providers'));
        $this->assertSame([], config('auth.passwords'));
        $this->assertSame(['web' => ['driver' => 'presentation-only']], config('auth.guards'));
        $this->assertNull(Auth::user());
        $this->assertFalse(Auth::check());
        $this->assertTrue(config('session.encrypt'));
        $this->assertTrue(config('session.http_only'));
        try {
            Password::broker();
            $this->fail('El broker local no debe estar disponible.');
        } catch (InvalidArgumentException $exception) {
            $this->assertStringContainsString('not defined', $exception->getMessage());
        }
        $this->assertSame([], DB::getConnections());
    }
}
