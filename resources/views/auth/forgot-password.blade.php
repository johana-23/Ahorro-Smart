<!doctype html>
<html lang="es">
  <head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    <script>
      (() => {
        let theme = 'light';
        try {
          theme = localStorage.getItem('smart-ahorro-theme') || 'light';
        } catch (_) {
          theme = 'light';
        }
        document.documentElement.setAttribute('data-theme', theme);
      })();
    </script>
    <title>Recuperar contraseña - Smart Ahorro</title>
    <link rel="stylesheet" href="{{ asset('css/theme.css') }}" />
    <link rel="stylesheet" href="{{ asset('css/layout.css') }}" />
    <link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.7.2/css/all.min.css" />
  </head>
  <body>
    <div class="auth-theme-bar">
      <button type="button" class="theme-toggle" data-theme-toggle aria-label="Cambiar tema">
        <i class="fa-solid fa-moon" data-theme-icon aria-hidden="true"></i>
        <span data-theme-text>Modo oscuro</span>
      </button>
    </div>

    <div class="auth-shell">
      <div class="auth-panel">
        <div class="auth-box">
          <div class="auth-brand">
            <img src="{{ asset('img/logo-pagina.png') }}" alt="Logo de Smart Ahorro" />
            <h2>Smart <span>Ahorro</span></h2>
          </div>

          <h1>Recuperar contraseña</h1>
          <p class="subtitulo">Ingresa tu correo y te enviaremos un enlace para restablecerla.</p>

          @if (session('status'))
            <x-alerta tipo="exito">{{ session('status') }}</x-alerta>
          @endif

          <form method="POST" action="{{ route('password.email') }}">
            @csrf
            <div class="campo">
              <label for="email">Correo electrónico</label>
              <input type="email" id="email" name="email" placeholder="Correo electrónico" value="{{ old('email') }}"
                autocomplete="email" required />
            </div>

            @if ($errors->any())
              <x-alerta tipo="error">
                @foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach
              </x-alerta>
            @endif

            <button type="submit" class="btn-primario" style="width:100%;">Enviar enlace de recuperación</button>
          </form>

          <a href="{{ route('login') }}" class="auth-link-secundario">← Volver a iniciar sesión</a>
        </div>
      </div>

      <div class="auth-image" aria-hidden="true">
        <img src="{{ asset('img/imagen-principal.png') }}" alt="" />
      </div>
    </div>

    <script src="{{ asset('js/theme-and-currency.js') }}"></script>
  </body>
</html>