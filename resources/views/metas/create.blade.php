@extends('layouts.app')
@section('title', 'Nueva Meta - Smart Ahorro')
@section('page-title', 'Nueva meta de ahorro')
@section('page-subtitle', 'Define tu objetivo y el plazo para alcanzarlo.')
@section('content')
  <x-card class="meta-formulario-tarjeta">
    <div class="meta-formulario-encabezado">
      <h3>Formulario de meta</h3>
      <span class="meta-formulario-pastilla"><i class="fa-solid fa-bullseye" aria-hidden="true"></i> Crear objetivo de ahorro</span>
    </div>
    @if ($pendiente)
      <x-alerta tipo="error">La creación anterior aún no está confirmada. Reintenta con los datos originales. Si seleccionaste una imagen, puedes cargarla nuevamente.</x-alerta>
    @endif
    <form method="POST" action="{{ route('metas.store') }}" enctype="multipart/form-data" class="meta-form">
      @csrf
      <input type="hidden" name="clave_idempotencia" value="{{ $pendiente['claveIdempotencia'] ?? old('clave_idempotencia', $clave) }}" />
      @include('metas.campos', ['meta' => null, 'crear' => true])
      <div class="campo">
        <label for="monto_inicial"><span class="meta-campo-icono meta-icono-inicial" aria-hidden="true"><i class="fa-solid fa-piggy-bank"></i></span> Ahorro inicial ya reservado (opcional)</label>
        <small class="meta-ayuda">Dinero que ya tenías separado para esta meta. No se descontará de tu saldo disponible.</small>
        <div class="currency-field"><span class="currency-prefix">$ COP</span>
          <input type="text" inputmode="decimal" data-currency-input pattern="[0-9]{1,10}([.,][0-9]{1,2})?" name="monto_inicial" id="monto_inicial" @error('monto_inicial') aria-invalid="true" aria-describedby="error-monto_inicial" @enderror value="{{ $pendiente['montoInicial'] ?? old('monto_inicial', '0') }}" @readonly((bool)$pendiente) />
        </div>
          @error('monto_inicial')<small class="campo-error" id="error-monto_inicial">{{ $message }}</small>@enderror
        <small class="meta-ayuda">Sin separadores de miles, máximo dos decimales.</small>
      </div>
      <div class="campo">
        <label for="imagen"><span class="meta-campo-icono meta-icono-imagen" aria-hidden="true"><i class="fa-regular fa-image"></i></span> Imagen motivacional (opcional)</label>
        <div class="meta-imagen-zona">
          <div class="meta-imagen-datos">
            <input type="file" name="imagen" id="imagen" @error('imagen') aria-invalid="true" aria-describedby="error-imagen" @enderror accept="image/jpeg,image/png,image/webp" data-vista-previa="vista-previa-imagen" />
            <small>JPG, PNG o WEBP, máximo 2 MB.</small>
          </div>
          <span class="meta-imagen-vista" id="vista-previa-imagen" aria-hidden="true"><i class="fa-regular fa-image"></i></span>
        </div>
          @error('imagen')<small class="campo-error" id="error-imagen">{{ $message }}</small>@enderror
      </div>
      @if ($errors->any())
        <x-alerta tipo="error">@foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach</x-alerta>
      @endif
      <div class="meta-form-acciones">
      <button type="submit" class="btn-gradiente"><i class="fa-solid fa-bullseye" aria-hidden="true"></i> {{ $pendiente ? 'Reintentar creación' : 'Crear meta' }}</button>
      <a href="{{ route('metas.index') }}" class="btn-secundario"><i class="fa-solid fa-xmark" aria-hidden="true"></i> {{ $pendiente ? 'Volver a metas' : 'Cancelar' }}</a>
      </div>
    </form>
  </x-card>
  <script>
    // Vista previa local de la imagen elegida; no cambia lo que se envía.
    document.querySelectorAll('[data-vista-previa]').forEach((entrada) => {
      const destino = document.getElementById(entrada.dataset.vistaPrevia);
      entrada.addEventListener('change', () => {
        const archivo = entrada.files && entrada.files[0];
        if (!destino || !archivo || !archivo.type.startsWith('image/')) return;
        const url = URL.createObjectURL(archivo);
        destino.innerHTML = '';
        const img = document.createElement('img');
        img.src = url; img.alt = '';
        img.onload = () => URL.revokeObjectURL(url);
        destino.appendChild(img);
      });
    });
  </script>
@endsection
