<!DOCTYPE html>
<html lang="es">

<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    @include('partials.theme-init')
  <title>Sesión iniciada | Smart Ahorro</title>
    <link rel="stylesheet" href="{{ asset('css/theme.css') }}" />
    <link rel="stylesheet" href="{{ asset('css/layout.css') }}" />
</head>

<body>
  <div class="auth-theme-bar">
    @include('partials.theme-toggle')
  </div>
    <main class="auth-shell">
      <div class="auth-panel">
        <div class="auth-box">
        <h1>Sesión iniciada correctamente</h1>
        <p>Tu identidad ha sido verificada por Smart Ahorro.</p>
        <p>Puedes continuar al panel de Smart Ahorro.</p>
        <p><a class="btn-primario" href="{{ route(\App\Support\NavegacionRbac::inicio(request()->attributes->get('spring_identity'))) }}">{{ \App\Support\NavegacionRbac::inicio(request()->attributes->get('spring_identity')) === 'dashboard' ? 'Ir al dashboard' : 'Continuar al panel' }}</a></p>
        <form method="POST" action="{{ route('logout') }}">
            @csrf
            <button type="submit" class="btn-secundario">Cerrar sesión</button>
        </form>
            </div>
      </div>
    </main>
  <script src="{{ asset('js/theme-and-currency.js') }}"></script>
</body>

</html>
