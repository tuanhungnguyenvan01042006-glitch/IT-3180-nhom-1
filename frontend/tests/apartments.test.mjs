import test from 'node:test'
import assert from 'node:assert/strict'
import { request, ApiError } from '../src/api.ts'
import { apartmentApi, validateDraft } from '../src/apartments/apartmentApi.ts'

test('form validation preserves exact decimal strings', () => {
  assert.deepEqual(validateDraft({ code: ' a-01 ', floor: '100', area: '99999999.99' }), {})
  assert.deepEqual(validateDraft({ code: 'A1', floor: '1', area: '0.01' }), {})
  for (const area of ['0', '-1', '1.001', '1e3', '100000000', '01.2']) assert.ok(validateDraft({ code: 'A1', floor: '1', area }).area)
  assert.ok(validateDraft({ code: 'A_1', floor: '0', area: '1' }).code)
  assert.ok(validateDraft({ code: 'A1', floor: '1.5', area: '1' }).floor)
})

test('write obtains CSRF and sends exact area, ID and current version', async () => {
  const oldFetch = globalThis.fetch
  const calls = []
  globalThis.fetch = async (path, options) => {
    calls.push({ path, options })
    return new Response(JSON.stringify(path === '/api/auth/csrf' ? { token: 'test-csrf', headerName: 'X-CSRF-TOKEN' } : { id: '9223372036854775807' }))
  }
  try {
    await apartmentApi.update({ id: '9223372036854775807', version: 7 }, { floor: '2', area: '75.50' })
    assert.equal(calls[0].path, '/api/auth/csrf')
    assert.equal(calls[1].path, '/api/apartments/9223372036854775807')
    assert.equal(calls[1].options.headers['X-CSRF-TOKEN'], 'test-csrf')
    assert.deepEqual(JSON.parse(calls[1].options.body), { floor: 2, area: '75.50', version: 7 })
    assert.equal(calls[1].options.credentials, 'same-origin')
  } finally { globalThis.fetch = oldFetch }
})

for (const status of [400, 401, 403, 409]) test(`API preserves ${status} status and field errors`, async () => {
  const oldFetch = globalThis.fetch
  globalThis.fetch = async () => new Response(JSON.stringify({ code: 'TEST', message: 'Thông báo kiểm thử', fieldErrors: [{ field: 'area', code: 'INVALID', message: 'Sai diện tích' }] }), { status })
  try { await assert.rejects(request('/api/apartments'), error => error instanceof ApiError && error.status === status && error.fields[0].field === 'area') }
  finally { globalThis.fetch = oldFetch }
})
test('network failure and invalid success response are errors', async () => {
  const oldFetch = globalThis.fetch
  try {
    globalThis.fetch = async () => { throw new Error('offline') }
    await assert.rejects(request('/api/apartments'), error => error instanceof ApiError && error.status === 0)
    globalThis.fetch = async () => new Response('<html>unexpected</html>')
    await assert.rejects(request('/api/apartments'), error => error.code === 'INVALID_RESPONSE')
  } finally { globalThis.fetch = oldFetch }
})
test('deactivation accepts empty 204 without hard delete semantics in the UI', async () => {
  const oldFetch = globalThis.fetch
  globalThis.fetch = async path => path === '/api/auth/csrf' ? new Response(JSON.stringify({ token: 'test', headerName: 'X-CSRF-TOKEN' })) : new Response(null, { status: 204 })
  try { assert.equal(await apartmentApi.deactivate({ id: '1', version: 0 }), undefined) }
  finally { globalThis.fetch = oldFetch }
})
