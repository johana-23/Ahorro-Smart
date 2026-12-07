        <p><strong>Operación:</strong> {{ ucfirst($pendiente['accion']) }} @if(isset($pendiente['datos']['monto'])) · {{ $dinero($pendiente['datos']['monto']) }} @endif</p>
        @if(isset($pendiente['datos']['devolverAportes'])) <p>{{ $pendiente['datos']['devolverAportes'] ? 'Devolver aportes netos' : 'Conservar fondos' }}</p> @endif
        @if(isset($pendiente['datos']['cuotaId'])) <p>Cuota #{{ $pendiente['datos']['cuotaId'] }}</p> @endif
        @if(isset($pendiente['datos']['operacion'])) <p>Tipo de ajuste: {{ $pendiente['datos']['operacion'] }}</p> @endif
        @if(isset($pendiente['datos']['motivo'])) <p>Motivo: {{ $pendiente['datos']['motivo'] }}</p> @endif
        @if(isset($pendiente['datos']['descripcion'])) <p>Descripción: {{ $pendiente['datos']['descripcion'] }}</p> @endif
        @if(isset($pendiente['origen'])) <p>Movimiento original #{{ $pendiente['origen'] }}</p> @endif
        <p>Se enviará exactamente la misma solicitud, no un nuevo movimiento.</p>
        <form method="POST" action="{{ route('metas.aportes.reintentar',$id) }}">@csrf <button type="submit" class="btn-gradiente">Reintentar confirmación</button></form>
