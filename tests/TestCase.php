<?php

namespace Tests;

use Illuminate\Foundation\Testing\TestCase as BaseTestCase;

abstract class TestCase extends BaseTestCase
{
    /** Identidad financiera sintética según el contrato RBAC de Spring Boot. */
    protected function identidadFinanciera(int $id = 123): array
    {
        return [
            'userId' => $id, 'nombre' => 'Usuario de prueba', 'email' => 'prueba@example.com',
            'activo' => true, 'roles' => [['codigo' => 'USUARIO', 'nombre' => 'Usuario']],
            'permisos' => ['FIN_DASHBOARD', 'FIN_PERFIL', 'FIN_SALDO', 'FIN_INGRESOS', 'FIN_GASTOS',
                'FIN_METAS', 'FIN_PLANES', 'FIN_APORTES', 'FIN_SIMULACIONES', 'FIN_NOTIFICACIONES',
                'FIN_ANALISIS', 'FIN_HISTORIAL', 'FIN_REPORTES'],
        ];
    }
}
