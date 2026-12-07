<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    @include('partials.theme-init')
    <title>@yield('codigo') · @yield('titulo') | Smart Ahorro</title>
    <link rel="stylesheet" href="{{ asset('css/theme.css') }}">
    <link rel="stylesheet" href="{{ asset('css/layout.css') }}">
</head>
<body>
    <div class="auth-theme-bar">
        @include('partials.theme-toggle')
    </div>
    <main class="auth-shell" id="contenido-principal">
        <div class="auth-panel">
            <section class="auth-box tarjeta" aria-labelledby="titulo-error">
                <p class="subtitulo">Smart Ahorro · Error @yield('codigo')</p>
                <h1 id="titulo-error">@yield('titulo')</h1>
                <p>@yield('mensaje')</p>
                <div class="finanzas-acciones">
                    <a class="btn-primario" href="{{ url('/') }}">Ir al inicio</a>
                </div>
            </section>
        </div>
    </main>
    <script src="{{ asset('js/theme-and-currency.js') }}"></script>
</body>
</html>
