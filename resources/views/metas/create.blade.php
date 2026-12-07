@extends('layouts.app')
@section('title', 'Nueva Meta - Smart Ahorro')
@section('page-title', 'Nueva meta de ahorro')
@section('page-subtitle', 'Define tu objetivo y el plazo para alcanzarlo.')
@section('content')
  <x-card>
    @if ($pendiente)
      <x-alerta tipo="error">La creación anterior aún no está confirmada. Reintenta con los datos originales. Si seleccionaste una imagen, puedes cargarla nuevamente.</x-alerta>
    @endif
    <form method="POST" action="{{ route('metas.store') }}" enctype="multipart/form-data">
      @csrf
      <input type="hidden" name="clave_idempotencia" value="{{ $pendiente['claveIdempotencia'] ?? old('clave_idempotencia', $clave) }}" />
      @include('metas.campos', ['meta' => null, 'crear' => true])
      <div class="campo">
        <label for="monto_inicial">Ahorro inicial ya reservado (opcional)</label>
        <small>Dinero que ya tenías separado para esta meta. No se descontará de tu saldo disponible.</small>
        <div class="currency-field"><span class="currency-prefix">$ COP</span>
          <input type="text" inputmode="decimal" data-currency-input pattern="[0-9]{1,10}([.,][0-9]{1,2})?" name="monto_inicial" id="monto_inicial" @error('monto_inicial') aria-invalid="true" aria-describedby="error-monto_inicial" @enderror value="{{ $pendiente['montoInicial'] ?? old('monto_inicial', '0') }}" @readonly((bool)$pendiente) />
        </div>
          @error('monto_inicial')<small class="campo-error" id="error-monto_inicial">{{ $message }}</small>@enderror
        <small>Sin separadores de miles, máximo dos decimales.</small>
      </div>
      <div class="campo">
        <label for="imagen">Imagen motivacional (opcional)</label>
        <small>JPG, PNG o WEBP, máximo 2 MB.</small>
        <input type="file" name="imagen" id="imagen" @error('imagen') aria-invalid="true" aria-describedby="error-imagen" @enderror accept="image/jpeg,image/png,image/webp" />
          @error('imagen')<small class="campo-error" id="error-imagen">{{ $message }}</small>@enderror
      </div>
      @if ($errors->any())
        <x-alerta tipo="error">@foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach</x-alerta>
      @endif
      <button type="submit" class="btn-gradiente">{{ $pendiente ? 'Reintentar creación' : 'Crear meta' }}</button>
      <a href="{{ route('metas.index') }}" class="btn-secundario">{{ $pendiente ? 'Volver a metas' : 'Cancelar' }}</a>
    </form>
  </x-card>
@endsection
