<!doctype html>
<html lang="es">
  <head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    @include('partials.theme-init')
    <title>Nueva contraseña - Smart Ahorro</title>
    <link rel="stylesheet" href="{{ asset('css/theme.css') }}" />
    <link rel="stylesheet" href="{{ asset('css/layout.css') }}" />
    <link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.7.2/css/all.min.css" />

  </head>
  <body>
    <div class="auth-theme-bar">
      @include('partials.theme-toggle')
    </div>

    <main class="auth-shell">
      <div class="auth-panel">
        <div class="auth-box">
          <div class="auth-brand">
            <img src="{{ asset('img/logo-pagina.png') }}" alt="Smart Ahorro" />
            <h2>Smart <span>Ahorro</span></h2>
          </div>

          <h1>Nueva contraseña</h1>
          <p class="subtitulo">Define tu nueva contraseña para continuar.</p>

          <form method="POST" action="{{ route('password.update') }}">
            @csrf
            <input type="hidden" name="token" value="{{ $token }}" />

            <div class="campo">
              <label for="email">Correo electrónico</label>
              <input type="email" id="email" name="email" @error('email') aria-invalid="true" aria-describedby="auth-errors" @enderror value="{{ old('email', $email) }}" required autocomplete="email" />
            </div>

            <div class="campo">
              <label for="password">Nueva contraseña</label>
              <div class="password-control">
                <input type="password" id="password" name="password" @error('password') aria-invalid="true" aria-describedby="auth-errors" @enderror placeholder="Nueva contraseña" autocomplete="new-password" required />
                <button type="button" class="btn-secundario toggle-password" data-password-toggle aria-controls="password" aria-label="Mostrar contraseña" aria-pressed="false" hidden>Mostrar</button>
              </div>
            </div>

            <div class="campo">
              <label for="password_confirmation">Confirmar contraseña</label>
              <div class="password-control">
                <input type="password" id="password_confirmation" name="password_confirmation" @error('password_confirmation') aria-invalid="true" aria-describedby="auth-errors" @enderror placeholder="Confirmar contraseña" autocomplete="new-password" required />
                <button type="button" class="btn-secundario toggle-password" data-password-toggle aria-controls="password_confirmation" aria-label="Mostrar confirmación de contraseña" aria-pressed="false" hidden>Mostrar</button>
              </div>
            </div>

            @if ($errors->any())
              <x-alerta tipo="error" id="auth-errors">
                @foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach
              </x-alerta>
            @endif

            <button type="submit" class="btn-primario" style="width:100%;">Restablecer contraseña</button>
          </form>
        </div>
      </div>

      <div class="auth-image">
        <img src="{{ asset('img/imagen-principal.png') }}" alt="Aplicación Smart ahorro" />
      </div>
    </main>

    <script src="{{ asset('js/theme-and-currency.js') }}"></script>
  </body>
</html>
