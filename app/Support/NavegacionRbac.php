<?php

namespace App\Support;

final class NavegacionRbac
{
    public static function permite(mixed $identidad, string ...$permisos): bool
    {
        if (!is_array($identidad) || ($identidad['activo'] ?? null) !== true
            || !is_array($identidad['permisos'] ?? null)) {
            return false;
        }
        foreach ($permisos as $permiso) {
            if (!in_array($permiso, $identidad['permisos'], true)) return false;
        }
        return true;
    }

    public static function pestanaMovimientos(mixed $identidad, mixed $tab): string
    {
        if ($tab === 'gastos') return 'gastos';
        if ($tab === null && !self::permite($identidad, 'FIN_INGRESOS')
            && self::permite($identidad, 'FIN_GASTOS')) return 'gastos';
        return 'ingresos';
    }

    /** Opciones visibles; las rutas combinadas exigen los mismos permisos que su middleware. */
    public static function menu(mixed $identidad): array
    {
        if (!self::permite($identidad)) return [];
        $opciones = [];
        $agregar = static function (string $ruta, string $texto, string $icono, array $patrones, array $permisos) use (&$opciones, $identidad): void {
            if (self::permite($identidad, ...$permisos)) {
                $opciones[] = compact('ruta', 'texto', 'icono', 'patrones');
            }
        };
        $agregar('admin.index', 'Administración', 'fa-solid fa-shield-halved', ['admin.index'], ['ADM_ESTADISTICAS']);
        $agregar('admin.usuarios.index', 'Usuarios', 'fa-solid fa-users', ['admin.usuarios.*'], ['ADM_USUARIOS_LEER']);
        $agregar('admin.roles.index', 'Roles', 'fa-solid fa-user-shield', ['admin.roles.*'], ['ADM_ROLES_LEER']);
        if (!self::permite($identidad, 'ADM_ROLES_LEER')) {
            $agregar('admin.roles.create', 'Crear rol', 'fa-solid fa-user-shield', ['admin.roles.*'], ['ADM_ROLES_GESTIONAR']);
        }
        $agregar('admin.permisos.index', 'Permisos', 'fa-solid fa-key', ['admin.permisos.*'], ['ADM_PERMISOS_LEER']);
        $agregar('admin.categorias.index', 'Categorías', 'fa-solid fa-tags', ['admin.categorias.*'], ['ADM_CATEGORIAS']);
        $agregar('admin.auditoria.index', 'Auditoría', 'fa-solid fa-clipboard-list', ['admin.auditoria.*'], ['ADM_AUDITORIA']);
        $agregar('dashboard', 'Dashboard', 'fa-solid fa-house', ['dashboard'], ['FIN_DASHBOARD']);
        $agregar('perfil.edit', 'Mi Perfil', 'fa-regular fa-user', ['perfil.edit', 'perfil.update'], ['FIN_PERFIL']);
        // Mantener el menú financiero habitual cuando están disponibles ambos módulos.
        if (self::permite($identidad, 'FIN_INGRESOS')) {
            $agregar('movimientos.index', 'Movimientos', 'fa-solid fa-right-left', ['movimientos.*', 'ingresos.*', 'gastos.*'], ['FIN_INGRESOS']);
        } elseif (self::permite($identidad, 'FIN_GASTOS')) {
            $agregar('gastos.index', 'Movimientos', 'fa-solid fa-right-left', ['movimientos.*', 'gastos.*'], ['FIN_GASTOS']);
        }
        if (!self::permite($identidad, 'FIN_PERFIL')) {
            $agregar('perfil.saldo.edit', 'Saldo inicial', 'fa-solid fa-wallet', ['perfil.saldo.*'], ['FIN_SALDO']);
        }
        $agregar('metas.index', 'Metas de ahorro', 'fa-solid fa-bullseye', ['metas.*', 'planes.*'], ['FIN_METAS']);
        if (!self::permite($identidad, 'FIN_METAS')) {
            $agregar('metas.acceso.planes', 'Planes de ahorro', 'fa-solid fa-calendar-days', ['metas.acceso.planes', 'metas.planes.*', 'planes.*'], ['FIN_PLANES']);
            $agregar('metas.acceso.aportes', 'Aportes de ahorro', 'fa-solid fa-piggy-bank', ['metas.acceso.aportes', 'metas.aportes.*', 'metas.aportar', 'metas.cancelar'], ['FIN_APORTES']);
            $agregar('metas.acceso.simulaciones', 'Simulaciones', 'fa-solid fa-calculator', ['metas.acceso.simulaciones', 'metas.simulacion.*'], ['FIN_SIMULACIONES']);
        }
        $agregar('analisis.index', 'Análisis financiero', 'fa-solid fa-chart-line', ['analisis.*'], ['FIN_ANALISIS']);
        $agregar('reportes.index', 'Reportes', 'fa-solid fa-chart-column', ['reportes.*'], ['FIN_REPORTES']);
        $agregar('historial.index', 'Historial', 'fa-regular fa-clock', ['historial.*'], ['FIN_HISTORIAL']);
        $agregar('cuenta.edit', 'Mi cuenta', 'fa-solid fa-circle-user', ['cuenta.*'], []);
        return $opciones;
    }

    /** Prioridad aprobada; solo destinos disponibles en esta etapa. */
    public static function inicio(array $identidad): string
    {
        $opciones = [
            'admin.index' => ['ADM_ESTADISTICAS'],
            'dashboard' => ['FIN_DASHBOARD'],
            'admin.usuarios.index' => ['ADM_USUARIOS_LEER'],
            'admin.roles.index' => ['ADM_ROLES_LEER'],
            'admin.roles.create' => ['ADM_ROLES_GESTIONAR'],
            'admin.permisos.index' => ['ADM_PERMISOS_LEER'],
            'admin.categorias.index' => ['ADM_CATEGORIAS'],
            'admin.auditoria.index' => ['ADM_AUDITORIA'],
            'perfil.edit' => ['FIN_PERFIL'],
            'perfil.saldo.edit' => ['FIN_SALDO'],
            'ingresos.index' => ['FIN_INGRESOS'],
            'gastos.index' => ['FIN_GASTOS'],
            'metas.index' => ['FIN_METAS'],
            'notificaciones.index' => ['FIN_NOTIFICACIONES'],
            'analisis.index' => ['FIN_ANALISIS'],
            'historial.index' => ['FIN_HISTORIAL'],
            'reportes.index' => ['FIN_REPORTES'],
            'metas.acceso.planes' => ['FIN_PLANES'],
            'metas.acceso.aportes' => ['FIN_APORTES'],
            'metas.acceso.simulaciones' => ['FIN_SIMULACIONES'],
        ];
        foreach ($opciones as $ruta => $permisos) {
            if (self::permite($identidad, ...$permisos)) return $ruta;
        }
        return 'cuenta.edit';
    }
}
