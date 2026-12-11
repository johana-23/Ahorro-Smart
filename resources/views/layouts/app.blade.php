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

<body class="sa-shell">
  <a class="skip-content" href="#contenido-principal">Saltar al contenido</a>
  <div class="dashboard">
    <div class="mobile-navigation" data-mobile-navigation hidden>
      <button type="button" class="menu-toggle" data-menu-toggle aria-expanded="false" aria-controls="menu-principal">
        <svg class="sa-menu-icon" aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M4 6h16M4 12h12M4 18h16"/></svg> <span>Menú</span>
      </button>
      <span class="mobile-brand"><img src="{{ asset('img/logo-pagina.png') }}" alt="" /> Smart Ahorro</span>
    </div>
    <aside class="sidebar" id="menu-principal">
      <div class="logo">
        <img src="{{ asset('img/logo-pagina.png') }}" alt="" />
        <div>
          <h2>Smart Ahorro</h2>
          <p>Crea tu futuro, alcanza tus metas</p>
        </div>
      </div>

      @php
        $identidadNavegacion = request()->attributes->get('spring_identity');
      @endphp
      <p class="sa-nav-label" aria-hidden="true">Explorar</p>
      <nav aria-label="Navegación principal">
        @foreach (\App\Support\NavegacionRbac::menu($identidadNavegacion) as $opcion)
          <a href="{{ route($opcion['ruta']) }}" data-rbac-route="{{ $opcion['ruta'] }}"
            class="{{ request()->routeIs(...$opcion['patrones']) ? 'active' : '' }}" @if(request()->routeIs(...$opcion['patrones'])) aria-current="page" @endif>
            <i class="{{ $opcion['icono'] }}" aria-hidden="true"></i> <span>{{ $opcion['texto'] }}</span>
          </a>
        @endforeach
      </nav>
    </aside>

    <main class="content" id="contenido-principal" tabindex="-1">
      <header class="header">
        <div class="sa-header-heading">
          <span class="sa-header-kicker" aria-hidden="true">Smart Ahorro</span>
          <h1>@yield('page-title')</h1>
          <p>@yield('page-subtitle')</p>
        </div>

        <div class="usuario">
          @include('partials.theme-toggle')
          @if(\App\Support\NavegacionRbac::permite($identidadNavegacion, 'FIN_NOTIFICACIONES'))
          <a class="header-notifications" href="{{ route('notificaciones.index') }}" aria-label="Notificaciones{{ ($notificacionesNuevas ?? 0) > 0 ? ': '.$notificacionesNuevas.' sin leer' : '' }}" title="Notificaciones"
            ><i class="fa-solid fa-bell" aria-hidden="true"></i><span>Notificaciones</span>
            @if (($notificacionesNuevas ?? 0) > 0)<span>{{ $notificacionesNuevas }}</span>@endif</a>
          @endif
          <div class="perfil">
            <span class="perfil-avatar" aria-hidden="true">{{ \Illuminate\Support\Str::upper(\Illuminate\Support\Str::substr(trim($nombreUsuario ?? ($identidadNavegacion['nombre'] ?? 'Usuario')) ?: 'U', 0, 1)) }}</span>
            <div>
              @php
                $nombreEncabezado = $nombreUsuario ?? ($identidadNavegacion['nombre'] ?? 'Usuario');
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
