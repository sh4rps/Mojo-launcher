const nacl = require('tweetnacl'); const { blake2b } = require('blakejs'); const { seal } = require('./entry.js')
const rk = nacl.box.keyPair()
const sealed = Uint8Array.from(Buffer.from(seal(Buffer.from(rk.publicKey).toString('base64'), 'pässword 123'), 'base64'))
const epk = sealed.slice(0, 32), ct = sealed.slice(32)
const nonce = blake2b(Buffer.concat([epk, rk.publicKey]), null, 24)
const out = nacl.box.open(ct, nonce, epk, rk.secretKey)
if (!out || Buffer.from(out).toString() !== 'pässword 123') { console.error('seal self-test FAILED'); process.exit(1) }
console.log('seal self-test ok')
