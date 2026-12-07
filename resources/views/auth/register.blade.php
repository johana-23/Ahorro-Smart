<!doctype html>
<html lang="es">
  <head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    @include('partials.theme-init')
    <title>Registro - Smart Ahorro</title>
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
            <p>Crea tu futuro, alcanza tus metas</p>
          </div>

          <h1>Registro</h1>
          <p class="subtitulo">Regístrate para acceder a tu cuenta</p>

          <form method="POST" action="{{ route('register') }}">
            @csrf

            <div class="campo">
              <label for="name">Nombre</label>
              <input type="text" id="name" name="name" @error('name') aria-invalid="true" aria-describedby="auth-errors" @enderror placeholder="Nombre" value="{{ old('name') }}" required autocomplete="name" />
            </div>

            <div class="campo">
              <label for="email">Correo electrónico</label>
              <input type="email" id="email" name="email" @error('email') aria-invalid="true" aria-describedby="auth-errors" @enderror placeholder="Correo electrónico" value="{{ old('email') }}" required autocomplete="email" />
            </div>

            <div class="campo">
              <label for="password">Contraseña</label>
              <div class="password-control">
                <input type="password" id="password" name="password" @error('password') aria-invalid="true" aria-describedby="auth-errors" @enderror placeholder="Contraseña" autocomplete="new-password" required />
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

            <button type="submit" class="btn-primario" style="width:100%;">Registrarse</button>
          </form>

          <a href="{{ route('login') }}" class="auth-link-secundario">¿Ya tienes cuenta? <strong>Iniciar sesión</strong></a>
        </div>
      </div>

      <div class="auth-image">
        <img src="{{ asset('img/imagen-principal.png') }}" alt="Aplicación Smart ahorro" />
      </div>
    </main>

    <script src="{{ asset('js/theme-and-currency.js') }}"></script>
  </body>
</html>
