const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const source = fs.readFileSync(path.join(__dirname, '../../public/js/theme-and-currency.js'), 'utf8');
function run(value, badInput = false) {
  const events = {};
  const preview = {};
  const attrs = {'aria-describedby': 'ayuda'};
  const input = {value, validity: {badInput}, closest: () => null,
    getAttribute: k => attrs[k], setAttribute: (k,v) => attrs[k]=v,
    after: el => assert.equal(el, preview), addEventListener: (k,v) => events[k]=v};
  const root = {getAttribute: () => 'light', setAttribute() {}};
  const doc = {documentElement: root, querySelectorAll: s => s === '[data-currency-input]' ? [input] : [],
    querySelector: () => null, getElementById: () => null, createElement: () => preview};
  vm.runInNewContext(source, {document: doc, localStorage: {getItem: ()=>'light'}, window: {addEventListener(){}}});
  return {input, preview, events, attrs};
}
test('COP decimal preview is exact and does not modify form values', () => {
  for (const [raw, formatted] of [['100000,50','$ 100.000,50 COP'], ['100000.50','$ 100.000,50 COP'], ['9999999999.99','$ 9.999.999.999,99 COP'], ['0','$ 0,00 COP'], ['1.2','$ 1,20 COP']]) {
    const r = run(raw);
    assert.equal(r.input.value, raw);
    assert.equal(r.preview.textContent, 'Equivale a '+formatted);
    assert.equal(r.preview.hidden, false);
    assert.equal(r.attrs['aria-describedby'], 'ayuda cop-preview-0');
  }
});
test('invalid, ambiguous or excessive input is never corrected or truncated', () => {
  for (const raw of ['', '-50', '1.234', '1.234,56', '12abc', '1e3', '123,456', '10000000000', '1,', '1.2.3']) {
    const r = run(raw);
    assert.equal(r.input.value, raw);
    assert.equal(r.preview.hidden, true);
    r.input.value='42.01'; r.events.input();
    assert.equal(r.input.value,'42.01');
    assert.equal(r.preview.textContent,'Equivale a $ 42,01 COP');
  }
  assert.equal(run('12', true).preview.hidden, true);
});
