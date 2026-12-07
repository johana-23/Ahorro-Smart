<!doctype html>
<html lang="es">

<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>@yield('title', 'Smart Ahorro')</title>
  <script>
    (() => {
      const savedTheme = localStorage.getItem('smart-ahorro-theme') || 'light';
      document.documentElement.setAttribute('data-theme', savedTheme);
    })();
  </script>
  <link rel="stylesheet" href="{{ asset('css/theme.css') }}" />
  <link rel="stylesheet" href="{{ asset('css/layout.css') }}" />
  @yield('extra-css')
  <link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.7.2/css/all.min.css" />
  <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.13.1/font/bootstrap-icons.min.css" />
</head>

<body>
  <div class="dashboard">
    <aside class="sidebar" aria-label="Menú principal">
      <div class="logo">
        <img src="{{ asset('img/logo-pagina.png') }}" alt="Logo de Smart Ahorro" />
        <div>
          <h2>Smart Ahorro</h2>
          <p>Crea tu futuro, alcanza tus metas</p>
        </div>
      </div>

      <nav aria-label="Navegación del panel">
        <a href="{{ route('dashboard') }}" class="{{ request()->routeIs('dashboard') ? 'active' : '' }}"
          @if (request()->routeIs('dashboard')) aria-current="page" @endif>
          <i class="fa-solid fa-house" aria-hidden="true"></i> Dashboard
        </a>
        <a href="{{ route('perfil.edit') }}" class="{{ request()->routeIs('perfil.*') ? 'active' : '' }}"
          @if (request()->routeIs('perfil.*')) aria-current="page" @endif>
          <i class="fa-regular fa-user" aria-hidden="true"></i> Mi Perfil
        </a>
        <a href="{{ route('movimientos.index') }}"
          class="{{ request()->routeIs('movimientos.*', 'ingresos.*', 'gastos.*') ? 'active' : '' }}"
          @if (request()->routeIs('movimientos.*', 'ingresos.*', 'gastos.*')) aria-current="page" @endif>
          <i class="fa-solid fa-right-left" aria-hidden="true"></i> Movimientos
        </a>
        <a href="{{ route('metas.index') }}" class="{{ request()->routeIs('metas.*') ? 'active' : '' }}"
          @if (request()->routeIs('metas.*')) aria-current="page" @endif>
          <i class="fa-solid fa-bullseye" aria-hidden="true"></i> Metas de ahorro
        </a>
        <a href="{{ route('reportes.index') }}" class="{{ request()->routeIs('reportes.*') ? 'active' : '' }}"
          @if (request()->routeIs('reportes.*')) aria-current="page" @endif>
          <i class="fa-solid fa-chart-column" aria-hidden="true"></i> Reportes
        </a>
        <a href="{{ route('historial.index') }}" class="{{ request()->routeIs('historial.*') ? 'active' : '' }}"
          @if (request()->routeIs('historial.*')) aria-current="page" @endif>
          <i class="fa-regular fa-clock" aria-hidden="true"></i> Historial
        </a>
      </nav>
    </aside>

    <main class="content">
      <header class="header">
        <div>
          <h1>@yield('page-title')</h1>
          <p>@yield('page-subtitle')</p>
        </div>

        <div class="usuario">
          <button type="button" class="theme-toggle" data-theme-toggle aria-label="Cambiar tema">
            <i class="fa-solid fa-moon" data-theme-icon aria-hidden="true"></i>
            <span data-theme-text>Modo oscuro</span>
          </button>
          <a href="{{ route('notificaciones.index') }}"
            aria-label="Notificaciones{{ ($notificacionesNuevas ?? 0) > 0 ? ', ' . $notificacionesNuevas . ' nuevas' : '' }}"
            title="Notificaciones"
            style="color:var(--texto-principal); text-decoration:none; display:inline-flex; align-items:center; gap:4px;">
            <i class="fa-solid fa-bell" aria-hidden="true"></i>
            @if (($notificacionesNuevas ?? 0) > 0)<span class="badge badge-progreso">{{ $notificacionesNuevas }}</span>@endif
          </a>
          <div class="perfil">
            <i class="fa-solid fa-user" aria-hidden="true"></i>
            <div>
              <h3>{{ $nombreUsuario ?? 'Usuario' }}</h3>
              <form method="POST" action="{{ route('logout') }}">
                @csrf
                <button type="submit">Cerrar sesión</button>
              </form>
            </div>
          </div>
        </div>
      </header>

      @if (session('status'))
        <x-alerta tipo="exito">{{ session('status') }}</x-alerta>
      @endif

      @yield('content')
    </main>
  </div>

  <script src="{{ asset('js/theme-and-currency.js') }}"></script>
  @yield('extra-scripts')
</body>

</html>