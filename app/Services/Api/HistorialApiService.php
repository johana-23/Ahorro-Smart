<?php

namespace App\Services\Api;

use Illuminate\Http\Request;
use RuntimeException;

/** Solo lectura: ningún cálculo de negocio ni acceso a MySQL en Laravel. */
final class HistorialApiService
{
    public const TIPOS = [
        'INGRESO'=>'Ingreso', 'GASTO'=>'Gasto', 'NORMAL'=>'Aporte nuevo',
        'DEVOLUCION'=>'Devolución', 'REVERSION_APORTE'=>'Reversión de aporte',
        'COMPENSACION_DEVOLUCION'=>'Compensación de devolución', 'SALDO_INICIAL'=>'Ahorro inicial de meta',
        'AJUSTE_INICIAL_AUMENTO'=>'Aumento de ahorro inicial de meta',
        'AJUSTE_INICIAL_DISMINUCION'=>'Disminución de ahorro inicial de meta',
        'VERSION_PLAN'=>'Versión de plan', 'SALDO_INICIAL_DISPONIBLE'=>'Saldo inicial disponible',
        'AJUSTE_SALDO_INICIAL'=>'Ajuste del saldo inicial disponible',
    ];

    public function __construct(private readonly SpringBootApiClient $api) {}

    private function filtroInvalido(): never
    {
        throw new MovimientoApiException(400, 'BAD_REQUEST', 'Revisa las fechas, el tipo, la categoría y la página solicitados.');
    }

    private function invalido(): never
    {
        throw new MovimientoApiException(502, 'RESPUESTA_INVALIDA', 'La respuesta del historial financiero no es válida.');
    }

    private function entero(mixed $v, int $max): int
    {
        if (!is_string($v) || !preg_match('/\A[1-9][0-9]{0,18}\z/', $v)
            || filter_var($v, FILTER_VALIDATE_INT, ['options'=>['min_range'=>1,'max_range'=>$max]]) === false) $this->filtroInvalido();
        return (int)$v;
    }

    /** Parámetros web; los campos opcionales vacíos no se envían a la API. */
    public function filtros(Request $r, string $hoy): array
    {
        $q = $r->query();
        $permitidos = ['inicio','fin','tipo','categoriaId','sinClasificar','pagina','tamano'];
        foreach ($q as $k=>$v) {
            if (!in_array($k, $permitidos, true) || ($v !== null && !is_string($v))) $this->filtroInvalido();
        }
        $inicio = $q['inicio'] ?? null; $fin = $q['fin'] ?? null;
        $p = [];
        if ($inicio !== null || $fin !== null) {
            if (!AnalisisFinancieroApiService::fechaValida($inicio) || !AnalisisFinancieroApiService::fechaValida($fin)
                || $inicio > $fin || $fin > $hoy) $this->filtroInvalido();
            $p = ['inicio'=>$inicio,'fin'=>$fin];
        }
        $tipo = $q['tipo'] ?? null;
        if ($tipo !== null && $tipo !== '') {
            if (!isset(self::TIPOS[$tipo])) $this->filtroInvalido();
            $p['tipo'] = $tipo;
        }
        $categoria = $q['categoriaId'] ?? null;
        $sin = $q['sinClasificar'] ?? 'false';
        // Opción del selector web; se traduce al booleano del contrato REST.
        if (!in_array($sin, ['true','false'], true)) $this->filtroInvalido();
        if ($categoria === 'sin') { $sin = 'true'; $categoria = null; }
        if ($categoria !== null && $categoria !== '') $p['categoriaId'] = $this->entero($categoria, PHP_INT_MAX);
        if ($sin === 'true') $p['sinClasificar'] = 'true';
        if ((isset($p['categoriaId']) && $sin === 'true')
            || ((isset($p['categoriaId']) || $sin === 'true') && $tipo !== null && $tipo !== '' && $tipo !== 'GASTO')) $this->filtroInvalido();
        $p['pagina'] = $this->entero($q['pagina'] ?? '1', 2147483647);
        $p['tamano'] = $this->entero($q['tamano'] ?? '20', 50);
        if (($p['pagina']-1)*$p['tamano'] > 2147483647) $this->filtroInvalido();
        return $p;
    }

    private function objeto(mixed $d): array
    {
        if (!is_array($d) || array_is_list($d)) $this->invalido();
        return $d;
    }

    private function numero(array $d, string $k, bool $nullable = false): void
    {
        if (!array_key_exists($k,$d)) $this->invalido();
        $v = $d[$k];
        if ($nullable && $v === null) return;
        if ((!is_int($v) && !is_float($v)) || !is_finite((float)$v)) $this->invalido();
    }

    private function cantidad(array $d, string $k): void
    {
        if (!is_int($d[$k] ?? null) || $d[$k] < 0) $this->invalido();
    }

    public function consultar(Request $r, array $p, bool $exportacion = false): array
    {
        $token = $r->session()->get('spring_auth.access_token');
        $id = $r->session()->get('spring_auth.user_id');
        if (!is_string($token) || $token === '' || !is_int($id) || $id <= 0)
            throw new MovimientoApiException(401,'UNAUTHORIZED','Tu sesión no es válida.');
        try {
            if ($exportacion) { unset($p['pagina'], $p['tamano']); }
            $res = $this->api->get($exportacion ? '/api/v1/historial/exportacion' : '/api/v1/historial', $token, $p);
        } catch (RuntimeException $e) {
            throw new MovimientoApiException(503,'API_NO_DISPONIBLE','El servicio de historial no está disponible.');
        }
        if ($res->status() !== 200) {
            $s = $res->status();
            throw new MovimientoApiException($s >= 400 && $s <= 599 ? $s : 502, 'ERROR_API', match($s) {
                400=>$exportacion?'Reduce el período o aplica filtros. Máximo 500 registros por exportación.':'Los filtros solicitados no son válidos.',401=>'Tu sesión expiró.',403=>'No tienes permiso para esta consulta.',
                429=>'Demasiadas solicitudes. Intenta más tarde.',default=>'No fue posible consultar el historial financiero.',
            });
        }
        return $this->validarDatos($res->json(), $id, $p, $exportacion);
    }

    public function validarDatos(mixed $respuesta, int $id, array $p, bool $exportacion = false): array
    {
        if ($exportacion) { $p['pagina']=1; $p['tamano']=500; }
        $d = $this->objeto($respuesta);
        if (($d['usuarioId'] ?? null) !== $id || ($d['moneda'] ?? null) !== 'COP' || ($d['zonaHoraria'] ?? null) !== 'America/Bogota'
            || !is_bool($d['incluyeDiaEnCurso'] ?? null) || !AnalisisFinancieroApiService::fechaValida($d['inicio'] ?? null)
            || !AnalisisFinancieroApiService::fechaValida($d['fin'] ?? null) || $d['inicio'] > $d['fin']
            || !is_string($d['cortePeriodo'] ?? null) || !preg_match('/\A\d{4}-\d{2}-\d{2}T(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,9})?)?\z/', $d['cortePeriodo'])
            || substr($d['cortePeriodo'],0,10) !== $d['fin']) $this->invalido();
        if (isset($p['inicio']) && ($p['inicio'] !== $d['inicio'] || $p['fin'] !== $d['fin'])) $this->invalido();
        $f = $this->objeto($d['filtros'] ?? null);
        if (!array_key_exists('tipo',$f) || !array_key_exists('categoriaId',$f)
            || $f['tipo'] !== ($p['tipo'] ?? null) || $f['categoriaId'] !== ($p['categoriaId'] ?? null)
            || ($f['sinClasificar'] ?? null) !== (($p['sinClasificar'] ?? 'false') === 'true')) $this->invalido();
        foreach (['pagina','tamano','totalRegistros','totalPaginas'] as $k) $this->cantidad($d,$k);
        if ($exportacion && $d['totalRegistros']>500) $this->invalido();
        if ($d['pagina'] !== $p['pagina'] || $d['tamano'] !== $p['tamano']
            || $d['totalPaginas'] !== intdiv($d['totalRegistros'],$d['tamano'])+($d['totalRegistros']%$d['tamano']===0?0:1)) $this->invalido();
        $t = $this->objeto($d['totales'] ?? null);
        foreach (['ingresos','gastos','balance','aportesNuevos','devoluciones','diferenciaAjustesSaldoInicial'] as $k) $this->numero($t,$k);
        foreach (['transferenciasNetasAReserva','variacionReservaDeclarada','saldoInicialOriginalRegistrado'] as $k) $this->numero($t,$k,true);
        foreach (['cantidadIngresos','cantidadGastos','cantidadAportes','aportesConOrigenInconsistente','cantidadAjustesSaldoInicial','cantidadVersionesPlan','registrosSinHora'] as $k) $this->cantidad($t,$k);
        $filas = $d['registros'] ?? null;
        $esperados = min($d['tamano'], max(0,$d['totalRegistros']-($d['pagina']-1)*$d['tamano']));
        if (!is_array($filas) || !array_is_list($filas) || count($filas) !== $esperados) $this->invalido();
        $vistos=[];
        foreach ($filas as $fila) {
            $this->registro($this->objeto($fila), $d);
            $clave=$fila['fuente'].':'.$fila['id'];
            if (isset($vistos[$clave])) $this->invalido();
            $vistos[$clave]=true;
        }
        return $d;
    }

    private function registro(array $r, array $d): void
    {
        $fuente = $r['fuente'] ?? null;
        $tipo = $r['tipo'] ?? null;
        $tipos = match($fuente) {
            'INGRESO'=>['ingreso'],'GASTO'=>['gasto'],'PLAN'=>['version_plan'],
            'SALDO_INICIAL'=>['saldo_inicial_disponible'],'AJUSTE_SALDO_INICIAL'=>['ajuste_saldo_inicial'],
            'APORTE'=>['normal','devolucion','reversion_aporte','compensacion_devolucion','saldo_inicial','ajuste_inicial_aumento','ajuste_inicial_disminucion'],default=>[],
        };
        if (!in_array($tipo,$tipos,true) || !is_int($r['id'] ?? null) || $r['id']<=0
            || !AnalisisFinancieroApiService::fechaValida($r['fecha'] ?? null) || $r['fecha']<$d['inicio'] || $r['fecha']>$d['fin']) $this->invalido();
        if (!array_key_exists('hora',$r) || ($r['hora'] !== null && (!is_string($r['hora'])
            || !preg_match('/\A(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,9})?)?\z/',$r['hora'])))) $this->invalido();
        foreach (['descripcion','origenIngreso','categoria','tipoGasto','metaNombre','tipoAporteOrigen','motivo','frecuencia','estadoPlanActual'] as $k)
            if (!array_key_exists($k,$r) || ($r[$k]!==null && !is_string($r[$k]))) $this->invalido();
        foreach (['categoriaId','metaId','aporteOrigenId','cuotaId','usuarioResponsableId'] as $k)
            if (!array_key_exists($k,$r) || ($r[$k]!==null && (!is_int($r[$k]) || $r[$k]<=0))) $this->invalido();
        foreach (['monto','montoAnterior','montoNuevo','montoPeriodico'] as $k) $this->numero($r,$k,true);
        if (!array_key_exists('fechaFinPlan',$r) || ($r['fechaFinPlan']!==null && !AnalisisFinancieroApiService::fechaValida($r['fechaFinPlan']))) $this->invalido();
        if ($fuente==='PLAN' && ($r['montoPeriodico']===null || $r['metaId']===null || $r['monto']!==null)
            || $fuente==='AJUSTE_SALDO_INICIAL' && ($r['montoAnterior']===null || $r['montoNuevo']===null || $r['monto']!==null)
            || !in_array($fuente,['PLAN','AJUSTE_SALDO_INICIAL'],true) && $r['monto']===null) $this->invalido();
        if ($d['filtros']['tipo']!==null && strtoupper($tipo)!==$d['filtros']['tipo']
            || $d['filtros']['categoriaId']!==null && ($fuente!=='GASTO' || $r['categoriaId']!==$d['filtros']['categoriaId'])
            || $d['filtros']['sinClasificar'] && ($fuente!=='GASTO' || $r['categoriaId']!==null)) $this->invalido();
    }
}
