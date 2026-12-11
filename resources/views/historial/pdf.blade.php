<!DOCTYPE html>
<html lang="es">
<head>
<meta charset="UTF-8">
<title>{{ $nombre }}</title>
<style>
@page { margin: 27pt 26pt 34pt; }
body { font-family: DejaVu Sans, sans-serif; font-size: 8.5pt; color: #183234; margin: 0; }
h1 { font-size: 17pt; margin: 0 0 4pt; color: #287D78; }
h2 { font-size: 11pt; margin: 9pt 0 4pt; color: #183234; page-break-after: avoid; }
p { margin: 4pt 0 8pt; }
.marca { border-bottom: 2pt solid #287D78; margin-bottom: 10pt; padding-bottom: 7pt; }
.marca img { float: left; width: 30pt; height: auto; margin: 0 10pt 4pt 0; }
.marca p { color: #46615E; font-size: 8pt; margin: 0; }
.limpiar { clear: both; }
table { border-collapse: collapse; width: 100%; table-layout: fixed; }
th, td { padding: 3pt 5pt; border: 0.6pt solid #C6D7D5; vertical-align: top; word-wrap: break-word; }
th { background: #287D78; color: white; text-align: left; font-size: 8pt; }
td { white-space: pre-wrap; }
tbody tr:nth-child(even) { background: #F1F7F6; }
tr { page-break-inside: avoid; }
thead { display: table-header-group; }
/* Dompdf: evitar el corte entre las cabeceras y la primera fila de datos. */
thead tr { page-break-after: avoid; }
tbody tr.primera-fila { page-break-before: avoid; }
.num { text-align: right; }
.seccion { margin-bottom: 6pt; }
.compacta { page-break-inside: avoid; }
/* Solo la gráfica opcional; los documentos normales conservan las tablas originales. */
.grafica-pdf-pista { height: 7pt; background: #F1F7F6; margin-bottom: 3pt; }
.grafica-pdf-ingreso { height: 7pt; background: #287D78; }
.grafica-pdf-gasto { height: 7pt; background: #B66A5E; }
</style>
</head>
<body>
<div class="marca">
    @if(!empty($logo))<img src="{{ $logo }}" alt="">@endif
    <h1>Smart Ahorro — {{ $nombre === 'SmartAhorro-reporte' ? 'Reporte financiero' : 'Historial financiero' }}</h1>
    <p>Moneda COP · Información privada · Resultados registrados, no saldo bancario.</p>
    <div class="limpiar"></div>
</div>
@foreach($tablas as $t)
    @php
        // Las tablas anchas conservan todas las columnas; la descripción recibe más espacio.
        $anchos = match($t['nombre']) {
            'Consulta' => [30,70],
            'Resumen financiero', 'Totales historial', 'Reserva actual', 'Ahorro del periodo' => [67,33],
            'Historial' => [9,11,13,12,19,9,9,9,9],
            'Meses' => [8,9,9,18,6,10,10,10,10,10],
            'Gráfica mensual' => [16,42,42],
            'Metas actuales' => [6,17,11,10,10,12,12,10,12],
            default => [],
        };
        $esGrafica = $t['nombre'] === 'Gráfica mensual';
        $maxGrafica = 1;
        if ($esGrafica) foreach ($t['filas'] as $fila) $maxGrafica = max($maxGrafica,$fila[1],$fila[2]);
        // Las tablas de dos columnas con hasta 16 filas breves caben normalmente
        // en una página horizontal. Las tablas extensas siguen siendo divisibles.
        $compacta = count($t['filas']) <= (count($t['cabeceras']) === 2 ? 16 : 7);
        foreach($t['filas'] as $fila) {
            foreach($fila as $v) {
                if(is_string($v) && (mb_strlen($v) > 180 || substr_count($v, "\n") > 2)) $compacta = false;
            }
        }
    @endphp
    <div class="seccion{{ $compacta ? ' compacta' : '' }}">
        <h2>{{ $t['nombre'] }}</h2>
        <table>
            <thead><tr>
                @foreach($t['cabeceras'] as $i => $cab)
                    <th @if(isset($anchos[$i])) style="width:{{ $anchos[$i] }}%" @endif>{{ $cab }}</th>
                @endforeach
            </tr></thead>
            <tbody>
                @forelse($t['filas'] as $fila)
                    <tr @if($loop->first) class="primera-fila" @endif>@foreach($fila as $col => $v)<td @if(is_int($v) || is_float($v)) class="num" @endif>@if($esGrafica && $col > 0)<div class="grafica-pdf-pista"><div class="{{ $col === 1 ? 'grafica-pdf-ingreso' : 'grafica-pdf-gasto' }}" style="width:{{ number_format(100 * $v / $maxGrafica, 3, '.', '') }}%"></div></div>@endif{{ is_int($v) || is_float($v) ? number_format($v, is_int($v) ? 0 : 2, ',', '.') : $v }}</td>@endforeach</tr>
                @empty
                    <tr class="primera-fila"><td colspan="{{ count($t['cabeceras']) }}">No hay registros.</td></tr>
                @endforelse
            </tbody>
        </table>
    </div>
@endforeach
</body>
</html>
