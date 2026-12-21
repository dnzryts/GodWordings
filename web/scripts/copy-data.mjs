// Copies the Bible text and daily verses the phone app ships with into public/data, so the web app
// serves the very same files (nothing is duplicated in git).
import { cpSync, mkdirSync, existsSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const src = join(here, '../../shared/src/commonMain/composeResources/files');
const out = join(here, '../public/data');
mkdirSync(join(out, 'bible'), { recursive: true });
for (const f of ['daily_verses.json', 'verses.json']) cpSync(join(src, f), join(out, f));
cpSync(join(src, 'bible/books.json'), join(out, 'bible/books.json'));
for (const t of ['kjv', 'tauv', 'tairv']) {
  if (!existsSync(join(out, 'bible', t))) cpSync(join(src, 'bible', t), join(out, 'bible', t), { recursive: true });
}
console.log('Bible data copied to public/data');
