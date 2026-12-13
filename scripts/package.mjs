// Writes the files that go on chain: the realm sources without tests, and a
// gnomod.toml naming the path they are published under.
//
//   node scripts/package.mjs g1yourAddress   -> build/onyx-package/
import { copyFileSync, mkdirSync, readFileSync, readdirSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..');
const SOURCE = join(ROOT, 'contracts', 'r', 'bivr');

export function writePackage(pkgPath, dir) {
  rmSync(dir, { recursive: true, force: true });
  mkdirSync(dir, { recursive: true });
  for (const f of readdirSync(SOURCE)) {
    if (f.endsWith('.gno') && !f.endsWith('_test.gno')) copyFileSync(join(SOURCE, f), join(dir, f));
  }
  const mod = readFileSync(join(SOURCE, 'gnomod.toml'), 'utf8').replace(/module = ".*"/, `module = "${pkgPath}"`);
  writeFileSync(join(dir, 'gnomod.toml'), mod);
  return readdirSync(dir).sort();
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const address = process.argv[2];
  if (!/^g1[a-z0-9]{38}$/.test(address ?? '')) {
    console.error('usage: node scripts/package.mjs <your g1 address>');
    process.exit(1);
  }
  const dir = join(ROOT, 'build', 'onyx-package');
  const files = writePackage(`gno.land/r/${address}/bivr/v2`, dir);
  console.log(`${dir}\n  ${files.join('\n  ')}`);
}
