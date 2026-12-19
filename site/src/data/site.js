import catalog from '../generated/catalog.json';
import { pageColors } from '../lib/theme.js';

export { catalog };
export const REPO = 'https://github.com/zayarmoekaung/ikkensei';
export const PORTFOLIO = 'https://zayarmoekaung.dev';

// Change only this when there is a Google Group or a Play link
export const TESTER_LINK = `mailto:zayarmoekaung0@gmail.com?subject=${encodeURIComponent('I want to test Ikkensei')}&body=${encodeURIComponent('The Google account on my phone: \nMy phone: \n')}`;

export const DEFAULT_THEME = 'neko';
export const themeOf = (id) => catalog.themes.find((t) => t.id === id) ?? catalog.themes[0];
/** The page colors of every theme, so that the right ones are there before the first paint. */
export const pageStyles = Object.fromEntries(catalog.themes.map(({ id, theme }) => [id, pageColors(theme)]));
