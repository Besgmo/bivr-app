import assert from 'node:assert/strict';
import { keyFrom, deriveKey, signDoc, signedTx, parseSimulation } from './lib/chain.js';

const one = new Uint8Array(32); one[31] = 1;
const k = keyFrom(one);
assert.equal(Buffer.from(k.publicKey).toString('hex'), '0279be667ef9dcbbac55a06295ce870b07029bfcdb2dce28d959f2815b16f81798');
assert.equal(k.address, 'g1w508d6qejxtdg4y5r3zarvary0c5xw7kfptewu');

const doc = signDoc('g1abc', { pkgPath: 'gno.land/r/x/bivr', func: 'Claim', args: [], send: 0 }, 'dev', 5, 2, 1000, 1);
assert.equal(doc, '{"account_number":"5","chain_id":"dev","fee":{"amount":[{"amount":"1","denom":"ugnot"}],"gas":"1000"},"memo":"","msgs":[{"@type":"/vm.m_call","caller":"g1abc","func":"Claim","max_deposit":"","pkg_path":"gno.land/r/x/bivr","send":""}],"sequence":"2"}');

// deterministic signature, 64 bytes, low S
const a = signedTx(k, { pkgPath: 'gno.land/r/x/bivr', func: 'Join', args: ['demo'], send: 200000 }, 'dev', 5, 2, 5000000, 5000);
const b = signedTx(k, { pkgPath: 'gno.land/r/x/bivr', func: 'Join', args: ['demo'], send: 200000 }, 'dev', 5, 2, 5000000, 5000);
assert.deepEqual(a, b);
// derived keys are stable and distinct
const seed = '11'.repeat(32);
assert.equal(deriveKey(seed, 0).address, deriveKey(seed, 0).address);
assert.notEqual(deriveKey(seed, 0).address, deriveKey(seed, 1).address);
assert.match(deriveKey(seed, 3).address, /^g1[a-z0-9]{38}$/);
console.log('vectors ok; tx bytes', a.length, 'first bytes', Buffer.from(a.slice(0, 12)).toString('hex'));
