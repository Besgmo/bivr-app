// Demo participants for the Bivr 10-minute pool. Run by the Bivr team, and said so in the README.
//
// One call looks at the pool and does at most one round:
//   1. bots whose sprint is over claim it, so their stake comes back;
//   2. when a real learner is running a 10-minute sprint and no bot is, the sponsor adds a bonus
//      (only that learner is running, so the learner gets all of it) and then the bots join and,
//      like learners who skip their lessons, miss their windows. What they lose goes to the others.
// Everything else is the contract's own rules. The limits below keep the spending small.
import { Node, NETWORKS, deriveKey } from '../lib/chain.js';

const REALM = process.env.REALM || 'gno.land/r/g1kkhdtmwq825czwwhw34f5ws3h69qhv42rfj2cx/bivr/v2';
const PLAN = 'demo';
const num = (name, fallback) => (process.env[name] ? Number(process.env[name]) : fallback);

const cfg = () => ({
  network: process.env.NETWORK === 'onyx' ? 'onyx' : 'mainnet',
  bots: num('BOTS', 2),
  stake: num('BOT_STAKE', 200_000), // ugnot each
  sponsor: num('SPONSOR_AMOUNT', 300_000), // ugnot per learner that comes in
  sponsorCap: num('SPONSOR_CAP', 3_000_000), // the pool's total sponsorship, all sponsors, ugnot
  cooldown: num('COOLDOWN', 780), // seconds between two rounds
});

const gnot = (u) => (u / 1e6).toFixed(3);

async function read(node, c) {
  const keys = Array.from({ length: c.bots + 1 }, (_, i) => deriveKey(process.env.BOT_SEED, i)); // 0 sponsors, 1.. play
  const pools = JSON.parse(await node.evalString(REALM, 'Pools()'));
  const pool = pools.find((p) => p.id === PLAN);
  const sprints = await Promise.all(keys.slice(1).map(async (k) => {
    const s = JSON.parse(await node.evalString(REALM, `Sprint("${k.address}")`));
    return s;
  }));
  const own = JSON.parse(await node.evalString(REALM, `Sprint("${keys[0].address}")`));
  return { keys, pool, sprints, own, now: pool.now };
}

export async function run({ dry = false } = {}) {
  const c = cfg();
  const node = new Node(NETWORKS[c.network]);
  const did = [];
  const act = async (label, key, msg) => {
    if (dry) { did.push(`would ${label}`); return; }
    try {
      const r = await node.send(key, { pkgPath: REALM, args: [], send: 0, ...msg });
      did.push(`${label}: block ${r.height}, fee ${gnot(r.fee)} GNOT`);
    } catch (e) {
      did.push(`${label} FAILED: ${String(e.message || e).slice(0, 160)}`);
    }
  };

  // Replays what came due in the pool. One call applies at most 15 events, so it may take a few.
  const catchUp = async (key) => {
    for (let n = 0; n < 6; n++) {
      if (dry) { did.push('would sync'); return; }
      try {
        const r = await node.send(key, { pkgPath: REALM, func: 'Sync', args: [PLAN], send: 0 });
        const applied = Number(/\((\d+) int\)/.exec(r.ret || '')?.[1] ?? 0);
        did.push(`sync: ${applied} event(s), block ${r.height}, fee ${gnot(r.fee)} GNOT`);
        if (applied < 15) return;
      } catch (e) { did.push(`sync FAILED: ${String(e.message || e).slice(0, 160)}`); return; }
    }
  };

  let { keys, pool, sprints, own } = await read(node, c);

  // 1. Take back what is over.
  const over = sprints.map((s, i) => ({ s, i })).filter(({ s }) => s && s.status !== 'Active' && !s.claimed);
  const ownOver = own && own.status !== 'Active' && !own.claimed;
  if (over.length || ownOver) {
    await catchUp(keys[0]);
    await Promise.all(over.map(({ i }) => act(`bot ${i + 1} claims`, keys[i + 1], { func: 'Claim' })));
    if (ownOver) await act('sponsor claims its own sprint', keys[0], { func: 'Claim' });
    if (!dry) ({ keys, pool, sprints, own } = await read(node, c));
  }

  const botsRunning = sprints.filter((s) => s && s.status === 'Active').length;
  const lastRound = Math.max(0, ...sprints.map((s) => (s ? s.startedAt : 0)));
  let humans = pool.active - botsRunning;

  // 2. A real learner is running, and the bots are not.
  let state = 'idle';
  if (humans > 0 && botsRunning === 0) {
    if (pool.now - lastRound < c.cooldown) state = 'cooling down';
    else {
      // "active" can be behind: replay what came due, then count again.
      if (!dry) {
        await catchUp(keys[0]);
        ({ keys, pool, sprints, own } = await read(node, c));
        humans = pool.active - sprints.filter((s) => s && s.status === 'Active').length;
      }
      if (humans <= 0) state = 'nobody is running';
      else if (Number(pool.sponsored) + c.sponsor > c.sponsorCap) state = 'sponsor cap reached';
      else {
        state = 'round';
        const balances = await Promise.all(keys.map((k) => node.balance(k.address)));
        // The node's own dry run says whether a join, with the storage deposit it locks, would be accepted.
        const maybe = keys.slice(1).filter((_, i) => balances[i + 1] >= c.stake + 150_000);
        const checked = await Promise.all(maybe.map(async (k) => {
          try {
            const account = await node.account(k.address);
            await node.dryRun(k, { pkgPath: REALM, func: 'Join', args: [PLAN], send: c.stake }, account);
            return k;
          } catch { return null; }
        }));
        const ready = checked.filter(Boolean);
        if (ready.length < c.bots) did.push(`${c.bots - ready.length} bot(s) short of GNOT`);
        if (ready.length === 0) {
          // No bot can join, so the bonus would only be paid for nothing: add nothing.
          state = 'bots are short of GNOT';
        } else {
          if (balances[0] >= c.sponsor + 120_000) {
            await act(`sponsor adds ${gnot(c.sponsor)} GNOT`, keys[0], { func: 'Sponsor', args: [PLAN], send: c.sponsor });
          } else did.push(`sponsor is short: ${gnot(balances[0])} GNOT`);
          await Promise.all(ready.map((k) => act(`bot ${keys.indexOf(k)} joins with ${gnot(c.stake)} GNOT`, k, { func: 'Join', args: [PLAN], send: c.stake })));
        }
      }
    }
  }
  return { network: c.network, state, humans, botsRunning, pool: { active: pool.active, pending: pool.pending, sponsored: pool.sponsored, joined: pool.joined }, did };
}

/** Runs the calls without sending them, to see that the node accepts them. Spends nothing. */
export async function probe() {
  const c = cfg();
  const node = new Node(NETWORKS[c.network]);
  const keys = Array.from({ length: c.bots + 1 }, (_, i) => deriveKey(process.env.BOT_SEED, i));
  const tries = [
    ['sponsor adds', keys[0], { func: 'Sponsor', args: [PLAN], send: c.sponsor }],
    ['bot 1 joins', keys[1], { func: 'Join', args: [PLAN], send: c.stake }],
    ...(keys[2] ? [['bot 2 joins', keys[2], { func: 'Join', args: [PLAN], send: c.stake }]] : []),
    ['sponsor (2 GNOT) would join with the same stake', keys[0], { func: 'Join', args: [PLAN], send: c.stake }],
    ['bot 1 claims (should be refused)', keys[1], { func: 'Claim', args: [], send: 0 }],
  ];
  const out = [];
  for (const [label, key, msg] of tries) {
    try {
      const account = await node.account(key.address);
      const gas = await node.dryRun(key, { pkgPath: REALM, args: [], send: 0, ...msg }, account);
      out.push(`${label}: accepted, gas ${gas}`);
    } catch (e) { out.push(`${label}: ${String(e.message || e).slice(0, 1200)}`); }
  }
  return out;
}

/** Rehearsal: the sponsor joins the pool as if it were a learner, so the next round can be watched. */
export async function selftest() {
  const c = cfg();
  const node = new Node(NETWORKS[c.network]);
  const { keys, pool, sprints, own } = await read(node, c);
  if (pool.active > 0 || (own && own.status === 'Active') || sprints.some((s) => s && s.status === 'Active')) return ['somebody is running already; nothing done'];
  try {
    const r = await node.send(keys[0], { pkgPath: REALM, func: 'Join', args: [PLAN], send: 100_000 });
    return [`sponsor joined as a learner: block ${r.height}, fee ${gnot(r.fee)} GNOT`];
  } catch (e) { return [`FAILED: ${String(e.message || e).slice(0, 400)}`]; }
}

export async function status() {
  const c = cfg();
  const node = new Node(NETWORKS[c.network]);
  const { keys, pool, sprints } = await read(node, c);
  const balances = await Promise.all(keys.map((k) => node.balance(k.address)));
  return {
    network: c.network, realm: REALM, plan: PLAN,
    limits: { bots: c.bots, botStake: gnot(c.stake), sponsorPerLearner: gnot(c.sponsor), sponsorCapTotal: gnot(c.sponsorCap), cooldownSeconds: c.cooldown },
    pool: { active: pool.active, pending: pool.pending, sponsored: pool.sponsored, joined: pool.joined, learners: pool.learners },
    accounts: keys.map((k, i) => ({ role: i === 0 ? 'sponsor' : `bot ${i}`, address: k.address, balance: gnot(balances[i]), sprint: i === 0 ? null : (sprints[i - 1] ? sprints[i - 1].status : 'none') })),
  };
}

let lastWake = 0; // per server instance; the checks inside run() are what really limit the spending

export default async function handler(req, res) {
  res.setHeader('cache-control', 'no-store');
  try {
    if (!process.env.BOT_SEED) return res.status(500).json({ ok: false, error: 'not configured' });
    const url = new URL(req.url, 'http://x');
    if (url.searchParams.has('status')) return res.status(200).json({ ok: true, ...(await status()) });
    if (url.searchParams.has('wake')) {
      // The app calls this right after a learner starts a 10-minute sprint, so the bots do not wait for the
      // timer. It needs no token and carries no data: it only makes the same check the timer makes, which
      // spends nothing unless a learner is running, the bots are not, the cooldown is over and the cap is not hit.
      if (Date.now() - lastWake < 15_000) return res.status(200).json({ ok: true, state: 'checked a moment ago' });
      lastWake = Date.now();
      return res.status(200).json({ ok: true, ...(await run()) });
    }
    const token = process.env.CRON_SECRET;
    if (!token || req.headers.authorization !== `Bearer ${token}`) return res.status(401).json({ ok: false, error: 'no' });
    if (url.searchParams.has('selftest')) return res.status(200).json({ ok: true, selftest: await selftest() });
    if (url.searchParams.has('probe')) return res.status(200).json({ ok: true, probe: await probe() });
    return res.status(200).json({ ok: true, ...(await run({ dry: url.searchParams.has('dry') })) });
  } catch (e) {
    return res.status(500).json({ ok: false, error: String(e.message || e).slice(0, 300) });
  }
}
