<?php

namespace App\Services\Api;

use Illuminate\Http\Client\ConnectionException;
use Illuminate\Http\Client\Response;
use Illuminate\Support\Facades\Http;
use RuntimeException;

final class SpringBootApiClient
{
    private function baseUrl(): string
    {
        $url = rtrim(
            (string) config('services.smart_ahorro_api.url', ''),
            '/'
        );

        $parts = parse_url($url);
        $scheme = is_array($parts) ? strtolower($parts['scheme'] ?? '') : '';
        $host = is_array($parts) ? strtolower($parts['host'] ?? '') : '';
        // El HTTP sin TLS se admite únicamente para la API local de desarrollo.
        // La URL base debe ser un origen, no una URL con credenciales o rutas.
        if (!is_array($parts) || filter_var($url, FILTER_VALIDATE_URL) === false
            || $host === '' || !in_array($scheme, ['http', 'https'], true)
            || isset($parts['user']) || isset($parts['pass'])
            || isset($parts['query']) || isset($parts['fragment'])
            || ($parts['path'] ?? '') !== ''
            || ($scheme === 'http' && !in_array($host, ['localhost', '127.0.0.1', '[::1]'], true))) {
            throw new RuntimeException('SMART_AHORRO_API_URL debe ser un origen HTTPS o HTTP local válido.');
        }

        return $url;
    }

    public function post(
        string $path,
        array $payload,
        ?string $token = null
    ): Response {
        return $this->send('post', $path, $payload, $token);
    }

    public function get(
        string $path,
        ?string $token = null,
        array $query = []
    ): Response {
        return $this->send('get', $path, $query, $token);
    }

    public function put(string $path, array $payload, ?string $token = null): Response
    {
        return $this->send('put', $path, $payload, $token);
    }

    public function patch(string $path, array $payload, ?string $token = null): Response
    {
        return $this->send('patch', $path, $payload, $token);
    }

    public function delete(string $path, ?string $token = null): Response
    {
        return $this->send('delete', $path, [], $token);
    }

    public function subirImagen(string $path, \Illuminate\Http\UploadedFile $archivo, string $token): Response
    {
        $flujo = fopen($archivo->getRealPath(), 'rb');
        if ($flujo === false) {
            throw new RuntimeException('No fue posible leer la imagen.');
        }

        try {
            return $this->request($path, $token)->acceptJson()
                ->attach('imagen', $flujo, $archivo->getClientOriginalName())
                ->post($this->baseUrl() . $path);
        } catch (ConnectionException $e) {
            throw new RuntimeException('No fue posible conectar con la API de Spring Boot.', 0, $e);
        } finally {
            if (is_resource($flujo)) {
                fclose($flujo);
            }
        }
    }

    public function obtenerImagen(string $path, string $token): Response
    {
        try {
            return $this->request($path, $token)
                ->accept('image/jpeg, image/png, image/webp, application/json')
                ->get($this->baseUrl() . $path);
        } catch (ConnectionException $e) {
            throw new RuntimeException('No fue posible conectar con la API de Spring Boot.', 0, $e);
        }
    }

    private function request(string $path, ?string $token): \Illuminate\Http\Client\PendingRequest
    {
        if (!preg_match('~\A/api/v1/[A-Za-z0-9_-]+(?:/[A-Za-z0-9_-]+)*\z~D', $path)) {
            throw new RuntimeException('Ruta API no permitida.');
        }

        $request = Http::timeout(15)->connectTimeout(3)->withOptions(['allow_redirects' => false]);
        return $token !== null ? $request->withToken($token) : $request;
    }

    private function send(string $method, string $path, array $payload, ?string $token): Response
    {
        try {
            return $this->request($path, $token)->acceptJson()->asJson()->{$method}(
                $this->baseUrl() . $path, $payload
            );
        } catch (ConnectionException $e) {
            throw new RuntimeException('No fue posible conectar con la API de Spring Boot.', 0, $e);
        }
    }
}
