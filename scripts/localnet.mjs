// Starts a throwaway local chain, publishes the realm and keeps running, so the
// app and its tests can send real transactions. Ctrl+C stops it.
//
//   node scripts/localnet.mjs
//
// Needs gnoland and gnokey v1.8.0 on PATH and GNOROOT set to a gno checkout.
// The one key made here has an empty password and exists on no other chain.
import { execFile, spawn } from 'node:child_process';
import { mkdirSync, openSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { writePackage } from './package.mjs';

const GNOROOT = process.env.GNOROOT;
if (!GNOROOT) throw new Error('set GNOROOT to a gno checkout');

const WORK = process.env.BIVR_WORK || join(tmpdir(), 'bivr-localnet');
const GNOHOME = join(WORK, 'keys');
const NODE = join(WORK, 'node');
const RPC = 'http://127.0.0.1:26657';
const CHAIN_ID = 'dev';

const run = (cmd, args, input = '') => new Promise((resolve) => {
  const child = execFile(cmd, args, { maxBuffer: 8 << 20, env: { ...process.env, GNOHOME, GNOROOT } },
    (error, stdout, stderr) => resolve({ ok: !error, out: `${stdout}${stderr}` }));
  child.stdin.end(input);
});

async function deployerAddress() {
  mkdirSync(GNOHOME, { recursive: true });
  const find = async () => (await run('gnokey', ['list'])).out.match(/deployer \(local\) - addr: (g1[a-z0-9]+)/)?.[1];
  if (!(await find())) await run('gnokey', ['add', '--insecure-password-stdin', '--nobackup', 'deployer'], '\n\n');
  const address = await find();
  if (!address) throw new Error('could not make the deployer key');
  return address;
}

async function waitForNode() {
  const until = Date.now() + 240000;
  while (Date.now() < until) {
    try {
      const body = JSON.stringify({ jsonrpc: '2.0', id: 1, method: 'status', params: {} });
      const j = await (await fetch(RPC, { method: 'POST', body })).json();
      if (Number(j?.result?.sync_info?.latest_block_height) > 1) return;
    } catch { /* not up yet */ }
    await new Promise((r) => setTimeout(r, 1000));
  }
  throw new Error('the local node did not come up');
}

const deployer = await deployerAddress();
rmSync(NODE, { recursive: true, force: true }); // every start is a new chain
mkdirSync(NODE, { recursive: true });

// Extra addresses to fund, such as the wallet of the app: BIVR_FUND=g1a,g1b
const fund = [deployer, ...(process.env.BIVR_FUND ?? '').split(',').filter(Boolean)];
const balances = join(NODE, 'balances.txt');
const base = readFileSync(join(GNOROOT, 'gno.land', 'genesis', 'genesis_balances.txt'), 'utf8');
writeFileSync(balances, `${base.trimEnd()}\n${fund.map((a) => `${a}=1000000000ugnot`).join('\n')}\n`);

console.log('starting the node (the first start replays the example packages)');
const log = openSync(join(NODE, 'node.log'), 'w');
const child = spawn('gnoland', ['start', '--lazy', '--chainid', CHAIN_ID, '--data-dir', join(NODE, 'data'),
  '--genesis', join(NODE, 'genesis.json'), '--genesis-balances-file', balances,
  '--skip-genesis-sig-verification', '--gnoroot-dir', GNOROOT, '--log-level', 'error'],
{ cwd: NODE, stdio: ['ignore', log, log], env: { ...process.env, GNOROOT, GNOHOME } });
child.on('exit', (code) => { console.log(`node stopped (${code}); see ${join(NODE, 'node.log')}`); process.exit(code ?? 1); });
for (const signal of ['SIGINT', 'SIGTERM']) process.on(signal, () => { child.kill(); process.exit(0); });

await waitForNode();

const pkg = `gno.land/r/${deployer}/bivr/v2`;
const dir = join(NODE, 'pkg');
writePackage(pkg, dir);
const out = await run('gnokey', ['maketx', 'addpkg', '-pkgpath', pkg, '-pkgdir', dir,
  '-gas-fee', '300000ugnot', '-gas-wanted', '300000000', '-max-deposit', '100000000ugnot',
  '-broadcast', '-chainid', CHAIN_ID, '-remote', RPC, '-insecure-password-stdin', 'deployer'], '\n');
if (!/^OK!/m.test(out.out)) {
  console.error(out.out.slice(0, 4000));
  child.kill();
  process.exit(1);
}
writeFileSync(join(WORK, 'state.json'), JSON.stringify({ rpc: RPC, chainId: CHAIN_ID, pkg, deployer }, null, 2));
console.log(`ready: ${RPC}  chain ${CHAIN_ID}\nrealm: ${pkg}\ndeploy gas: ${out.out.match(/GAS USED:\s+(\d+)/)?.[1]}`);
