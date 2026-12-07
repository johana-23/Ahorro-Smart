<div class="campo">
  <label for="nombre_meta">Nombre de la meta</label>
  <input type="text" name="nombre_meta" id="nombre_meta" @error('nombre_meta') aria-invalid="true" aria-describedby="error-nombre_meta" @enderror maxlength="100" value="{{ $pendiente['nombreMeta'] ?? old('nombre_meta', $meta['nombreMeta'] ?? '') }}" placeholder="Ej. Viaje a San Andrés" required @readonly((bool)$pendiente) />
          @error('nombre_meta')<small class="campo-error" id="error-nombre_meta">{{ $message }}</small>@enderror
</div>
<div class="campo">
  <label for="monto_objetivo">Monto objetivo</label>
  <div class="currency-field"><span class="currency-prefix">$ COP</span>
    <input type="text" inputmode="decimal" data-currency-input pattern="[0-9]{1,10}([.,][0-9]{1,2})?" name="monto_objetivo" id="monto_objetivo" @error('monto_objetivo') aria-invalid="true" aria-describedby="error-monto_objetivo" @enderror value="{{ $pendiente['montoObjetivo'] ?? old('monto_objetivo', $meta['montoObjetivo'] ?? '') }}" required @readonly((bool)$pendiente) />
  </div>
          @error('monto_objetivo')<small class="campo-error" id="error-monto_objetivo">{{ $message }}</small>@enderror
  <small>Escribe sin separadores de miles, con máximo dos decimales (ej. 100000,50).</small>
</div>
<div class="campo">
  <label for="plazo_meses">Plazo (en meses)</label>
  <input type="number" min="1" max="120" name="plazo_meses" id="plazo_meses" @error('plazo_meses') aria-invalid="true" aria-describedby="error-plazo_meses" @enderror value="{{ $pendiente['plazoMeses'] ?? old('plazo_meses', $meta['plazoMeses'] ?? '') }}" required @readonly((bool)$pendiente) />
          @error('plazo_meses')<small class="campo-error" id="error-plazo_meses">{{ $message }}</small>@enderror
</div>
