<?php

namespace App\Services\Api;

use Illuminate\Http\Request;
use RuntimeException;

/** Consulta de solo lectura; la API es la autoridad de los cálculos. */
final class AnalisisFinancieroApiService
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    public static function fechaValida(mixed $v): bool
    {
        return is_string($v) && preg_match('/\A([1-9]\d{3})-(\d{2})-(\d{2})\z/', $v, $m)
            && checkdate((int)$m[2], (int)$m[3], (int)$m[1]);
    }

    private function invalido(): never
    {
        throw new MovimientoApiException(502, 'RESPUESTA_INVALIDA', 'La respuesta del análisis financiero no es válida.');
    }

    private function objeto(mixed $d): array
    {
        if (!is_array($d) || array_is_list($d)) $this->invalido();
        return $d;
    }

    private function lista(mixed $d): array
    {
        if (!is_array($d) || !array_is_list($d)) $this->invalido();
        return $d;
    }

    private function numeros(array $d, array $campos, bool $nullable = false): void
    {
        foreach ($campos as $c) {
            if (!array_key_exists($c, $d)) $this->invalido();
            $v = $d[$c];
            if ($nullable && $v === null) continue;
            if ((!is_int($v) && !is_float($v)) || !is_finite((float)$v)) $this->invalido();
        }
    }

    private function textos(array $d, array $campos): void
    {
        foreach ($campos as $c) if (!is_string($d[$c] ?? null) || trim($d[$c]) === '') $this->invalido();
    }

    private function periodo(array $d): void
    {
        if (!self::fechaValida($d['inicio'] ?? null) || !self::fechaValida($d['fin'] ?? null)
            || $d['inicio'] > $d['fin']) $this->invalido();
        $this->textos($d, ['cortePeriodo']);
        if (!preg_match('/\A\d{4}-\d{2}-\d{2}T(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,9})?)?\z/', $d['cortePeriodo'])
            || substr($d['cortePeriodo'], 0, 10) !== $d['fin']) $this->invalido();
    }

    private function estado(array $d): void
    {
        if (!in_array($d['estadoDatos'] ?? null, ['SIN_MOVIMIENTOS','SOLO_INGRESOS','SOLO_GASTOS','CON_MOVIMIENTOS'], true)) $this->invalido();
    }

    public function consultar(Request $r, ?string $inicio, ?string $fin): array
    {
        $token = $r->session()->get('spring_auth.access_token');
        $id = $r->session()->get('spring_auth.user_id');
        if (!is_string($token) || $token === '' || !is_int($id) || $id <= 0) {
            throw new MovimientoApiException(401, 'UNAUTHORIZED', 'Tu sesión no es válida.');
        }
        try {
            $res = $this->api->get('/api/v1/analisis-financiero', $token,
                $inicio === null ? [] : ['inicio'=>$inicio, 'fin'=>$fin]);
        } catch (RuntimeException $e) {
            throw new MovimientoApiException(503, 'API_NO_DISPONIBLE', 'El servicio de análisis financiero no está disponible.');
        }
        if ($res->status() !== 200) {
            $s = $res->status();
            throw new MovimientoApiException($s >= 400 && $s <= 599 ? $s : 502, 'ERROR_API', match ($s) {
                400 => 'El período solicitado no es válido.',
                401 => 'Tu sesión expiró o no es válida.',
                403 => 'No tienes permiso para esta consulta.',
                429 => 'Demasiadas solicitudes. Intenta más tarde.',
                default => 'No fue posible consultar el análisis financiero.',
            });
        }
        $d = $this->objeto($res->json());
        $p = $this->objeto($d['patrones'] ?? null);
        $a = $this->objeto($p['resumen'] ?? null);
        if (($a['usuarioId'] ?? null) !== $id || ($a['moneda'] ?? null) !== 'COP'
            || ($a['zonaHoraria'] ?? null) !== 'America/Bogota'
            || !is_bool($a['incluyeDiaEnCurso'] ?? null) || !is_bool($d['datosSuficientesIa'] ?? null)) $this->invalido();
        $this->periodo($a);
        if ($inicio !== null && ($a['inicio'] !== $inicio || $a['fin'] !== $fin)) $this->invalido();
        $this->estado($a);
        $this->numeros($a, ['ingresos','gastos','balance','cantidadIngresos','cantidadGastos','gastosFijos','gastosVariables','gastosSinClasificar','cantidadGastosSinClasificar','movimientosSinHora']);
        $this->numeros($a, ['porcentajeVariable'], true);
        $c = $this->objeto($a['contextoActual'] ?? null);
        $this->textos($c, ['consultadoEn']);
        $this->numeros($c, ['saldoDisponible'], true);
        if (!array_key_exists('fechaReferenciaSaldo',$c) || ($c['fechaReferenciaSaldo'] !== null && !self::fechaValida($c['fechaReferenciaSaldo']))) $this->invalido();
        $cap = $this->objeto($c['capacidadAhorro'] ?? null);
        $this->numeros($cap, ['capacidadMensual'], true);
        if (!in_array($cap['estado'] ?? null, ['INCOMPLETA','POSITIVA','CERO','NEGATIVA'], true)
            || (($cap['estado'] === 'INCOMPLETA') !== ($cap['capacidadMensual'] === null))) $this->invalido();
        $this->numeros($p, ['diasPeriodo']);
        foreach ($this->lista($p['categorias'] ?? null) as $fila) {
            $fila = $this->objeto($fila);
            $this->textos($fila, ['nombre']);
            $this->numeros($fila, ['total','cantidad','fijos','variables','diasConGastos','diasConGastosVariables','promedioPorRegistro']);
            $this->numeros($fila, ['porcentajeGastos','totalAnterior','variacionMonto','variacionPorcentaje'], true);
        }
        if (!array_key_exists('comparacion', $p)) $this->invalido();
        if ($p['comparacion'] !== null) {
            $comp = $this->objeto($p['comparacion']);
            $this->periodo($comp); $this->estado($comp);
            $this->numeros($comp, ['ingresos','gastos','balance','variacionIngresos','variacionGastos','variacionBalance','cantidadIngresos','cantidadGastos','movimientosSinHora']);
            $this->numeros($comp, ['porcentajeVariacionIngresos','porcentajeVariacionGastos'], true);
        }
        // La interfaz utiliza las recomendaciones explicadas; las oportunidades crudas no se renderizan.
        $rec = $this->objeto($d['recomendaciones'] ?? null);
        if (($rec['fuente'] ?? null) !== 'REGLAS_INTERNAS' || ($rec['moneda'] ?? null) !== 'COP') $this->invalido();
        $this->periodo($rec);
        foreach (['inicio','fin','cortePeriodo'] as $campo) if ($rec[$campo] !== $a[$campo]) $this->invalido();
        foreach ($this->lista($rec['advertencias'] ?? null) as $v) if (!is_string($v)) $this->invalido();
        foreach ($this->lista($rec['recomendaciones'] ?? null) as $v) {
            $v = $this->objeto($v);
            $this->textos($v, ['titulo','accion','explicacion','codigo']);
            if (!in_array($v['prioridad'] ?? null, ['ALTA','MEDIA','INFORMATIVA'], true)) $this->invalido();
            foreach ($this->lista($v['evidencias'] ?? null) as $e) {
                $e = $this->objeto($e);
                $this->textos($e, ['indicador','unidad']);
                $this->numeros($e, ['valor']);
            }
        }
        return $d;
    }
}
