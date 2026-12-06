// libsodium crypto_box_seal in plain JS (tweetnacl + blakejs), used to store the bot password as a GitHub secret.
const nacl = require('tweetnacl')
const { blake2b } = require('blakejs')

function b64d(s) { const b = atob(s); const u = new Uint8Array(b.length); for (let i = 0; i < b.length; i++) u[i] = b.charCodeAt(i); return u }
function b64e(u) { let s = ''; for (let i = 0; i < u.length; i++) s += String.fromCharCode(u[i]); return btoa(s) }
function concat(a, b) { const o = new Uint8Array(a.length + b.length); o.set(a, 0); o.set(b, a.length); return o }

// publicKeyB64: GitHub's repo public key (base64). returns base64 sealed box.
function seal(publicKeyB64, message) {
  const pk = b64d(publicKeyB64)
  const ek = nacl.box.keyPair()
  const nonce = blake2b(concat(ek.publicKey, pk), null, 24)
  const ct = nacl.box(new TextEncoder().encode(message), nonce, pk, ek.secretKey)
  return b64e(concat(ek.publicKey, ct))
}

module.exports = { seal }
