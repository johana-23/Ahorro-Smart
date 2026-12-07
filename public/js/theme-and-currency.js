(() => {
  const STORAGE_KEY = 'smart-ahorro-theme';
  const root = document.documentElement;
  const validTheme = (value) => value === 'dark' || value === 'light';
  const readTheme = () => {
    try { return localStorage.getItem(STORAGE_KEY); }
    catch (_) { return null; }
  };
  const updateThemeControls = (theme) => {
    const isDark = theme === 'dark';
    document.querySelectorAll('[data-theme-toggle]').forEach((btn) => {
      const icon = btn.querySelector('[data-theme-icon]');
      const text = btn.querySelector('[data-theme-text]');
      if (icon) icon.textContent = isDark ? '☀' : '☾';
      if (text) text.textContent = isDark ? 'Modo claro' : 'Modo oscuro';
      btn.setAttribute('aria-label', isDark ? 'Activar modo claro' : 'Activar modo oscuro');
      btn.hidden = false;
    });
  };
  const applyTheme = (value, persist = false) => {
    const theme = validTheme(value) ? value : 'light';
    const changed = root.getAttribute('data-theme') !== theme;
    root.setAttribute('data-theme', theme);
    if (persist) {
      try { localStorage.setItem(STORAGE_KEY, theme); } catch (_) { /* Tema local a la página. */ }
    }
    updateThemeControls(theme);
    if (changed) window.dispatchEvent(new CustomEvent('smart-ahorro-theme-changed', { detail: theme }));
  };
  const saved = readTheme();
  applyTheme(validTheme(saved) ? saved : root.getAttribute('data-theme'));
  document.querySelectorAll('[data-theme-toggle]').forEach((btn) => {
    btn.addEventListener('click', () => {
      applyTheme(root.getAttribute('data-theme') === 'dark' ? 'light' : 'dark', true);
    });
  });
  window.addEventListener('storage', (event) => {
    if (event.key === STORAGE_KEY || event.key === null) {
      applyTheme(readTheme());
    }
  });
  window.addEventListener('pageshow', () => {
    const theme = readTheme();
    if (validTheme(theme)) applyTheme(theme);
  });

  // Menú móvil no modal: sin JavaScript, la navegación permanece visible.
  const menu = document.getElementById('menu-principal');
  const toggle = document.querySelector('[data-menu-toggle]');
  const mobileBar = document.querySelector('[data-mobile-navigation]');
  if (menu && toggle && mobileBar) {
    const mobile = window.matchMedia('(max-width: 900px)');
    const setExpanded = (expanded) => {
      menu.hidden = mobile.matches && !expanded;
      toggle.setAttribute('aria-expanded', String(!menu.hidden));
    };
    const syncMenu = () => {
      const menuHadFocus = menu.contains(document.activeElement);
      const toggleHadFocus = toggle === document.activeElement;
      mobileBar.hidden = !mobile.matches;
      setExpanded(!mobile.matches);
      if (mobile.matches && menuHadFocus) toggle.focus();
      if (!mobile.matches && toggleHadFocus) menu.querySelector('a')?.focus();
    };
    syncMenu();
    mobile.addEventListener('change', syncMenu);
    toggle.addEventListener('click', () => setExpanded(menu.hidden));
    document.addEventListener('keydown', (event) => {
      if (event.key === 'Escape' && mobile.matches && !menu.hidden &&
          (menu.contains(document.activeElement) || toggle === document.activeElement)) {
        setExpanded(false);
        toggle.focus();
      }
    });
  }

  // Controles nativos: accesibles mediante teclado y sin cambiar el valor.
  document.querySelectorAll('[data-password-toggle]').forEach((button) => {
    const input = document.getElementById(button.getAttribute('aria-controls'));
    if (!input || input.type !== 'password') return;
    const field = input.id === 'password_confirmation' ? 'confirmación de contraseña' : 'contraseña';
    const update = (show) => {
      input.type = show ? 'text' : 'password';
      button.textContent = show ? 'Ocultar' : 'Mostrar';
      button.setAttribute('aria-label', `${show ? 'Ocultar' : 'Mostrar'} ${field}`);
      button.setAttribute('aria-pressed', String(show));
    };
    button.addEventListener('click', () => update(input.type === 'password'));
    input.form?.addEventListener('submit', () => update(false));
    window.addEventListener('pageshow', () => update(false));
    button.hidden = false;
  });

  // El valor editable nunca se modifica. La vista previa es solo presentación.
  // No se eliminan signos, no se redondean ni se truncan decimales.
  const formatCOP = (value) => {
    const match = /^([0-9]{1,10})(?:[.,]([0-9]{1,2}))?$/.exec(value);
    if (!match) return null;
    const integer = match[1].replace(/^0+(?=\d)/, '');
    const grouped = integer.replace(/\B(?=(\d{3})+(?!\d))/g, '.');
    return '$ ' + grouped + ',' + (match[2] || '').padEnd(2, '0') + ' COP';
  };

  document.querySelectorAll('[data-currency-input]').forEach((input, index) => {
    const preview = document.createElement('small');
    preview.className = 'currency-preview';
    // Los identificadores se generan sin reutilizar IDs de los formularios.
    let id = `cop-preview-${index}`;
    while (document.getElementById(id)) id += '-';
    preview.id = id;
    const describedBy = (input.getAttribute('aria-describedby') || '').trim();
    input.setAttribute('aria-describedby', [describedBy, id].filter(Boolean).join(' '));
    const container = input.closest('.currency-field') || input;
    container.after(preview);
    const update = () => {
      const formatted = formatCOP(input.value);
      preview.hidden = !formatted || input.validity.badInput;
      preview.textContent = preview.hidden ? '' : `Equivale a ${formatted}`;
    };
    input.addEventListener('input', update);
    input.addEventListener('change', update);
    input.form?.addEventListener('reset', () => setTimeout(update, 0));
    window.addEventListener('pageshow', update);
    update();
  });

  // Ayuda de interfaz; la API mantiene todas las validaciones del período.
  document.querySelectorAll('[data-date-range]').forEach((form) => {
    const inicio = form.querySelector('[name="inicio"]');
    const fin = form.querySelector('[name="fin"]');
    if (!inicio || !fin) return;
    const validate = () => fin.setCustomValidity(inicio.value && fin.value && inicio.value > fin.value
      ? 'La fecha final no puede ser anterior a la fecha inicial.' : '');
    [inicio, fin].forEach((field) => {
      field.addEventListener('input', validate);
      field.addEventListener('change', validate);
    });
    form.addEventListener('reset', () => setTimeout(validate, 0));
    window.addEventListener('pageshow', validate);
    validate();
  });
})();
