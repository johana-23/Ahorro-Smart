<!doctype html>
<html lang="es">

<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>@yield('title', 'Smart Ahorro')</title>
  @include('partials.theme-init')
  <link rel="stylesheet" href="{{ asset('css/theme.css') }}" />
  <link rel="stylesheet" href="{{ asset('css/layout.css') }}" />
  @yield('extra-css')
  <link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.7.2/css/all.min.css" />
  <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.13.1/font/bootstrap-icons.min.css" />
</head>

<body>
  <a class="skip-content" href="#contenido-principal">Saltar al contenido</a>
  <div class="dashboard">
    <div class="mobile-navigation" data-mobile-navigation hidden>
      <button type="button" class="menu-toggle" data-menu-toggle aria-expanded="false" aria-controls="menu-principal">
        <span aria-hidden="true">☰</span> <span>Menú</span>
      </button>
      <span class="mobile-brand">Smart Ahorro</span>
    </div>
    <aside class="sidebar" id="menu-principal">
      <div class="logo">
        <img src="{{ asset('img/logo-pagina.png') }}" alt="logo-pagina" />
        <div>
          <h2>Smart Ahorro</h2>
          <p>Crea tu futuro, alcanza tus metas</p>
        </div>
      </div>

      <nav aria-label="Navegación principal">
        <a href="{{ route('dashboard') }}" class="{{ request()->routeIs('dashboard') ? 'active' : '' }}" @if (request()->routeIs('dashboard')) aria-current="page" @endif>
          <i class="fa-solid fa-house" aria-hidden="true"></i> Dashboard
        </a>
        <a href="{{ route('perfil.edit') }}" class="{{ request()->routeIs('perfil.*') ? 'active' : '' }}" @if (request()->routeIs('perfil.*')) aria-current="page" @endif>
          <i class="fa-regular fa-user" aria-hidden="true"></i> Mi Perfil
        </a>
        <a href="{{ route('movimientos.index') }}"
          class="{{ request()->routeIs('movimientos.*', 'ingresos.*', 'gastos.*') ? 'active' : '' }}" @if (request()->routeIs('movimientos.*', 'ingresos.*', 'gastos.*')) aria-current="page" @endif>
          <i class="fa-solid fa-right-left" aria-hidden="true"></i> Movimientos
        </a>
        <a href="{{ route('metas.index') }}" class="{{ request()->routeIs('metas.*', 'planes.*') ? 'active' : '' }}" @if (request()->routeIs('metas.*', 'planes.*')) aria-current="page" @endif>
          <i class="fa-solid fa-bullseye" aria-hidden="true"></i> Metas de ahorro
        </a>
        <a href="{{ route('analisis.index') }}" class="{{ request()->routeIs('analisis.*') ? 'active' : '' }}" @if (request()->routeIs('analisis.*')) aria-current="page" @endif>
          <i class="fa-solid fa-chart-line" aria-hidden="true"></i> Análisis financiero
        </a>
        <a href="{{ route('reportes.index') }}" class="{{ request()->routeIs('reportes.*') ? 'active' : '' }}" @if (request()->routeIs('reportes.*')) aria-current="page" @endif>
          <i class="fa-solid fa-chart-column" aria-hidden="true"></i> Reportes
        </a>
        <a href="{{ route('historial.index') }}" class="{{ request()->routeIs('historial.*') ? 'active' : '' }}" @if (request()->routeIs('historial.*')) aria-current="page" @endif>
          <i class="fa-regular fa-clock" aria-hidden="true"></i> Historial
        </a>
      </nav>
    </aside>

    <main class="content" id="contenido-principal" tabindex="-1">
      <header class="header">
        <div>
          <h1>@yield('page-title')</h1>
          <p>@yield('page-subtitle')</p>
        </div>

        <div class="usuario">
          @include('partials.theme-toggle')
          <a class="header-notifications" href="{{ route('notificaciones.index') }}" aria-label="Notificaciones{{ ($notificacionesNuevas ?? 0) > 0 ? ': '.$notificacionesNuevas.' sin leer' : '' }}" title="Notificaciones"
            ><i class="fa-solid fa-bell" aria-hidden="true"></i><span>Notificaciones</span>
            @if (($notificacionesNuevas ?? 0) > 0)<span>{{ $notificacionesNuevas }}</span>@endif</a>
          <div class="perfil">
            <span class="perfil-avatar" aria-hidden="true">{{ \Illuminate\Support\Str::upper(\Illuminate\Support\Str::substr(trim($nombreUsuario ?? 'Usuario') ?: 'U', 0, 1)) }}</span>
            <div>
              @php
                $nombreEncabezado = $nombreUsuario ?? 'Usuario';
                if (\Illuminate\Support\Str::lower($nombreEncabezado) === $nombreEncabezado) {
                    $nombreEncabezado = \Illuminate\Support\Str::title($nombreEncabezado);
                }
              @endphp
              <h3>{{ $nombreEncabezado }}</h3>
              <form method="POST" action="{{ route('logout') }}">
                @csrf
                <button type="submit"><i class="fa-solid fa-arrow-right-from-bracket" aria-hidden="true"></i> Cerrar sesión</button>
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
</body>

</html>
