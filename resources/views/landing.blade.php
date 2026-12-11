<!doctype html>
<html lang="es">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  @include('partials.theme-init')
  <title>Smart Ahorro — Gestión y planificación financiera inteligente</title>
  <meta name="description" content="Organiza ingresos y gastos, analiza tus finanzas, planifica metas y cultiva tu hábito de ahorro." />
  <link rel="stylesheet" href="{{ asset('css/theme.css') }}" />
  <link rel="stylesheet" href="{{ asset('css/layout.css') }}" />
  <link rel="stylesheet" href="{{ asset('css/landing-premium.css') }}" />
</head>
<body class="landing lp">
  <a class="skip-content" href="#inicio">Saltar al contenido</a>
  <header class="lp-wrap lp-header">
    <nav class="lp-nav" aria-label="Navegación principal">
      <a class="lp-brand" href="#inicio"><img src="{{ asset('img/logo-pagina.png') }}" width="44" height="44" alt="" /><span>Smart<span>Ahorro</span></span></a>
      <div class="lp-nav-links"><a href="#beneficios">Beneficios</a><a href="#como-funciona">Cómo funciona</a></div>
      <div class="lp-nav-actions">
        @include('partials.theme-toggle')
        <a class="lp-login" href="{{ route('login') }}">Iniciar sesión</a>
        <a class="lp-button lp-primary" href="{{ route('register') }}">Crear cuenta <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h14m-6-6 6 6-6 6"/></svg></a>
      </div>
    </nav>
  </header>
  <main id="inicio" class="lp-wrap">
    <section class="lp-hero" aria-labelledby="lp-titulo">
      <div class="lp-hero-copy">
        <span class="lp-kicker"><span></span> TU BIENESTAR FINANCIERO EMPIEZA AQUÍ</span>
        <h1 id="lp-titulo">Pequeños hábitos.<br><span>Grandes metas.</span></h1>
        <p class="lp-lead">Toma el control de tus finanzas, descubre a dónde va tu dinero y convierte tus metas en un plan de ahorro que puedas seguir.</p>
        <div class="lp-actions">
          <a class="lp-button lp-primary" href="{{ route('register') }}">Crear cuenta gratis <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h14m-6-6 6 6-6 6"/></svg></a>
          <a class="lp-button lp-secondary" href="{{ route('login') }}">Ya tengo cuenta</a>
        </div>
        <p class="lp-note"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 22s8-4 8-11V5l-8-3-8 3v6c0 7 8 11 8 11Z M9 12l2 2 4-4"/></svg> Herramienta de orientación financiera. No gestionamos tu dinero real.</p>
      </div>
      <figure class="lp-preview" aria-label="Vista ilustrativa de un resumen financiero con datos de ejemplo">
        <div class="lp-preview-top"><div><span class="lp-preview-label">MI ESPACIO FINANCIERO</span><h2>Tu dinero, en equilibrio</h2></div><span class="lp-preview-avatar" aria-hidden="true">SA</span></div>
        <div class="lp-balance"><div><span>Saldo disponible</span><strong>$2.450.000</strong><small>COP · Ejemplo ilustrativo</small></div><svg viewBox="0 0 24 24" aria-hidden="true"><rect x="3" y="5" width="18" height="14" rx="3"/><path d="M21 10h-5a2 2 0 0 0 0 4h5m-5-2h.01"/></svg></div>
        <div class="lp-metrics"><div><span><i class="lp-dot lp-income"></i> Ingresos</span><strong>$3.800.000</strong></div><div><span><i class="lp-dot lp-expense"></i> Gastos</span><strong>$1.350.000</strong></div></div>
        <div class="lp-chart"><div class="lp-chart-heading"><strong>Actividad financiera</strong><small>Ejemplo mensual</small></div>
          <svg class="lp-chart-svg" viewBox="0 0 320 126" role="img" aria-label="Gráfica ilustrativa de ingresos y gastos de seis meses">
            <g class="lp-gridlines"><path d="M12 15H308M12 43H308M12 71H308M12 99H308"/></g>
            <g class="lp-chart-income"><rect x="25" y="55" width="12" height="44" rx="3"/><rect x="73" y="39" width="12" height="60" rx="3"/><rect x="121" y="46" width="12" height="53" rx="3"/><rect x="169" y="26" width="12" height="73" rx="3"/><rect x="217" y="33" width="12" height="66" rx="3"/><rect x="265" y="17" width="12" height="82" rx="3"/></g>
            <g class="lp-chart-expense"><rect x="40" y="72" width="12" height="27" rx="3"/><rect x="88" y="62" width="12" height="37" rx="3"/><rect x="136" y="60" width="12" height="39" rx="3"/><rect x="184" y="69" width="12" height="30" rx="3"/><rect x="232" y="59" width="12" height="40" rx="3"/><rect x="280" y="71" width="12" height="28" rx="3"/></g>
            <g class="lp-chart-labels" text-anchor="middle"><text x="39" y="119">Jul</text><text x="87" y="119">Ago</text><text x="135" y="119">Sep</text><text x="183" y="119">Oct</text><text x="231" y="119">Nov</text><text x="279" y="119">Dic</text></g>
          </svg>
        </div>
        <div class="lp-preview-bottom"><div class="lp-goal"><svg viewBox="0 0 60 60" role="img" aria-label="Meta ilustrativa completada al 68 por ciento"><circle cx="30" cy="30" r="24" class="lp-ring-track"/><circle cx="30" cy="30" r="24" pathLength="100" stroke-dasharray="68 100" class="lp-ring" transform="rotate(-90 30 30)"/><text x="30" y="34" text-anchor="middle">68%</text></svg><div><strong>Mi próxima meta</strong><small>Fondo de emergencia</small></div></div><div class="lp-plant"><img src="{{ asset('img/planta/floreciendo.svg') }}" width="62" height="62" alt=""/><div><strong>¡Floreciendo!</strong><small>Planta de ahorro</small></div></div></div>
        <figcaption>Vista conceptual · Los valores no corresponden a una cuenta real.</figcaption>
      </figure>
    </section>
    <section id="beneficios" class="lp-section" aria-labelledby="lp-beneficios">
      <div class="lp-section-heading"><span class="lp-eyebrow">TODO EN UN LUGAR</span><h2 id="lp-beneficios">Entiende, planifica y crece.</h2><p>Herramientas visuales para tomar decisiones más conscientes, a tu ritmo.</p></div>
      <div class="lp-bento">
        <article class="lp-feature lp-feature-wide"><div class="lp-feature-icon"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3 3v18h18M7 15l4-5 4 3 5-7m-4 0h4v4"/></svg></div><div><h3>Reportes y recomendaciones financieras</h3><p>Visualiza ingresos, gastos y saldos. Identifica patrones con análisis e indicadores y consulta recomendaciones orientativas.</p></div><div class="lp-mini-bars" aria-hidden="true"><span></span><span></span><span></span><span></span><span></span><span></span></div></article>
        <article class="lp-feature lp-violet"><div class="lp-feature-icon"><svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r="1"/></svg></div><h3>Metas, planes y simulaciones</h3><p>Define tu objetivo, ajusta tus aportes y proyecta cuándo podrías alcanzarlo.</p><div class="lp-mini-progress" aria-hidden="true"><span></span></div></article>
        <article class="lp-feature"><div class="lp-feature-icon"><svg viewBox="0 0 24 24" aria-hidden="true"><rect x="7" y="2" width="10" height="20" rx="4"/><circle cx="12" cy="7" r="1.5"/><circle cx="12" cy="12" r="1.5"/><circle cx="12" cy="17" r="1.5"/></svg></div><h3>Semáforo financiero</h3><p>Consulta si tu ahorro acumulado cubre tus próximos meses de gastos. Si faltan datos, el estado será indeterminado.</p><div class="lp-traffic" aria-hidden="true"><i></i><i></i><i></i></div></article>
        <article class="lp-feature lp-feature-wide lp-growing"><div class="lp-feature-icon"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 22v-9M12 16C4 16 2 11 3 6c6 0 9 4 9 10ZM12 13c0-6 4-10 9-10 1 7-3 10-9 10Z"/></svg></div><div><h3>Planta de ahorro</h3><p>Tu constancia se refleja en una planta que crece y cambia con tus hábitos. Cada aporte cuenta.</p></div><img class="lp-feature-plant" src="{{ asset('img/planta/floreciendo.svg') }}" width="110" height="110" loading="lazy" alt=""/></article>
      </div>
    </section>
    <section id="como-funciona" class="lp-section" aria-labelledby="lp-pasos">
      <div class="lp-section-heading"><span class="lp-eyebrow">EMPIEZA A TU RITMO</span><h2 id="lp-pasos">Tres pasos hacia tus metas.</h2></div>
      <div class="lp-steps">
        <article><div class="lp-step-top"><span>01</span><img src="{{ asset('img/landing/billetera.svg') }}" width="76" height="76" loading="lazy" alt=""/></div><h3>Registra tus movimientos</h3><p>Organiza tus ingresos y gastos para conocer tu saldo.</p></article>
        <article><div class="lp-step-top"><span>02</span><img src="{{ asset('img/landing/meta-bandera.svg') }}" width="76" height="76" loading="lazy" alt=""/></div><h3>Planifica tus metas</h3><p>Elige un monto, un plazo y un plan de ahorro ajustable.</p></article>
        <article><div class="lp-step-top"><span>03</span><img src="{{ asset('img/landing/brote.svg') }}" width="76" height="76" loading="lazy" alt=""/></div><h3>Cultiva la constancia</h3><p>Sigue tus aportes, tu planta y tus indicadores financieros.</p></article>
      </div>
    </section>
    <section class="lp-final"><div><span>EL SIGUIENTE PASO ES TUYO</span><h2>Tu futuro empieza con una decisión.</h2><p>Empieza a organizar tus finanzas hoy, sin complicaciones.</p></div><a class="lp-button lp-final-button" href="{{ route('register') }}">Crear cuenta gratis <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h14m-6-6 6 6-6 6"/></svg></a></section>
  </main>
  <footer class="lp-wrap lp-footer"><span>Smart Ahorro · Proyecto académico SENA · ADSO</span><span>&copy; {{ date('Y') }}</span></footer>
  <script src="{{ asset('js/theme-and-currency.js') }}"></script>
</body>
</html>
