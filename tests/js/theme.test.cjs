const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const source = fs.readFileSync(path.join(__dirname, '../../public/js/theme-and-currency.js'), 'utf8');
function setup(initial, blocked = false) {
  let stored = initial;
  const attrs = {'data-theme': 'light'};
  const root = {getAttribute: k => attrs[k], setAttribute: (k,v) => attrs[k] = v};
  const events = {}, buttonEvents = {}, buttonAttrs = {}, icon = {}, text = {};
  const button = {hidden: true, querySelector: s => s === '[data-theme-icon]' ? icon : text,
    setAttribute: (k,v) => buttonAttrs[k] = v, addEventListener: (k,v) => buttonEvents[k] = v};
  const document = {documentElement: root, querySelectorAll: s => s === '[data-theme-toggle]' ? [button] : [],
    querySelector: () => null, getElementById: () => null};
  const localStorage = {getItem: () => {if (blocked) throw Error('blocked'); return stored;},
    setItem: (k,v) => {if (blocked) throw Error('blocked'); stored = v;}};
  const window = {addEventListener: (k,v) => events[k] = v, dispatchEvent() {}};
  vm.runInNewContext(source, {document, localStorage, window, CustomEvent: class {}});
  return {attrs, button, buttonAttrs, text, click: () => buttonEvents.click(), getStored: () => stored,
    storageChange: value => {stored = value; events.storage({key: 'smart-ahorro-theme'});}};
}
test('stored theme is restored and a click persists its opposite', () => {
  const r = setup('dark');
  assert.equal(r.attrs['data-theme'], 'dark');
  assert.equal(r.button.hidden, false);
  assert.equal(r.buttonAttrs['aria-label'], 'Activar modo claro');
  r.click();
  assert.equal(r.attrs['data-theme'], 'light');
  assert.equal(r.getStored(), 'light');
  assert.equal(r.text.textContent, 'Modo oscuro');
});
test('storage events synchronize tabs without accepting invalid themes', () => {
  const r = setup('light');
  r.storageChange('dark');
  assert.equal(r.attrs['data-theme'], 'dark');
  r.storageChange('invalid');
  assert.equal(r.attrs['data-theme'], 'light');
});
test('theme toggles even when local storage is blocked', () => {
  const r = setup(null, true);
  assert.equal(r.attrs['data-theme'], 'light');
  r.click();
  assert.equal(r.attrs['data-theme'], 'dark');
  assert.equal(r.buttonAttrs['aria-label'], 'Activar modo claro');
});
