import { api, csrf } from './api.js';

function toBytes(b64url) {
  const pad = '='.repeat((4 - (b64url.length % 4)) % 4);
  const base64 = (b64url + pad).replace(/-/g, '+').replace(/_/g, '/');
  const bin = atob(base64);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return bytes;
}

function toBase64Url(buffer) {
  const bytes = buffer instanceof Uint8Array ? buffer : new Uint8Array(buffer);
  let bin = '';
  for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

export function isPasskeySupported() {
  return Boolean(globalThis.PublicKeyCredential && navigator.credentials?.create && navigator.credentials?.get);
}

export async function registerPasskeyFlow(label = 'This device') {
  if (!isPasskeySupported()) throw new Error('Passkeys are not supported in this browser.');
  await csrf();
  const { challengeToken, options } = await api('/api/auth/passkeys/register/options', { method: 'POST', body: '{}' });
  const publicKey = {
    ...options,
    challenge: toBytes(options.challenge),
    user: { ...options.user, id: toBytes(options.user.id) },
    excludeCredentials: (options.excludeCredentials || []).map(c => ({ ...c, id: toBytes(c.id) }))
  };
  const cred = await navigator.credentials.create({ publicKey });
  if (!cred) throw new Error('Passkey creation was cancelled.');
  const payload = {
    challengeToken,
    publicKey: {
      label: String(label || 'This device').trim().slice(0, 80) || 'This device',
      credential: {
        id: cred.id,
        rawId: toBase64Url(cred.rawId),
        type: cred.type,
        authenticatorAttachment: cred.authenticatorAttachment || null,
        clientExtensionResults: cred.getClientExtensionResults ? cred.getClientExtensionResults() : {},
        response: {
          attestationObject: toBase64Url(cred.response.attestationObject),
          clientDataJSON: toBase64Url(cred.response.clientDataJSON),
          transports: cred.response.getTransports ? cred.response.getTransports() : []
        }
      }
    }
  };
  return api('/api/auth/passkeys/register/verify', { method: 'POST', body: JSON.stringify(payload) });
}

export async function loginWithPasskeyFlow(email = '') {
  if (!isPasskeySupported()) throw new Error('Passkeys are not supported in this browser.');
  await csrf();
  const { challengeToken, options } = await api('/api/auth/passkeys/login/options', {
    method: 'POST',
    body: JSON.stringify({ email: String(email || '').trim() })
  });
  const publicKey = {
    ...options,
    challenge: toBytes(options.challenge),
    allowCredentials: (options.allowCredentials || []).map(c => ({ ...c, id: toBytes(c.id) }))
  };
  const cred = await navigator.credentials.get({ publicKey });
  if (!cred) throw new Error('Passkey sign-in was cancelled.');
  const payload = {
    challengeToken,
    credential: {
      id: cred.id,
      rawId: toBase64Url(cred.rawId),
      type: cred.type,
      authenticatorAttachment: cred.authenticatorAttachment || null,
      clientExtensionResults: cred.getClientExtensionResults ? cred.getClientExtensionResults() : {},
      response: {
        authenticatorData: toBase64Url(cred.response.authenticatorData),
        clientDataJSON: toBase64Url(cred.response.clientDataJSON),
        signature: toBase64Url(cred.response.signature),
        userHandle: cred.response.userHandle ? toBase64Url(cred.response.userHandle) : null
      }
    }
  };
  return api('/api/auth/passkeys/login/verify', { method: 'POST', body: JSON.stringify(payload) });
}
