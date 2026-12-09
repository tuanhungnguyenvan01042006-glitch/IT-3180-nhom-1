import test from 'node:test'
import assert from 'node:assert/strict'
import { api } from '../src/accountApi.ts'
import { request, ApiError } from '../src/api.ts'

test('password rejection displays the server reason and preserves the signed-in session', async () => {
  const originalFetch = globalThis.fetch
  const originalWindow = globalThis.window
  globalThis.window = new EventTarget()
  let expired = false
  window.addEventListener('bluemoon:unauthenticated', () => { expired = true })
  globalThis.fetch = async path => path === '/api/auth/csrf'
    ? new Response(JSON.stringify({ token: 'csrf', headerName: 'X-CSRF-TOKEN' }))
    : new Response(JSON.stringify({ code: 'ACCOUNT_REQUEST_REJECTED', message: 'Mật khẩu hiện tại không đúng.' }), { status: 400 })
  try {
    await assert.rejects(api('/api/account/password', 'POST', { currentPassword: 'incorrect', newPassword: 'newpassword123' }),
      error => error instanceof ApiError && error.status === 400 && error.message === 'Mật khẩu hiện tại không đúng.')
    assert.equal(expired, false)
  } finally { globalThis.fetch = originalFetch; globalThis.window = originalWindow }
})

test('account writes share session credentials and CSRF, accepting Sprint 1 empty 200 responses', async () => {
  const original = globalThis.fetch
  const calls = []
  globalThis.fetch = async (path, options) => {
    calls.push({ path, options })
    return path === '/api/auth/csrf'
      ? new Response(JSON.stringify({ headerName: 'X-CSRF-TOKEN', token: 'csrf' }))
      : new Response(null, { status: 200 })
  }
  try {
    assert.equal(await api('/api/auth/logout', 'POST'), undefined)
    assert.ok(calls.every(call => call.options.credentials === 'same-origin'))
    assert.equal(calls[1].options.headers['X-CSRF-TOKEN'], 'csrf')
  } finally { globalThis.fetch = original }
})

test('resident session expiry notifies the app while permission denial preserves the session', async () => {
  const originalFetch = globalThis.fetch
  const originalWindow = globalThis.window
  globalThis.window = new EventTarget()
  let expired = 0
  window.addEventListener('bluemoon:unauthenticated', () => expired++)
  try {
    globalThis.fetch = async () => new Response('{}', { status: 403 })
    await assert.rejects(request('/api/households'), error => error instanceof ApiError && error.status === 403)
    assert.equal(expired, 0)
    globalThis.fetch = async () => new Response('{}', { status: 401 })
    await assert.rejects(request('/api/residents?householdId=1'), error => error.status === 401)
    assert.equal(expired, 1)
    await assert.rejects(api('/api/auth/login'), error => error.status === 401)
    assert.equal(expired, 1)
  } finally { globalThis.fetch = originalFetch; globalThis.window = originalWindow }
})
