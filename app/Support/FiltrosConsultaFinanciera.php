<?php

namespace App\Support;

use App\Services\Api\AnalisisFinancieroApiService;
use App\Services\Api\HistorialApiService;
use App\Services\Api\MovimientoApiException;

/** Normalización compartida: la API Java sigue siendo la autoridad de consulta. */
final class FiltrosConsultaFinanciera
{
    public const LISTAS = ['tipos','categorias','tiposGasto','metas','estadosMeta','estadosPlan'];
    public const TEXTOS = ['origen','buscar','montoMin','montoMax','orden','incluirSinClasificar'];
    public const ORDEN = ['recientes'=>'Más recientes','antiguos'=>'Más antiguos','monto_mayor'=>'Mayor importe','monto_menor'=>'Menor importe'];
    public const GASTOS = ['fijo'=>'Fijo','variable'=>'Variable'];
    public const METAS = ['en_progreso'=>'En progreso','cumplida'=>'Cumplida','cancelada'=>'Cancelada'];
    public const PLANES = ['activo'=>'Activo','pausado'=>'Pausado','finalizado'=>'Finalizado','cumplido'=>'Cumplido'];

    private static function error(): never
    { throw new MovimientoApiException(400,'BAD_REQUEST','Revisa los criterios seleccionados, las fechas y los importes.'); }

    private static function entero(mixed $v,int $max): int
    {
        if(!is_string($v)||!preg_match('/\A[1-9][0-9]{0,18}\z/',$v)||filter_var($v,FILTER_VALIDATE_INT,['options'=>['min_range'=>1,'max_range'=>$max]])===false) self::error();
        return (int)$v;
    }

    public static function normalizar(array $q,string $hoy,bool $paginacion): array
    {
        $permitidos=array_merge(['inicio','fin','tipo','categoriaId','sinClasificar'],self::LISTAS,self::TEXTOS,$paginacion?['pagina','tamano']:[]);
        foreach($q as $k=>$v) if(!in_array($k,$permitidos,true)||($v!==null&&!is_string($v)&&!(in_array($k,self::LISTAS,true)&&is_array($v)&&array_is_list($v)))) self::error();
        $p=[];$inicio=$q['inicio']??null;$fin=$q['fin']??null;
        if($inicio!==null||$fin!==null){
            if(!AnalisisFinancieroApiService::fechaValida($inicio)||!AnalisisFinancieroApiService::fechaValida($fin)||$inicio>$fin||$fin>$hoy)self::error();
            $p=['inicio'=>$inicio,'fin'=>$fin];
        }
        $tipo=$q['tipo']??null;
        if($tipo!==null&&$tipo!==''){if(!isset(HistorialApiService::TIPOS[$tipo]))self::error();$p['tipo']=$tipo;}
        $cat=$q['categoriaId']??null;$sin=$q['sinClasificar']??'false';
        if(!in_array($sin,['true','false'],true))self::error();
        if($cat==='sin'){$cat=null;$sin='true';}
        if($cat!==null&&$cat!=='')$p['categoriaId']=self::entero($cat,4294967295);
        if($sin==='true')$p['sinClasificar']='true';
        if((isset($p['categoriaId'])&&$sin==='true')||((isset($p['categoriaId'])||$sin==='true')&&isset($p['tipo'])&&$p['tipo']!=='GASTO'))self::error();
        foreach(self::LISTAS as $k){
            $v=$q[$k]??null;if($v===null||$v===''||$v===[])continue;
            $v=is_array($v)?$v:explode(',',$v);
            if(count($v)>50)self::error();
            $validos=match($k){'tipos'=>HistorialApiService::TIPOS,'tiposGasto'=>self::GASTOS,'estadosMeta'=>self::METAS,'estadosPlan'=>self::PLANES,default=>null};
            foreach($v as $item){
                if(!is_string($item))self::error();
                if($validos!==null){if(!isset($validos[$item]))self::error();}
                else self::entero($item,$k==='categorias'?4294967295:PHP_INT_MAX);
            }
            if(count(array_unique($v))!==count($v))self::error();
            $p[$k]=implode(',',$v);
        }
        foreach(['origen'=>100,'buscar'=>200] as $k=>$max){$v=trim($q[$k]??'');if($v!==''){if(!mb_check_encoding($v,'UTF-8')||mb_strlen($v,'UTF-8')>$max)self::error();$p[$k]=$v;}}
        foreach(['montoMin','montoMax'] as $k){$v=$q[$k]??'';if($v!==''){if(!preg_match('/\A[0-9]{1,10}(?:\.[0-9]{1,2})?\z/',$v))self::error();$p[$k]=$v;}}
        if(isset($p['montoMin'],$p['montoMax'])&&(float)$p['montoMin']>(float)$p['montoMax'])self::error();
        $orden=$q['orden']??'recientes';if(!isset(self::ORDEN[$orden]))self::error();if($orden!=='recientes')$p['orden']=$orden;
        $incluir=$q['incluirSinClasificar']??'false';if(!in_array($incluir,['true','false'],true))self::error();if($incluir==='true')$p['incluirSinClasificar']='true';
        if((isset($p['tipo'],$p['tipos']))||((isset($p['categoriaId'])||isset($p['sinClasificar']))&&(isset($p['categorias'])||isset($p['incluirSinClasificar']))))self::error();
        if($paginacion){$p['pagina']=self::entero($q['pagina']??'1',2147483647);$p['tamano']=self::entero($q['tamano']??'20',50);if(($p['pagina']-1)*$p['tamano']>2147483647)self::error();}
        return $p;
    }

    public static function coinciden(mixed $f,array $p): bool
    {
        if(!is_array($f)||!array_key_exists('tipo',$f)||!array_key_exists('categoriaId',$f)||$f['tipo']!==($p['tipo']??null)||$f['categoriaId']!==($p['categoriaId']??null)||($f['sinClasificar']??null)!==(($p['sinClasificar']??'false')==='true'))return false;
        foreach(self::LISTAS as $k){$esperado=isset($p[$k])?explode(',',$p[$k]):[];if(in_array($k,['categorias','metas'],true))$esperado=array_map('intval',$esperado);if(($f[$k]??[])!==$esperado)return false;}
        foreach(['origen','buscar'] as $k)if(($f[$k]??null)!==($p[$k]??null))return false;
        foreach(['montoMin','montoMax'] as $k){$v=$f[$k]??null;if(isset($p[$k])){if((!is_int($v)&&!is_float($v))||(float)$v!==(float)$p[$k])return false;}elseif($v!==null)return false;}
        return ($f['orden']??'recientes')===($p['orden']??'recientes')&&($f['incluirSinClasificar']??false)===(($p['incluirSinClasificar']??'false')==='true');
    }
    public static function opcionesValidas(mixed $o): bool
    {
        if(!is_array($o))return false;
        foreach(['categorias','metas'] as $k){if(!is_array($o[$k]??null)||!array_is_list($o[$k]))return false;$ids=[];foreach($o[$k] as $v){if(!is_array($v)||!is_int($v['id']??null)||$v['id']<=0||!is_string($v['nombre']??null)||isset($ids[$v['id']]))return false;$ids[$v['id']]=true;}}
        return true;
    }
    public static function filasCriterios(array $f,array $o=[]): array
    {
        $tipos=array_map(fn($t)=>HistorialApiService::TIPOS[$t]??$t,$f['tipos']??[]);
        $cats=array_column($o['categorias']??[],'nombre','id');$metas=array_column($o['metas']??[],'nombre','id');
        $c=array_map(fn($id)=>$cats[$id]??'#'.$id,$f['categorias']??[]);
        if($f['incluirSinClasificar']??false)$c[]='Sin clasificar';
        if($f['sinClasificar']??false)$c[]='Sin clasificar';elseif(isset($f['categoriaId']))$c[]=$cats[$f['categoriaId']]??'#'.$f['categoriaId'];
        $filas=[['Tipo',$tipos?implode(', ',$tipos):(HistorialApiService::TIPOS[$f['tipo']??'']??'Todos')],['Categoría',$c?implode(', ',$c):'Todas']];
        foreach(['tiposGasto'=>['Tipo de gasto',self::GASTOS],'estadosMeta'=>['Estado de metas',self::METAS],'estadosPlan'=>['Estado de planes',self::PLANES]] as $k=>[$nombre,$labels])if(!empty($f[$k]))$filas[]=[$nombre,implode(', ',array_map(fn($v)=>$labels[$v]??$v,$f[$k]))];
        if(!empty($f['metas']))$filas[]=['Metas',implode(', ',array_map(fn($id)=>$metas[$id]??'#'.$id,$f['metas']))];
        foreach(['origen'=>'Origen de ingreso','buscar'=>'Búsqueda','montoMin'=>'Monto mínimo COP','montoMax'=>'Monto máximo COP'] as $k=>$label)if(isset($f[$k]))$filas[]=[$label,(string)$f[$k]];
        $filas[]=['Orden',self::ORDEN[$f['orden']??'recientes']];
        return $filas;
    }
}
