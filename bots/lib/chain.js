// Talks to a gno.land node: reads state, signs calls and sends them.
// The signing follows the Bivr Android app (core/chain/GnoTx.kt, GnoClient.kt), written out again here.
import { secp256k1 } from '@noble/curves/secp256k1';
import { sha256 } from '@noble/hashes/sha256';
import { ripemd160 } from '@noble/hashes/ripemd160';
import { hmac } from '@noble/hashes/hmac';
import { bech32 } from '@scure/base';

export const NETWORKS = {
  mainnet: { chainId: 'gnoland-1', rpc: 'https://rpc.gno.land:443' },
  onyx: { chainId: 'onyx-1', rpc: 'https://rpc.onyx.testnets.gno.land:443' },
};

const MAX_GAS = 50_000_000;
const enc = new TextEncoder();
const dec = new TextDecoder();
const hex = (b) => Buffer.from(b).toString('hex');
const unhex = (s) => Uint8Array.from(Buffer.from(s, 'hex'));
const b64 = (b) => Buffer.from(b).toString('base64');
const unb64 = (s) => Uint8Array.from(Buffer.from(s, 'base64'));

/* ---------- keys ---------- */

/** A secp256k1 account: the address is bech32("g", ripemd160(sha256(public key))). */
export function keyFrom(secret) {
  const publicKey = secp256k1.getPublicKey(secret, true);
  const address = bech32.encode('g', bech32.toWords(ripemd160(sha256(publicKey))));
  return { secret, publicKey, address };
}

/** The account number `i` of a seed: private key = HMAC-SHA256(seed, "bivr-bot/<i>"). */
export function deriveKey(seedHex, i) {
  const seed = unhex(seedHex);
  if (seed.length !== 32) throw new Error('the seed must be 32 bytes');
  return keyFrom(hmac(sha256, seed, enc.encode(`bivr-bot/${i}`)));
}

/** 64 bytes, R then S, low S, over SHA-256 of the message. */
function sign(key, message) {
  return secp256k1.sign(sha256(message), key.secret, { lowS: true }).toCompactRawBytes();
}

/* ---------- the transaction ---------- */

const coins = (ugnot) => (ugnot === 0 ? '' : `${ugnot}ugnot`);

/** A JSON string written the way the chain's Go encoder writes it. */
function quote(text) {
  let out = '"';
  for (const c of text) {
    const code = c.codePointAt(0);
    if (c === '"') out += '\\"';
    else if (c === '\\') out += '\\\\';
    else if (c === '\n') out += '\\n';
    else if (c === '\r') out += '\\r';
    else if (c === '\t') out += '\\t';
    else if (c === '<' || c === '>' || c === '&' || code === 0x2028 || code === 0x2029 || code < 0x20) {
      out += '\\u' + code.toString(16).padStart(4, '0');
    } else out += c;
  }
  return out + '"';
}

/** msg: { pkgPath, func, args: string[], send: ugnot number } for a realm call. */
export function signDoc(caller, msg, chainId, accountNumber, sequence, gasWanted, gasFee) {
  const args = msg.args.length ? `"args":[${msg.args.map(quote).join(',')}],` : '';
  const message =
    `{"@type":"/vm.m_call",${args}"caller":${quote(caller)},"func":${quote(msg.func)},"max_deposit":"",` +
    `"pkg_path":${quote(msg.pkgPath)},"send":${quote(coins(msg.send))}}`;
  return (
    `{"account_number":"${accountNumber}","chain_id":${quote(chainId)},` +
    `"fee":{"amount":[{"amount":"${gasFee}","denom":"ugnot"}],"gas":"${gasWanted}"},` +
    `"memo":"","msgs":[${message}],"sequence":"${sequence}"}`
  );
}

/** Just enough protobuf: strings, bytes, nested messages and sint64. */
class Proto {
  constructor() { this.parts = []; }
  varint(value) {
    let v = BigInt.asUintN(64, BigInt(value));
    const out = [];
    while (v > 0x7fn) { out.push(Number((v & 0x7fn) | 0x80n)); v >>= 7n; }
    out.push(Number(v));
    this.parts.push(Uint8Array.from(out));
  }
  bytes(field, value) { this.varint((field << 3) | 2); this.varint(value.length); this.parts.push(value); return this; }
  string(field, value) { return value === '' ? this : this.bytes(field, enc.encode(value)); }
  message(field, proto) { return this.bytes(field, proto.toBytes()); }
  sint64(field, value) {
    if (value !== 0) { this.varint(field << 3); this.varint((BigInt(value) << 1n) ^ (BigInt(value) >> 63n)); }
    return this;
  }
  toBytes() { return Buffer.concat(this.parts); }
}

const anyOf = (typeUrl, proto) => new Proto().string(1, typeUrl).message(2, proto);

export function signedTx(key, msg, chainId, accountNumber, sequence, gasWanted, gasFee) {
  const signature = sign(key, enc.encode(signDoc(key.address, msg, chainId, accountNumber, sequence, gasWanted, gasFee)));
  const body = new Proto().string(1, key.address).string(2, coins(msg.send)).string(4, msg.pkgPath).string(5, msg.func);
  for (const a of msg.args) body.bytes(6, enc.encode(a));
  const fee = new Proto().sint64(1, gasWanted).string(2, coins(gasFee));
  const publicKey = anyOf('/tm.PubKeySecp256k1', new Proto().bytes(1, key.publicKey));
  return new Proto()
    .message(1, anyOf('/vm.m_call', body))
    .message(2, fee)
    .message(3, new Proto().message(1, publicKey).bytes(2, signature))
    .toBytes();
}

/* ---------- the node ---------- */

export class Node {
  constructor(network, timeoutMs = 20000) {
    this.chainId = network.chainId;
    this.rpc = network.rpc;
    this.timeoutMs = timeoutMs;
  }

  async call(method, params) {
    const res = await fetch(this.rpc, {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ jsonrpc: '2.0', id: 1, method, params }),
      signal: AbortSignal.timeout(this.timeoutMs),
    });
    const json = await res.json();
    if (!json.result) throw new Error(`rpc ${method}: ${JSON.stringify(json.error || json).slice(0, 200)}`);
    return json.result;
  }

  async abci(path, data) {
    const r = await this.call('abci_query', { path, data: b64(typeof data === 'string' ? enc.encode(data) : data), height: '0', prove: false });
    return r.response;
  }

  async query(path, data) {
    const base = (await this.abci(path, data)).ResponseBase;
    if (base.Error) throw new Error(`query ${path}: ${(base.Log || '').slice(0, 200)}`);
    return dec.decode(unb64(base.Data || ''));
  }

  async balance(address) {
    const m = /(\d+)ugnot/.exec(await this.query(`bank/balances/${address}`, ''));
    return m ? Number(m[1]) : 0;
  }

  /** The string a realm function returns, e.g. Pools(). */
  async evalString(pkgPath, expression) {
    const text = (await this.query('vm/qeval', `${pkgPath}.${expression}`)).trim();
    if (!text.startsWith('("') || !text.endsWith('" string)')) throw new Error(`unexpected answer: ${text.slice(0, 120)}`);
    return JSON.parse(text.slice(1, text.length - ' string)'.length));
  }

  async account(address) {
    const text = (await this.query(`auth/accounts/${address}`, '')).trim();
    if (!text || text === 'null') return null;
    const base = JSON.parse(text).BaseAccount;
    return { number: Number(base.account_number), sequence: Number(base.sequence) };
  }

  /** Runs the call without committing it; returns its gas, or throws with the reason. */
  async dryRun(key, msg, account) {
    const tx = signedTx(key, msg, this.chainId, account.number, account.sequence, MAX_GAS, 1);
    const value = (await this.abci('.app/simulate', tx)).Value;
    if (!value) throw new Error('the node gave no simulation');
    const r = parseSimulation(unb64(value));
    if (r.errorType !== null) throw new Error(`refused: ${(/VM panic: (.+)/.exec(r.log)?.[1] || /Data: (.+)/.exec(r.log)?.[1] || (r.log ? r.log.replace(/\s+/g, ' ').slice(0, 900) : '') || r.errorType).slice(0, 950)}`);
    return r.gasUsed;
  }

  /** Signs, dry-runs, broadcasts and waits for the block. */
  async send(key, msg) {
    const account = await this.account(key.address);
    if (!account) throw new Error('the account has no coins yet');
    const used = await this.dryRun(key, msg, account);
    const wanted = used + Math.floor(used / 4) + 3_000_000;
    const gas = Math.min(Math.ceil(wanted / 1_000_000) * 1_000_000, MAX_GAS);
    const fee = Math.ceil(gas / 1000);
    const tx = signedTx(key, msg, this.chainId, account.number, account.sequence, gas, fee);
    const result = await this.call('broadcast_tx_commit', { tx: b64(tx) });
    for (const stage of ['check_tx', 'deliver_tx']) {
      const base = result[stage]?.ResponseBase;
      if (!base) throw new Error('no answer from the node');
      if (base.Error) throw new Error(`${stage}: ${(/VM panic: (.+)/.exec(base.Log || '')?.[1] || base.Log || '').slice(0, 200)}`);
    }
    const ret = result.deliver_tx?.ResponseBase?.Data ? dec.decode(unb64(result.deliver_tx.ResponseBase.Data)) : '';
    return { hash: result.hash, height: Number(result.height || 0), gasUsed: Number(result.deliver_tx?.GasUsed || 0), fee, ret };
  }
}

/** The node's sdk.Result in protobuf: gas used (field 3, zigzag) and the failure (field 1). */
export function parseSimulation(bytes) {
  let gasUsed = 0, errorType = null, log = '';
  fields(bytes, (field, number, data) => {
    if (field === 3) gasUsed = Number((BigInt(number) >> 1n) ^ -(BigInt(number) & 1n));
    if (field === 1 && data) {
      fields(data, (inner, _n, value) => {
        if (inner === 1 && value) {
          errorType = '';
          fields(value, (any, _m, text) => { if (any === 1 && text) errorType = dec.decode(text); });
        }
        if (inner === 4 && value) log = dec.decode(value);
      });
    }
  });
  return { gasUsed, errorType, log };
}

function fields(bytes, each) {
  let at = 0;
  const varint = () => {
    let value = 0n, shift = 0n;
    while (at < bytes.length) {
      const b = bytes[at++];
      value |= BigInt(b & 0x7f) << shift;
      if ((b & 0x80) === 0) break;
      shift += 7n;
    }
    return value;
  };
  while (at < bytes.length) {
    const key = Number(varint());
    const kind = key & 7;
    if (kind === 0) each(key >>> 3, varint(), null);
    else if (kind === 2) {
      const size = Math.min(Number(varint()), bytes.length - at);
      each(key >>> 3, 0n, bytes.slice(at, at + size));
      at += size;
    } else return;
  }
}
