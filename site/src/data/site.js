import catalog from '../generated/catalog.json';
import { pageColors } from '../lib/theme.js';

export { catalog };
export const REPO = 'https://github.com/zayarmoekaung/ikkensei';
export const PORTFOLIO = 'https://zayarmoekaung.dev';

/** Anyone can join this group, and Play lets its members into the closed test.
    Its first page only says "no permission" to people who aren't members yet. */
export const TESTER_LINK = 'https://groups.google.com/g/ikkensei/about';
/** Where members of the group join the closed test and install the app. */
export const JOIN_LINK = 'https://play.google.com/apps/testing/com.ikkensei.keyboard';

export const DEFAULT_THEME = 'neko';
export const themeOf = (id) => catalog.themes.find((t) => t.id === id) ?? catalog.themes[0];
/** The page colors of every theme, so that the right ones are there before the first paint. */
export const pageStyles = Object.fromEntries(catalog.themes.map(({ id, theme }) => [id, pageColors(theme)]));
