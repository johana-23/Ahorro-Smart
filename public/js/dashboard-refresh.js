(() => {
  // El plazo procede de Spring Boot; no se calcula el estado de la planta en JS.
  const planta = document.querySelector('[data-planta-espera-ms]');
  if (!planta) return;
  const espera = Number(planta.getAttribute('data-planta-espera-ms'));
  if (!Number.isSafeInteger(espera) || espera < 1 || espera > 172800000) return;
  const limite = performance.now() + Math.max(1000, espera);
  let timer;
  let actualizando = false;
  const revisar = () => {
    clearTimeout(timer);
    if (actualizando || document.visibilityState !== 'visible') return;
    const restante = limite - performance.now();
    if (restante <= 0) {
      actualizando = true;
      window.location.reload(); // GET autenticado mediante la sesión de Laravel.
    } else {
      timer = setTimeout(revisar, Math.ceil(restante));
    }
  };
  document.addEventListener('visibilitychange', revisar);
  window.addEventListener('pageshow', revisar);
  window.addEventListener('pagehide', () => clearTimeout(timer));
  revisar();
})();
