<div class="campo">
  <label for="nombre_meta"><span class="meta-campo-icono meta-icono-nombre" aria-hidden="true"><i class="fa-solid fa-bullseye"></i></span> Nombre de la meta</label>
  <input type="text" name="nombre_meta" id="nombre_meta" @error('nombre_meta') aria-invalid="true" aria-describedby="error-nombre_meta" @enderror maxlength="100" value="{{ $pendiente['nombreMeta'] ?? old('nombre_meta', $meta['nombreMeta'] ?? '') }}" placeholder="Ej. Viaje a San Andrés" required @readonly((bool)$pendiente) />
          @error('nombre_meta')<small class="campo-error" id="error-nombre_meta">{{ $message }}</small>@enderror
  @if (($crear ?? false) && !$pendiente)
    {{-- Atajos visuales: solo escriben el nombre en el campo desde el navegador. --}}
    <div class="meta-atajos" data-meta-atajos>
      <button type="button" class="meta-atajo" data-rellenar="nombre_meta" data-valor="Viaje"><span aria-hidden="true">✈️</span> Viaje</button>
      <button type="button" class="meta-atajo" data-rellenar="nombre_meta" data-valor="Auto"><span aria-hidden="true">🚗</span> Auto</button>
      <button type="button" class="meta-atajo" data-rellenar="nombre_meta" data-valor="Casa"><span aria-hidden="true">🏠</span> Casa</button>
      <button type="button" class="meta-atajo" data-rellenar="nombre_meta" data-valor="Estudio"><span aria-hidden="true">🎓</span> Estudio</button>
      <button type="button" class="meta-atajo" data-rellenar="nombre_meta" data-valor="Emergencias"><span aria-hidden="true">🌱</span> Emergencias</button>
    </div>
  @endif
</div>
<div class="campo">
  <label for="monto_objetivo"><span class="meta-campo-icono meta-icono-monto" aria-hidden="true"><i class="fa-solid fa-sack-dollar"></i></span> Monto objetivo</label>
  <div class="currency-field"><span class="currency-prefix">$ COP</span>
    <input type="text" inputmode="decimal" data-currency-input pattern="[0-9]{1,10}([.,][0-9]{1,2})?" name="monto_objetivo" id="monto_objetivo" @error('monto_objetivo') aria-invalid="true" aria-describedby="error-monto_objetivo" @enderror value="{{ $pendiente['montoObjetivo'] ?? old('monto_objetivo', $meta['montoObjetivo'] ?? '') }}" required @readonly((bool)$pendiente) />
  </div>
          @error('monto_objetivo')<small class="campo-error" id="error-monto_objetivo">{{ $message }}</small>@enderror
  <small class="meta-ayuda">Escribe sin separadores de miles, con máximo dos decimales (ej. 100000,50).</small>
</div>
<div class="campo">
  <label for="plazo_meses"><span class="meta-campo-icono meta-icono-plazo" aria-hidden="true"><i class="fa-regular fa-calendar-days"></i></span> Plazo (en meses)</label>
  <div class="meta-plazo">
  <i class="fa-regular fa-calendar" aria-hidden="true"></i>
  <input type="number" min="1" max="120" name="plazo_meses" id="plazo_meses" @error('plazo_meses') aria-invalid="true" aria-describedby="error-plazo_meses" @enderror value="{{ $pendiente['plazoMeses'] ?? old('plazo_meses', $meta['plazoMeses'] ?? '') }}" required @readonly((bool)$pendiente) />
  @if (!$pendiente)
    <button type="button" class="meta-paso" data-paso="-1" data-campo="plazo_meses" aria-label="Restar un mes"><i class="fa-solid fa-minus" aria-hidden="true"></i></button>
    <button type="button" class="meta-paso" data-paso="1" data-campo="plazo_meses" aria-label="Sumar un mes"><i class="fa-solid fa-plus" aria-hidden="true"></i></button>
  @endif
  </div>
          @error('plazo_meses')<small class="campo-error" id="error-plazo_meses">{{ $message }}</small>@enderror
  @if (!$pendiente)
    <div class="meta-atajos">
      @foreach ([3, 6, 12, 24] as $meses)
        <button type="button" class="meta-atajo" data-rellenar="plazo_meses" data-valor="{{ $meses }}">{{ $meses }} meses</button>
      @endforeach
    </div>
  @endif
</div>
@once
<script>
  // Ayudas de interfaz: solo completan campos en el navegador; el servidor valida igual que antes.
  document.addEventListener('click', (evento) => {
    const atajo = evento.target.closest('[data-rellenar]');
    const paso = evento.target.closest('[data-paso]');
    const boton = atajo || paso;
    if (!boton) return;
    const campo = document.getElementById(boton.dataset.rellenar || boton.dataset.campo);
    if (!campo || campo.readOnly || campo.disabled) return;
    if (atajo) {
      campo.value = atajo.dataset.valor;
    } else {
      const minimo = Number(campo.min || 1), maximo = Number(campo.max || 120);
      const actual = Number(campo.value) || 0;
      campo.value = Math.min(maximo, Math.max(minimo, actual + Number(paso.dataset.paso)));
    }
    campo.dispatchEvent(new Event('input', { bubbles: true }));
    campo.focus();
  });
</script>
@endonce
