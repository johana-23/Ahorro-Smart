<?php

namespace App\Support;

final class DatosRbac
{
    public static function permiso(mixed $p): ?array
    {
        if (!is_array($p) || !is_int($p['id'] ?? null) || $p['id'] < 1
            || !is_string($p['codigo'] ?? null) || !is_string($p['nombre'] ?? null)
            || !array_key_exists('descripcion',$p) || ($p['descripcion'] !== null && !is_string($p['descripcion']))
            || !is_string($p['modulo'] ?? null)) return null;
        return array_intersect_key($p,array_flip(['id','codigo','nombre','descripcion','modulo']));
    }

    public static function catalogo(mixed $datos, string $tipo): ?array
    {
        if (!is_array($datos) || !array_is_list($datos)) return null;
        $resultado = []; $codigos = [];
        foreach ($datos as $dato) {
            $item = $tipo === 'rol' ? self::rol($dato) : self::permiso($dato);
            if ($item === null || isset($resultado[$item['id']]) || isset($codigos[$item['codigo']])) return null;
            $resultado[$item['id']] = $item;
            $codigos[$item['codigo']] = true;
        }
        return $resultado;
    }

    public static function rol(mixed $d): ?array
    {
        if (!is_array($d) || !is_int($d['id'] ?? null) || $d['id'] < 1
            || !is_string($d['codigo'] ?? null) || !preg_match('/^[A-Z][A-Z0-9_]{0,49}$/D',$d['codigo'])
            || !is_string($d['nombre'] ?? null) || !array_key_exists('descripcion',$d)
            || ($d['descripcion'] !== null && !is_string($d['descripcion']))
            || !is_bool($d['activo'] ?? null) || !is_bool($d['protegido'] ?? null)
            || $d['protegido'] !== in_array($d['codigo'],['ADMINISTRADOR','USUARIO'],true)
            || !is_array($d['permisos'] ?? null) || !array_is_list($d['permisos'])) return null;
        $permisos = [];
        $codigos = [];
        foreach ($d['permisos'] as $p) {
            $p = self::permiso($p);
            if ($p === null || isset($permisos[$p['id']]) || isset($codigos[$p['codigo']])) return null;
            $permisos[$p['id']] = $p;
            $codigos[$p['codigo']] = true;
        }
        return array_replace(array_intersect_key($d,array_flip(['id','codigo','nombre','descripcion','activo','protegido'])), ['permisos'=>array_values($permisos)]);
    }

    /** Proyección estricta: nunca pasar secretos ni campos financieros a Blade. */
    public static function usuario(mixed $d): ?array
    {
        if (!is_array($d) || !is_int($d['id'] ?? null) || $d['id'] < 1
            || !is_string($d['nombre'] ?? null) || !is_string($d['email'] ?? null)
            || !is_bool($d['activo'] ?? null) || !array_key_exists('fechaAlta',$d)
            || ($d['fechaAlta'] !== null && !is_string($d['fechaAlta']))
            || !is_array($d['roles'] ?? null) || !array_is_list($d['roles'])) return null;
        $roles = [];
        foreach ($d['roles'] as $rol) {
            if (!is_array($rol) || !is_int($rol['id'] ?? null) || $rol['id'] < 1 || isset($roles[$rol['id']])
                || !is_string($rol['codigo'] ?? null) || !is_string($rol['nombre'] ?? null)
                || !is_bool($rol['activo'] ?? null)) return null;
            $roles[$rol['id']] = array_intersect_key($rol, array_flip(['id','codigo','nombre','activo']));
        }
        return array_replace(array_intersect_key($d,array_flip(['id','nombre','email','activo','fechaAlta'])), ['roles'=>array_values($roles)]);
    }

}
