<?php

namespace Tests\Feature;

use App\Services\Api\SpringBootApiClient;
use Illuminate\Support\Facades\Http;
use RuntimeException;
use Tests\TestCase;

final class SeguridadClienteApiTest extends TestCase
{
    public function test_origenes_invalidos_y_rutas_invalidas_no_envian_credenciales(): void
    {
        Http::preventStrayRequests();
        Http::fake();
        $client = app(SpringBootApiClient::class);
        foreach ([
            'http://example.test', 'https://usuario:clave@example.test',
            'https://example.test/api', 'https://example.test?x=1',
            'https://example.test#fragmento', 'file:///tmp/test',
        ] as $url) {
            config(['services.smart_ahorro_api.url' => $url]);
            try {
                $client->get('/api/v1/auth/me', 'token-ficticio');
                $this->fail('Origen inválido aceptado.');
            } catch (RuntimeException $e) {
                $this->assertStringContainsString('SMART_AHORRO_API_URL', $e->getMessage());
            }
        }
        config(['services.smart_ahorro_api.url' => 'http://127.0.0.1:8080']);
        foreach (['/api/v1/../auth/me', '/api/v1/a%2fb', '/api/v1/auth/me?x=1', '/api/v1/auth/me#x', '/api/v1//auth/me'] as $path) {
            try {
                $client->get($path, 'token-ficticio');
                $this->fail('Ruta inválida aceptada.');
            } catch (RuntimeException $e) {
                $this->assertSame('Ruta API no permitida.', $e->getMessage());
            }
        }
        Http::assertNothingSent();
    }

    public function test_origenes_permitidos_conservan_el_contrato(): void
    {
        Http::preventStrayRequests();
        Http::fake(['*/api/v1/auth/me' => Http::response(['userId' => 123])]);
        $client = app(SpringBootApiClient::class);
        foreach (['http://127.0.0.1:8080', 'http://localhost:8080', 'http://[::1]:8080', 'https://api.example.test'] as $url) {
            config(['services.smart_ahorro_api.url' => $url]);
            $this->assertSame(200, $client->get('/api/v1/auth/me', 'token-ficticio')->status());
            Http::assertSent(fn ($request) => $request->url() === $url.'/api/v1/auth/me'
                && $request->hasHeader('Authorization', 'Bearer token-ficticio'));
        }
        Http::assertSentCount(4);
    }
}
