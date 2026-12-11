<?php

namespace App\Services\Api;

use Illuminate\Http\Request;
use RuntimeException;

/** Solo lectura. Spring Boot es responsable de los indicadores financieros. */
final class ReporteApiService
{
    public function __construct(private readonly SpringBootApiClient $api) {}

    public function filtros(Request $r, string $hoy): array
    {
        $p=\App\Support\FiltrosConsultaFinanciera::normalizar($r->query(),$hoy,false);
        if(isset($p['inicio'])&&$this->meses($p['inicio'],$p['fin'])>120) throw new MovimientoApiException(400,'BAD_REQUEST','El reporte admite hasta 120 meses calendario.');
        return $p;
    }

    private function meses(string $inicio, string $fin): int
    {
        return ((int)substr($fin,0,4)-(int)substr($inicio,0,4))*12
            +(int)substr($fin,5,2)-(int)substr($inicio,5,2)+1;
    }

    private function invalido(): never
    {
        throw new MovimientoApiException(502,'RESPUESTA_INVALIDA','La respuesta de reportes financieros no es válida.');
    }

    private function objeto(mixed $v): array
    {
        if (!is_array($v) || array_is_list($v)) $this->invalido();
        return $v;
    }

    private function lista(mixed $v): array
    {
        if (!is_array($v) || !array_is_list($v)) $this->invalido();
        return $v;
    }

    private function numeros(array $d, array $campos, bool $nullable=false): void
    {
        foreach ($campos as $k) {
            if (!array_key_exists($k,$d)) $this->invalido();
            $v=$d[$k];
            if ($nullable && $v===null) continue;
            if ((!is_int($v) && !is_float($v)) || !is_finite((float)$v)) $this->invalido();
        }
    }

    private function cantidades(array $d, array $campos): void
    {
        foreach ($campos as $k) if (!is_int($d[$k]??null) || $d[$k]<0) $this->invalido();
    }

    private function positivo(mixed $v): void
    {
        if (!is_int($v) || $v<=0) $this->invalido();
    }

    private function textos(array $d, array $campos): void
    {
        foreach ($campos as $k) if (!is_string($d[$k]??null) || trim($d[$k])==='') $this->invalido();
    }

    private function fecha(mixed $v): void
    {
        if (!AnalisisFinancieroApiService::fechaValida($v)) $this->invalido();
    }

    private function instante(mixed $v): void
    {
        if (!is_string($v) || !preg_match('/\A\d{4}-\d{2}-\d{2}T(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,9})?)?\z/',$v)) $this->invalido();
        $this->fecha(substr($v,0,10));
    }

    private function periodo(array $d, string $campoCorte='cortePeriodo'): void
    {
        $this->fecha($d['inicio']??null); $this->fecha($d['fin']??null);
        $this->instante($d[$campoCorte]??null);
        if ($d['inicio']>$d['fin'] || substr($d[$campoCorte],0,10)!==$d['fin']) $this->invalido();
    }

    public function consultar(Request $r, array $q, bool $exportacion = false): array
    {
        $token=$r->session()->get('spring_auth.access_token'); $id=$r->session()->get('spring_auth.user_id');
        if (!is_string($token) || $token==='' || !is_int($id) || $id<=0)
            throw new MovimientoApiException(401,'UNAUTHORIZED','Tu sesión no es válida.');
        try { $res=$this->api->get($exportacion?'/api/v1/reportes/exportacion':'/api/v1/reportes',$token,$q); }
        catch (RuntimeException $e) { throw new MovimientoApiException(503,'API_NO_DISPONIBLE','El servicio de reportes no está disponible.'); }
        if ($res->status()!==200) {
            $s=$res->status();
            throw new MovimientoApiException($s>=400 && $s<=599?$s:502,'ERROR_API',match($s){
                400=>$exportacion?'Reduce el período. Máximo 500 registros y 500 metas y versiones de planes por exportación.':'El período solicitado no es válido.',401=>'Tu sesión expiró.',403=>'No tienes permiso para esta consulta.',
                429=>'Demasiadas solicitudes. Intenta más tarde.',default=>'No fue posible consultar los reportes financieros.',
            });
        }
        $respuesta=$this->objeto($res->json());
        $d=$exportacion?$this->objeto($respuesta['reporte']??null):$respuesta;
        $a=$this->objeto($d['resumen']??null);
        if (($a['usuarioId']??null)!==$id || ($a['moneda']??null)!=='COP' || ($a['zonaHoraria']??null)!=='America/Bogota'
            || !is_bool($a['incluyeDiaEnCurso']??null) || !in_array($a['estadoDatos']??null,['SIN_MOVIMIENTOS','SOLO_INGRESOS','SOLO_GASTOS','CON_MOVIMIENTOS'],true)) $this->invalido();
        $this->periodo($a);
        if (isset($q['inicio']) && ($a['inicio']!==$q['inicio'] || $a['fin']!==$q['fin'])) $this->invalido();
        $f=$d['filtros']??['tipo'=>null,'categoriaId'=>null,'sinClasificar'=>false];
        if (!\App\Support\FiltrosConsultaFinanciera::coinciden($f,$q)
            || (isset($d['opciones'])&&!\App\Support\FiltrosConsultaFinanciera::opcionesValidas($d['opciones']))) $this->invalido();
        $this->numeros($a,['ingresos','gastos','balance','gastosFijos','gastosVariables','gastosSinClasificar']);
        $this->numeros($a,['porcentajeVariable'],true);
        $this->cantidades($a,['cantidadIngresos','cantidadGastos','cantidadGastosSinClasificar','movimientosSinHora']);
        $c=$this->objeto($a['contextoActual']??null); $this->instante($c['consultadoEn']??null);
        $this->numeros($c,['saldoDisponible'],true);
        if (!array_key_exists('fechaReferenciaSaldo',$c)) $this->invalido();
        if ($c['fechaReferenciaSaldo']!==null) $this->fecha($c['fechaReferenciaSaldo']);
        $cap=$this->objeto($c['capacidadAhorro']??null); $this->numeros($cap,['capacidadMensual'],true);
        if (!in_array($cap['estado']??null,['INCOMPLETA','POSITIVA','CERO','NEGATIVA'],true)
            || (($cap['estado']==='INCOMPLETA')!==($cap['capacidadMensual']===null))) $this->invalido();
        $meses=$this->lista($d['meses']??null);
        if (count($meses)!==$this->meses($a['inicio'],$a['fin']) || count($meses)>120) $this->invalido();
        $esperado=substr($a['inicio'],0,7);
        foreach ($meses as $i=>$m) {
            $m=$this->objeto($m); $this->periodo($m,'corte');
            if (($m['mes']??null)!==$esperado || substr($m['inicio'],0,7)!==$esperado || substr($m['fin'],0,7)!==$esperado
                || $m['inicio']<$a['inicio'] || $m['fin']>$a['fin'] || !is_bool($m['parcial']??null)
                || ($i===0 && $m['inicio']!==$a['inicio']) || ($i===count($meses)-1 && ($m['fin']!==$a['fin'] || $m['corte']!==$a['cortePeriodo']))) $this->invalido();
            $this->numeros($m,['ingresos','gastos','balance']); $this->cantidades($m,['cantidadIngresos','cantidadGastos']);
            $esperado=(new \DateTimeImmutable($esperado.'-01'))->modify('+1 month')->format('Y-m');
        }
        foreach ($this->lista($d['categorias']??null) as $fila) {
            $fila=$this->objeto($fila); $this->textos($fila,['nombre']);
            if (!array_key_exists('categoriaId',$fila)) $this->invalido();
            if ($fila['categoriaId']!==null) $this->positivo($fila['categoriaId']);
            $this->numeros($fila,['monto','gastosFijos','gastosVariables']); $this->numeros($fila,['porcentaje'],true); $this->cantidades($fila,['cantidad']);
        }
        $this->ahorro($this->objeto($d['ahorro']??null),$a,$c);
        if ($exportacion) {
            $h=app(HistorialApiService::class)->validarDatos($respuesta['historial']??null,$id,
                array_replace($q,['inicio'=>$a['inicio'],'fin'=>$a['fin']]),true);
            if ($h['cortePeriodo']!==$a['cortePeriodo'] || count($d['ahorro']['metas'])+count($d['ahorro']['planes'])>500) $this->invalido();
            foreach (['ingresos','gastos','balance','cantidadIngresos','cantidadGastos'] as $k) {
                if ($h['totales'][$k] != $a[$k]) $this->invalido();
            }
            return ['reporte'=>$d,'historial'=>$h];
        }
        return $d;
    }

    private function movimientos(array $m): void
    {
        $this->cantidades($m,['cantidad','registrosInconsistentes']);
        $this->numeros($m,['aportesNuevosBrutos','devolucionesBrutas']);
        $this->numeros($m,['transferenciasNetas','variacionReservaDeclarada'],true);
        if ($m['registrosInconsistentes']>$m['cantidad'] || ($m['registrosInconsistentes']>0)!==($m['transferenciasNetas']===null)
            || ($m['registrosInconsistentes']>0)!==($m['variacionReservaDeclarada']===null)) $this->invalido();
        foreach ($this->lista($m['tipos']??null) as $t) {
            $t=$this->objeto($t); $this->textos($t,['tipo']); $this->cantidades($t,['cantidad']); $this->numeros($t,['montoBruto']);
            if (!in_array(strtoupper($t['tipo']),['NORMAL','DEVOLUCION','REVERSION_APORTE','COMPENSACION_DEVOLUCION','SALDO_INICIAL','AJUSTE_INICIAL_AUMENTO','AJUSTE_INICIAL_DISMINUCION'],true)) $this->invalido();
        }
    }

    private function ahorro(array $s,array $a,array $c): void
    {
        $this->periodo($s); $this->instante($s['consultadoEn']??null);
        if ($s['inicio']!==$a['inicio'] || $s['fin']!==$a['fin'] || $s['cortePeriodo']!==$a['cortePeriodo'] || $s['consultadoEn']!==$c['consultadoEn']) $this->invalido();
        $r=$this->objeto($s['reservaActual']??null); $this->numeros($r,['total','enMetasCanceladas']);
        $this->cantidades($r,['metasEnProgreso','metasCumplidas','metasCanceladas']);
        $this->movimientos($this->objeto($s['movimientosPeriodo']??null));
        $ids=[];
        foreach ($this->lista($s['metas']??null) as $m) {
            $m=$this->objeto($m); $this->positivo($m['id']??null); $this->textos($m,['nombre']);
            if (isset($ids[$m['id']]) || !in_array($m['estadoActual']??null,['en_progreso','cumplida','cancelada'],true)) $this->invalido();
            $ids[$m['id']]=true;
            $this->fecha($m['fechaInicio']??null); $this->fecha($m['fechaLimiteActual']??null);
            $this->numeros($m,['objetivoActual','reservaActual','progresoActual']); $this->numeros($m,['faltanteObjetivoActual'],true);
            $this->movimientos($this->objeto($m['movimientosPeriodo']??null));
        }
        $planes=[];
        foreach ($this->lista($s['planes']??null) as $p) {
            $p=$this->objeto($p); $this->positivo($p['id']??null); $this->positivo($p['metaId']??null);
            if (isset($planes[$p['id']]) || !isset($ids[$p['metaId']]) || !in_array($p['estadoActual']??null,['activo','pausado','finalizado','cumplido'],true)
                || !in_array($p['frecuencia']??null,['semanal','quincenal','mensual'],true)) $this->invalido();
            $planes[$p['id']]=true;
            $this->fecha($p['fechaInicio']??null); $this->fecha($p['fechaFinPlanificada']??null); $this->numeros($p,['montoPeriodico']);
            $q=$this->objeto($p['cuotasPeriodo']??null); $this->cantidades($q,['cantidad','cantidadVencidasActivas']);
            $this->numeros($q,['montoProgramado','creditoActual','pendienteActual','pendienteVencidoActivo']);
        }
    }
}
