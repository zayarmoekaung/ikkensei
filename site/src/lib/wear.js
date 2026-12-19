// The whole site wears the theme that the visitor picked. It is kept in their browser only.
import { catalog, pageStyles } from '../data/site.js';

const KEY = 'theme';
const root = document.documentElement;

export const worn = () => catalog.themes.find((t) => t.id === root.dataset.theme) ?? catalog.themes[0];

export function wear(id) {
  root.dataset.theme = id;
  for (const [name, value] of Object.entries(pageStyles[id])) root.style.setProperty(name, value);
  try {
    localStorage.setItem(KEY, id);
  } catch { /* private windows may not allow it */ }
  dispatchEvent(new CustomEvent('wear', { detail: worn() }));
}

export function onWear(act) {
  addEventListener('wear', (e) => act(e.detail));
  act(worn());
}
