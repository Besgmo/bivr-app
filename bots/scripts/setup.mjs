// One-time setup. Makes the secret that all bot accounts come from and stores it in three places:
// Vercel (sensitive, write-only), the macOS keychain (your own backup), and nowhere else.
// It never prints or writes the secret. It prints the public addresses only.
import { randomBytes } from 'node:crypto';
import { execFileSync, spawnSync } from 'node:child_process';
import { writeFileSync } from 'node:fs';
import { deriveKey } from '../lib/chain.js';

const VERCEL = `${process.env.HOME}/gno-tools/vercel/node_modules/.bin/vercel`;
const BOTS = 5;
const repo = execFileSync('git', ['-C', '../bivr-app', 'remote', 'get-url', 'origin'], { encoding: 'utf8' })
  .trim().replace(/^.*github\.com[:/]/, '').replace(/\.git$/, '');

const envList = spawnSync(VERCEL, ['env', 'ls', 'production'], { encoding: 'utf8' });
if (/\bBOT_SEED\b/.test(envList.stdout + envList.stderr)) {
  console.error('BOT_SEED already exists on Vercel: nothing changed.');
  process.exit(1);
}

const seed = randomBytes(32).toString('hex');
const token = randomBytes(24).toString('hex');

const put = (cmd, args, input) => {
  const r = spawnSync(cmd, args, { input, encoding: 'utf8' });
  if (r.status !== 0) throw new Error(`${cmd} ${args.slice(0, 3).join(' ')} failed: ${(r.stderr || '').trim().split('\n').pop()}`);
};

// 1. the keychain backup first, so the secret can never exist only on Vercel
put('security', ['add-generic-password', '-a', process.env.USER, '-s', 'bivr-bots-seed', '-w', seed, '-U']);
// 2. Vercel
put(VERCEL, ['env', 'add', 'BOT_SEED', 'production', '--sensitive'], seed);
put(VERCEL, ['env', 'add', 'CRON_SECRET', 'production', '--sensitive'], token);
put(VERCEL, ['env', 'add', 'NETWORK', 'production'], process.env.BOT_NETWORK || 'mainnet');
// 3. the same token for the GitHub schedule
put('gh', ['secret', 'set', 'BOTS_TOKEN', '--repo', repo], token);

const accounts = Array.from({ length: BOTS + 1 }, (_, i) => ({ role: i === 0 ? 'sponsor' : `bot ${i}`, address: deriveKey(seed, i).address }));
writeFileSync('addresses.json', JSON.stringify(accounts, null, 1) + '\n');
console.log(accounts.map((a) => `${a.role.padEnd(8)} ${a.address}`).join('\n'));
console.log('Secret stored: Vercel (write-only), macOS keychain item "bivr-bots-seed", GitHub secret BOTS_TOKEN.');
