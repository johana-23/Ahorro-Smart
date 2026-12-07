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
    <title>Registro - Smart Ahorro</title>
    <link rel="stylesheet" href="{{ asset('css/theme.css') }}" />
    <link rel="stylesheet" href="{{ asset('css/layout.css') }}" />
    <link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.7.2/css/all.min.css" />
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.13.1/font/bootstrap-icons.min.css" />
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
            <p>Crea tu futuro, alcanza tus metas</p>
          </div>

          <h1>Registro</h1>
          <p class="subtitulo">Regístrate para acceder a tu cuenta</p>

          <form method="POST" action="{{ route('register') }}">
            @csrf

            <div class="campo">
              <label for="name">Nombre</label>
              <input type="text" id="name" name="name" placeholder="Nombre" value="{{ old('name') }}" required autocomplete="name" />
            </div>

            <div class="campo">
              <label for="email">Correo electrónico</label>
              <input type="email" id="email" name="email" placeholder="Correo electrónico" value="{{ old('email') }}" required autocomplete="email" />
            </div>

            <div class="campo campo-password">
              <label for="password">Contraseña</label>
              <input type="password" id="password" name="password" placeholder="Contraseña" autocomplete="new-password" required />
              <i class="bi bi-eye-fill toggle-password" data-target="password" role="button" tabindex="0"
                aria-label="Mostrar contraseña" aria-pressed="false"></i>
            </div>

            <div class="campo campo-password">
              <label for="password_confirmation">Confirmar contraseña</label>
              <input type="password" id="password_confirmation" name="password_confirmation" placeholder="Confirmar contraseña" autocomplete="new-password" required />
              <i class="bi bi-eye-fill toggle-password" data-target="password_confirmation" role="button" tabindex="0"
                aria-label="Mostrar confirmación de contraseña" aria-pressed="false"></i>
            </div>

            @if ($errors->any())
              <x-alerta tipo="error">
                @foreach ($errors->all() as $error) {{ $error }}<br /> @endforeach
              </x-alerta>
            @endif

            <button type="submit" class="btn-primario" style="width:100%;">Registrarse</button>
          </form>

          <a href="{{ route('login') }}" class="auth-link-secundario">¿Ya tienes cuenta? <strong>Iniciar sesión</strong></a>
        </div>
      </div>

      <div class="auth-image" aria-hidden="true">
        <img src="{{ asset('img/imagen-principal.png') }}" alt="" />
      </div>
    </div>

    <script src="{{ asset('js/theme-and-currency.js') }}"></script>
    <script>
      document.querySelectorAll('.toggle-password').forEach((icon) => {
        const toggleVisibility = () => {
          const input = document.getElementById(icon.dataset.target);
          if (!input) return;
          const showing = input.type === 'text';
          input.type = showing ? 'password' : 'text';
          icon.classList.toggle('bi-eye-fill', showing);
          icon.classList.toggle('bi-eye-slash-fill', !showing);
          icon.setAttribute('aria-pressed', String(!showing));
          icon.setAttribute('aria-label', !showing ? 'Ocultar contraseña' : 'Mostrar contraseña');
        };
        icon.addEventListener('click', toggleVisibility);
        icon.addEventListener('keydown', (e) => {
          if (e.key === 'Enter' || e.key === ' ') {
            e.preventDefault();
            toggleVisibility();
          }
        });
      });
    </script>
  </body>
</html>