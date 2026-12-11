<?php
namespace App\Services\Api;

use RuntimeException;

final class AuthApiService
{
    public function __construct(private readonly SpringBootApiClient $client) {}

    public function login(string $email, string $password): array
    {
        $response = $this->client->post('/api/v1/auth/login', [
            'email' => $email, 'password' => $password,
        ]);
        return $this->parseTokens($response);
    }

    public function refresh(string $refreshToken): array
    {
        return $this->parseTokens($this->client->post('/api/v1/auth/refresh', [
            'refreshToken' => $refreshToken,
        ]));
    }

    private function parseTokens(\Illuminate\Http\Client\Response $response): array
    {
        $this->checkRateLimit($response);
        if ($response->status() === 401) {
            throw new InvalidApiCredentialsException();
        }
        if ($response->status() !== 200) {
            throw new RuntimeException('La autenticacion no esta disponible');
        }
        $data = $response->json();
        if (!is_array($data) || !is_string($data['accessToken'] ?? null)
            || trim($data['accessToken']) === ''
            || ($data['tokenType'] ?? null) !== 'Bearer'
            || ($data['expiresIn'] ?? null) !== 900
            || !is_string($data['refreshToken'] ?? null)
            || !preg_match('/\A[A-Za-z0-9_-]{43}\z/', $data['refreshToken'])
            || !is_int($data['refreshExpiresIn'] ?? null)
            || $data['refreshExpiresIn'] <= 0 || $data['refreshExpiresIn'] > 604800) {
            throw new RuntimeException('Respuesta de autenticacion invalida');
        }
        return $data;
    }

    private function checkRateLimit(\Illuminate\Http\Client\Response $response): void
    {
        if ($response->status() === 429) {
            throw new ApiRateLimitException();
        }
    }

    /** Identidad vigente de Spring Boot; null cuando la sesión no es válida. */
    public function me(string $token): ?array
    {
        $response = $this->client->get('/api/v1/auth/me', $token);
        $this->checkRateLimit($response);
        if ($response->status() === 401) {
            return null;
        }
        if ($response->status() !== 200) {
            throw new RuntimeException('No fue posible validar la sesion');
        }
        $data = $response->json();
        if (!is_array($data) || !is_int($data['userId'] ?? null) || $data['userId'] <= 0
            || !is_bool($data['activo'] ?? null)) {
            throw new RuntimeException('Respuesta de identidad invalida');
        }
        if (!$data['activo']) {
            return null;
        }
        if (!is_string($data['nombre'] ?? null) || trim($data['nombre']) === ''
            || !is_string($data['email'] ?? null) || trim($data['email']) === ''
            || !is_array($data['roles'] ?? null) || !array_is_list($data['roles'])
            || !is_array($data['permisos'] ?? null) || !array_is_list($data['permisos'])) {
            throw new RuntimeException('Respuesta de identidad invalida');
        }
        $roles = [];
        foreach ($data['roles'] as $rol) {
            if (!is_array($rol) || !is_string($rol['codigo'] ?? null)
                || !preg_match('/\A[A-Z][A-Z0-9_]{0,49}\z/', $rol['codigo'])
                || !is_string($rol['nombre'] ?? null) || trim($rol['nombre']) === ''
                || isset($roles[$rol['codigo']])) {
                throw new RuntimeException('Respuesta de roles invalida');
            }
            $roles[$rol['codigo']] = ['codigo' => $rol['codigo'], 'nombre' => $rol['nombre']];
        }
        $permisos = [];
        foreach ($data['permisos'] as $permiso) {
            if (!is_string($permiso) || !preg_match('/\A[A-Z][A-Z0-9_]{0,79}\z/', $permiso)
                || isset($permisos[$permiso])) {
                throw new RuntimeException('Respuesta de permisos invalida');
            }
            $permisos[$permiso] = true;
        }
        return [
            'userId' => $data['userId'], 'nombre' => $data['nombre'], 'email' => $data['email'],
            'activo' => true, 'roles' => array_values($roles), 'permisos' => array_keys($permisos),
        ];
    }

    public function register(string $name, string $email, string $password): array
    {
        $response = $this->client->post('/api/v1/auth/register', [
            'name' => $name, 'email' => $email, 'password' => $password,
        ]);
        $this->checkRateLimit($response);
        if ($response->status() === 409) {
            throw new DuplicateApiEmailException();
        }
        if ($response->status() !== 201) {
            throw new RuntimeException('No fue posible registrar el usuario');
        }
        $data = $response->json();
        if (!is_array($data) || !is_int($data['userId'] ?? null) || $data['userId'] <= 0) {
            throw new RuntimeException('Respuesta de registro invalida');
        }
        return $data;
    }

    /** Revoca toda la familia aunque el JWT haya expirado. */
    public function logout(string $refreshToken): void
    {
        $response = $this->client->post('/api/v1/auth/logout', ['refreshToken' => $refreshToken]);
        $this->checkRateLimit($response);
        if ($response->status() !== 204) {
            throw new RuntimeException('No fue posible cerrar la sesion en la API');
        }
    }

    public function forgotPassword(string $email): void
    {
        $response = $this->client->post('/api/v1/auth/forgot-password', ['email' => $email]);
        $this->checkRateLimit($response);
        if ($response->status() !== 202) {
            throw new RuntimeException('No fue posible solicitar la recuperacion');
        }
    }

    public function resetPassword(string $email, string $token, string $password): void
    {
        $response = $this->client->post('/api/v1/auth/reset-password', [
            'email' => $email, 'token' => $token, 'password' => $password,
        ]);
        $this->checkRateLimit($response);
        if ($response->status() === 400) {
            throw new InvalidResetTokenException();
        }
        if ($response->status() !== 204) {
            throw new RuntimeException('No fue posible restablecer la contrasena');
        }
    }
}
