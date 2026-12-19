// Renders the guides and the privacy policy from ../docs, which the app's repository keeps up to date.
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { createMarkdownProcessor } from '@astrojs/markdown-remark';
import { REPO } from '../data/site.js';

const PAGES = { 'THEMES.md': '/guides/themes/', 'SOUND_PACKS.md': '/guides/sound-packs/', 'LANGUAGE_PACKS.md': '/guides/language-packs/', 'PRIVACY_POLICY.md': '/privacy/' };
const processor = createMarkdownProcessor({ syntaxHighlight: false, gfm: true });

export async function renderDoc(file) {
  const text = readFileSync(join(process.cwd(), '../docs', file), 'utf8')
    .replace(/\r\n/g, '\n')
    .replace(/^---\n[\s\S]*?\n---\n/, '')
    .replace(/\]\((\w+\.md)(#[\w-]+)?\)/g, (all, name, hash = '') => (PAGES[name] ? `](${PAGES[name]}${hash})` : all))
    .replace(/\]\(language_packs\/([\w-]+\.zip)\)/g, '](/files/languages/$1)')
    .replace(/\]\(\.\.\/([^)]+)\)/g, `](${REPO}/tree/main/$1)`);
  return (await (await processor).render(text)).code;
}
