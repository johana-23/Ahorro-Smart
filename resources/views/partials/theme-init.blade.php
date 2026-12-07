<script>
  (() => {
    let theme = 'light';
    try {
      if (localStorage.getItem('smart-ahorro-theme') === 'dark') theme = 'dark';
    } catch (_) {
      // El almacenamiento puede estar deshabilitado por el navegador.
    }
    document.documentElement.setAttribute('data-theme', theme);
  })();
</script>
