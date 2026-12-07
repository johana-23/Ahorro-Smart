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
  <title>Sesión iniciada | Smart Ahorro</title>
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
      <main class="auth-box">
        <h1>Sesión iniciada correctamente</h1>
        <p class="subtitulo">Tu identidad ha sido verificada por Smart Ahorro.</p>
        <p style="color:var(--texto-secundario); margin-bottom:20px;">Los módulos financieros permanecen temporalmente aislados durante la migración.</p>
        <form method="POST" action="{{ route('logout') }}">
          @csrf
          <button type="submit" class="btn-primario" style="width:100%;">Cerrar sesión</button>
        </form>
      </main>
    </div>
  </div>
  <script src="{{ asset('js/theme-and-currency.js') }}"></script>
</body>

</html>