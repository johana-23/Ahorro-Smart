<!doctype html>
<html lang="es">
  <head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    @include('partials.theme-init')
    <title>Smart Ahorro — Gestión y planificación financiera inteligente</title>
    <meta name="description" content="Administra ingresos y gastos, analiza tu situación financiera, planifica metas de ahorro, consulta reportes y recibe recomendaciones financieras orientativas." />
    <link rel="preconnect" href="https://fonts.googleapis.com" />
    <link href="https://fonts.googleapis.com/css2?family=Sora:wght@600;700;800&display=swap" rel="stylesheet" />
    <link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.7.2/css/all.min.css" />
    <link rel="stylesheet" href="{{ asset('css/theme.css') }}" />
    <link rel="stylesheet" href="{{ asset('css/layout.css') }}" />
    <style>
      h1, h2, .landing-nav-logo span { font-family: 'Sora', 'Segoe UI', sans-serif; letter-spacing: -0.02em; }
    </style>
  </head>
  <body class="landing">
    <div class="landing-fondo" aria-hidden="true"><span class="landing-mancha m1"></span><span class="landing-mancha m2"></span><span class="landing-mancha m3"></span></div>

    <div class="landing-wrap">
      <nav class="landing-nav">
        <div class="landing-nav-logo">
          <img src="{{ asset('img/logo-pagina.png') }}" alt="Smart Ahorro" />
          <span>Smart Ahorro</span>
        </div>
        <div class="landing-nav-links">
          @include('partials.theme-toggle')
          <a href="{{ route('login') }}" class="link"><i class="fa-solid fa-right-to-bracket" aria-hidden="true"></i> Iniciar sesión</a>
          <a href="{{ route('register') }}" class="btn-primario"><i class="fa-solid fa-user-plus" aria-hidden="true"></i> Crear cuenta</a>
        </div>
      </nav>

      <section class="landing-hero">
        <div>
          <h1>El ahorro no falla por falta de plata. <span class="landing-resaltado">Falla por falta de hábito.</span></h1>
          <p class="sub">
            Smart Ahorro registra tus ingresos y gastos, analiza tu situación financiera,
            calcula planes de ahorro para tus metas y apoya tu seguimiento con semáforo
            financiero, planta de ahorro y recomendaciones financieras orientativas.
          </p>
          <div class="landing-cta-group">
            <a href="{{ route('register') }}" class="btn-primario"><i class="fa-solid fa-seedling" aria-hidden="true"></i> Crear cuenta gratis</a>
            <a href="{{ route('login') }}" class="btn-secundario"><i class="fa-solid fa-right-to-bracket" aria-hidden="true"></i> Ya tengo cuenta</a>
          </div>
          <ul class="landing-iconos" aria-hidden="true">
            <li class="i-verde"><i class="fa-solid fa-wallet"></i></li>
            <li class="i-azul"><i class="fa-solid fa-chart-line"></i></li>
            <li class="i-amarillo"><i class="fa-solid fa-bullseye"></i></li>
            <li class="i-morado"><i class="fa-solid fa-traffic-light"></i></li>
            <li class="i-verde"><i class="fa-solid fa-seedling"></i></li>
            <li class="i-rojo"><i class="fa-solid fa-lightbulb"></i></li>
          </ul>
          <p class="landing-nota"><i class="fa-solid fa-shield-halved" aria-hidden="true"></i> No gestionamos tu dinero real — es una herramienta de orientación financiera.</p>
        </div>

        <div>
          <div class="landing-mockup" aria-hidden="true">
            <div class="landing-mockup-barra"><span></span><span></span><span></span></div>
            <div class="landing-mockup-cuerpo">
              <div class="landing-mockup-tarjetas">
                <div class="lm-tarjeta lm-verde"><i class="fa-solid fa-arrow-trend-up"></i><b></b><s></s></div>
                <div class="lm-tarjeta lm-rojo"><i class="fa-solid fa-arrow-trend-down"></i><b></b><s></s></div>
                <div class="lm-tarjeta lm-azul"><i class="fa-solid fa-scale-balanced"></i><b></b><s></s></div>
              </div>
              <div class="landing-mockup-fila">
                <div class="lm-panel">
                  <div class="landing-grafico">
                    <div class="landing-barra b1"></div>
                    <div class="landing-barra b2"></div>
                    <div class="landing-barra b3"></div>
                    <div class="landing-barra b4"><span class="landing-brote">🌱</span></div>
                  </div>
                </div>
                <div class="lm-panel lm-anillo-panel">
                  <div class="lm-anillo"><i class="fa-solid fa-bullseye"></i></div>
                  <b></b><s></s>
                </div>
              </div>
            </div>
            <div class="landing-flotante f1"><span class="lm-semaforo"><i></i><i></i><i></i></span></div>
            <img class="landing-ilustracion landing-ilustracion-alcancia" src="{{ asset('img/landing/alcancia.svg') }}" alt="" />
            <img class="landing-ilustracion landing-ilustracion-planta" src="{{ asset('img/landing/planta-monedas.svg') }}" alt="" />
            <div class="landing-flotante f3"><i class="fa-solid fa-lightbulb"></i></div>
          </div>
        </div>
      </section>
    </div>

    <div class="landing-wrap">
      <section class="landing-section">
        <h2><i class="fa-solid fa-route landing-h2-icono" aria-hidden="true"></i> De registrar un gasto a cumplir una meta, en tres pasos</h2>

        <div class="landing-pasos">
          <div class="landing-paso">
            <div class="landing-paso-imagen" aria-hidden="true"><img src="{{ asset('img/landing/billetera.svg') }}" alt="" /></div>
            <p class="num">Paso 1</p>
            <h3>Registra y analiza movimientos</h3>
            <p>Registra ingresos y gastos, revisa tus saldos y conoce indicadores de tu situación financiera.</p>
          </div>
          <div class="landing-paso">
            <div class="landing-paso-imagen" aria-hidden="true"><img src="{{ asset('img/landing/meta-bandera.svg') }}" alt="" /></div>
            <p class="num">Paso 2</p>
            <h3>Planifica y proyecta metas</h3>
            <p>Define monto objetivo y plazo, ajusta planes de ahorro y simula escenarios para estimar el tiempo de cumplimiento.</p>
          </div>
          <div class="landing-paso">
            <div class="landing-paso-imagen" aria-hidden="true"><img src="{{ asset('img/landing/brote.svg') }}" alt="" /></div>
            <p class="num">Paso 3</p>
            <h3>Cuida tu constancia</h3>
            <p>Tu planta de ahorro, tu semáforo financiero y las recomendaciones financieras acompañan tus hábitos de ahorro.</p>
          </div>
        </div>
      </section>

      <section class="landing-section">
        <h2><i class="fa-solid fa-star landing-h2-icono" aria-hidden="true"></i> Lo que hace distinto a Smart Ahorro</h2>
        <p class="intro">La mayoría de apps de finanzas te muestran números. Esta también te ayuda a analizarlos, planificar tus metas y sostener el hábito.</p>

        <div class="landing-features" style="margin-top:32px;">
          <div class="landing-feature">
            <div class="barra" style="background:var(--semaforo-verde);"><i class="fa-solid fa-traffic-light" aria-hidden="true"></i></div>
            <div>
              <h3>Semáforo financiero</h3>
              <p>Un vistazo te dice si tu ahorro acumulado cubre tus próximos meses de gastos: verde, amarillo o rojo, o indeterminado si falta información.</p>
            </div>
          </div>
          <div class="landing-feature">
            <div class="barra" style="background:var(--acento);"><i class="fa-solid fa-seedling" aria-hidden="true"></i></div>
            <div>
              <h3>Planta de ahorro</h3>
              <p>Aporta seguido y tu planta florece. Déjala unos días sin cuidar y se marchita — notas la falta de constancia antes de que se vuelva costumbre.</p>
            </div>
          </div>
          <div class="landing-feature">
            <div class="barra" style="background:var(--semaforo-amarillo);"><i class="fa-solid fa-bullseye" aria-hidden="true"></i></div>
            <div>
              <h3>Metas, planes y simulaciones</h3>
              <p>Calcula el aporte requerido según monto y plazo, ajusta planes de ahorro y proyecta escenarios antes de guardar cambios.</p>
            </div>
          </div>
          <div class="landing-feature">
            <div class="barra" style="background:var(--texto-principal);"><i class="fa-solid fa-chart-pie" aria-hidden="true"></i></div>
            <div>
              <h3>Reportes y recomendaciones financieras</h3>
              <p>Reportes e indicadores de tus hábitos de gasto junto con recomendaciones orientativas basadas en indicadores calculados por el sistema.</p>
            </div>
          </div>
        </div>
      </section>

      <section class="landing-cta-final">
        <div class="landing-cta-icono" aria-hidden="true"><img src="{{ asset('img/landing/alcancia.svg') }}" alt="" /></div>
        <div>
          <h2>Empieza a ahorrar con constancia</h2>
          <p>Crea tu cuenta para comenzar a organizar tus finanzas.</p>
        </div>
        <a href="{{ route('register') }}" class="btn-primario"><i class="fa-solid fa-seedling" aria-hidden="true"></i> Crear cuenta gratis</a>
      </section>

      <footer class="landing-footer">
        <span><i class="fa-solid fa-graduation-cap" aria-hidden="true"></i> Smart Ahorro — Proyecto académico, SENA · ADSO</span>
        <span>&copy; {{ date('Y') }}</span>
      </footer>
    </div>

    <script src="{{ asset('js/theme-and-currency.js') }}"></script>
  </body>
</html>
