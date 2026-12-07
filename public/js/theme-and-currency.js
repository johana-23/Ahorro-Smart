(() => {
  const STORAGE_KEY = 'smart-ahorro-theme';
  const root = document.documentElement;

  const updateThemeControls = (theme) => {
    const isDark = theme === 'dark';
    document.querySelectorAll('[data-theme-toggle]').forEach((btn) => {
      const icon = btn.querySelector('[data-theme-icon]');
      const text = btn.querySelector('[data-theme-text]');
      if (icon) {
        icon.className = isDark ? 'fa-solid fa-sun' : 'fa-solid fa-moon';
        icon.setAttribute('aria-hidden', 'true');
      }
      if (text) {
        text.textContent = isDark ? 'Modo claro' : 'Modo oscuro';
      }
      btn.setAttribute('aria-label', isDark ? 'Activar modo claro' : 'Activar modo oscuro');
      btn.setAttribute('aria-pressed', String(isDark));
    });
  };

  const applyTheme = (theme, persist = true) => {
    root.setAttribute('data-theme', theme);
    if (persist) {
      try {
        localStorage.setItem(STORAGE_KEY, theme);
      } catch (_) {
        // Ignorar errores de almacenamiento restringido en modo privado
      }
    }
    updateThemeControls(theme);
    window.dispatchEvent(new CustomEvent('smart-ahorro-theme-changed', { detail: theme }));
  };

  let storedTheme = null;
  try {
    storedTheme = localStorage.getItem(STORAGE_KEY);
  } catch (_) {
    storedTheme = null;
  }

  const initialTheme = root.getAttribute('data-theme') || storedTheme || 'light';
  updateThemeControls(initialTheme);

  document.querySelectorAll('[data-theme-toggle]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const nextTheme = root.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
      applyTheme(nextTheme, true);
    });
  });

  window.addEventListener('storage', (event) => {
    if (event.key === STORAGE_KEY && (event.newValue === 'light' || event.newValue === 'dark')) {
      applyTheme(event.newValue, false);
    }
  });

  const parseAmount = (value) => {
    let clean = String(value ?? '').replace(/[^0-9.,]/g, '');
    if (!clean) return '';

    if (clean.includes(',')) {
      clean = clean.replace(/\./g, '').replace(',', '.');
    } else if (clean.includes('.')) {
      const parts = clean.split('.');
      const lastPart = parts[parts.length - 1];
      if (parts.length === 2 && lastPart.length <= 2 && lastPart.length > 0 && parts[0].length <= 3) {
        clean = parts[0] + '.' + lastPart;
      } else if (parts.length > 2 || lastPart.length === 3) {
        clean = parts.join('');
      } else if (lastPart.length <= 2) {
        clean = parts.slice(0, -1).join('') + '.' + lastPart;
      } else {
        clean = parts.join('');
      }
    }

    const numericParts = clean.split('.');
    if (numericParts.length > 2) {
      clean = numericParts[0] + '.' + numericParts.slice(1).join('');
    }
    return clean;
  };

  const formatCOP = (value) => {
    const clean = parseAmount(value);
    if (!clean || clean === '.') return '';
    const [integerPart, decimalPart] = clean.split('.');
    const cleanInt = (integerPart || '0').replace(/^0+(?=\d)/, '');
    const grouped = cleanInt.replace(/\B(?=(\d{3})+(?!\d))/g, '.');
    if (decimalPart !== undefined && decimalPart.length > 0 && Number(decimalPart) > 0) {
      return grouped + ',' + decimalPart.slice(0, 2);
    }
    return grouped;
  };

  const formatWhileTyping = (rawInput) => {
    const raw = String(rawInput ?? '').replace(/[^0-9.,]/g, '');
    const hasComma = raw.endsWith(',');
    if (hasComma) {
      const base = formatCOP(raw.slice(0, -1));
      return (base || '0') + ',';
    }
    if (raw.includes(',')) {
      const [intRaw, decRaw] = raw.split(',');
      const formattedInt = formatCOP(intRaw) || '0';
      return formattedInt + ',' + decRaw.replace(/[^0-9]/g, '').slice(0, 2);
    }
    return formatCOP(raw);
  };

  document.querySelectorAll('[data-currency-input]').forEach((input) => {
    input.type = 'text';
    input.inputMode = 'decimal';
    input.autocomplete = 'off';

    if (input.value !== '') {
      input.value = formatCOP(input.value);
    }

    input.addEventListener('input', () => {
      const prevValue = input.value;
      const selectionStart = typeof input.selectionStart === 'number' ? input.selectionStart : prevValue.length;
      const digitsBeforeCaret = prevValue.slice(0, selectionStart).replace(/[^0-9,]/g, '').length;

      const formatted = formatWhileTyping(prevValue);
      input.value = formatted;

      if (typeof input.setSelectionRange === 'function' && document.activeElement === input) {
        let targetPos = formatted.length;
        let seen = 0;
        for (let i = 0; i < formatted.length; i++) {
          if (/[0-9,]/.test(formatted[i])) {
            seen++;
            if (seen >= digitsBeforeCaret) {
              targetPos = i + 1;
              break;
            }
          }
        }
        try {
          input.setSelectionRange(targetPos, targetPos);
        } catch (_) {
          // Algunos tipos de input en navegadores antiguos no permiten setSelectionRange
        }
      }
    });

    input.addEventListener('blur', () => {
      input.value = formatCOP(input.value);
    });

    const form = input.closest('form');
    if (form && !form.dataset.currencySubmitBound) {
      form.dataset.currencySubmitBound = 'true';
      form.addEventListener('submit', () => {
        form.querySelectorAll('[data-currency-input]').forEach((field) => {
          field.value = parseAmount(field.value);
        });
      });
    }
  });
})();