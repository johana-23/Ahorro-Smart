<!doctype html>
<html lang="es">
  <head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1" />
    <script>
      document.documentElement.setAttribute('data-theme', localStorage.getItem('smart-ahorro-theme') || 'light');
    </script>
    <title>Sesión iniciada | Smart Ahorro</title>
    <link rel="stylesheet" href="{{ asset('css/theme.css') }}" />
    <link rel="stylesheet" href="{{ asset('css/layout.css') }}" />
    <link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.7.2/css/all.min.css" />
  </head>
  <body>
    <div class="auth-theme-bar">
      <button type="button" class="theme-toggle" data-theme-toggle aria-label="Cambiar tema">
        <i class="fa-solid fa-moon" data-theme-icon></i>
        <span data-theme-text>Modo oscuro</span>
      </button>
    </div>

    <div class="auth-shell">
      <main class="auth-panel">
        <div class="auth-box">
          <div class="auth-brand">
            <img src="{{ asset('img/logo-pagina.png') }}" alt="logo-pagina" />
            <h2>Smart <span>Ahorro</span></h2>
          </div>

          <x-card>
            <h1 style="font-size:22px; margin-bottom:8px;">Sesión iniciada correctamente</h1>
            <p class="subtitulo" style="margin-bottom:12px;">Tu identidad ha sido verificada por Smart Ahorro.</p>
            <p style="font-size:14px; color:var(--texto-secundario); margin:0 0 20px 0;">
              Los módulos financieros permanecen temporalmente aislados durante la migración.
            </p>
            <form method="POST" action="{{ route('logout') }}">
              @csrf
              <button type="submit" class="btn-primario" style="width:100%;">Cerrar sesión</button>
            </form>
          </x-card>
        </div>
      </main>
    </div>

    <script src="{{ asset('js/theme-and-currency.js') }}"></script>
  </body>
</html>