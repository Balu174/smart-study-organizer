// Prints the gzipped size of the JavaScript and CSS the browser downloads on first load,
// and fails if it is above the budget (250 KB gzipped) from the master prompt.
import { readFileSync, readdirSync } from 'node:fs';
import { gzipSync } from 'node:zlib';
import { join } from 'node:path';

const BUDGET_KB = 250;
const dist = new URL('../dist/', import.meta.url).pathname;
const html = readFileSync(join(dist, 'index.html'), 'utf8');
const initial = new Set([...html.matchAll(/(?:src|href)="\/(assets\/[^"]+\.(?:js|css))"/g)].map((m) => m[1]));
const gz = (f) => gzipSync(readFileSync(join(dist, f))).length / 1024;

let initialKb = 0;
let totalKb = 0;
for (const f of readdirSync(join(dist, 'assets'))) {
  if (!/\.(js|css)$/.test(f)) continue;
  const kb = gz(`assets/${f}`);
  totalKb += kb;
  if (initial.has(`assets/${f}`)) initialKb += kb;
}
console.log(`Initial load (gzipped): ${initialKb.toFixed(1)} KB  (budget ${BUDGET_KB} KB)`);
console.log(`All chunks (gzipped):   ${totalKb.toFixed(1)} KB`);
if (initialKb > BUDGET_KB) {
  console.error('Over budget!');
  process.exit(1);
}
