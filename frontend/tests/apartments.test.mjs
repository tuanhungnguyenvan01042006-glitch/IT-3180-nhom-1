import test from 'node:test'
import assert from 'node:assert/strict'
import { request, ApiError } from '../src/api.ts'
import { apartmentApi, validateDraft } from '../src/apartments/apartmentApi.ts'

test('form validation preserves exact decimal strings', () => {
  assert.deepEqual(validateDraft({ apartmentNumber: ' a-01 ', floor: '30', area: '350' }), {})
  assert.deepEqual(validateDraft({ apartmentNumber: 'A1', floor: '6', area: '40.00' }), {})
  for (const area of ['39.99', '350.01', '-1', '40.001', '1e3', '100000000', '040']) assert.ok(validateDraft({ apartmentNumber: 'A1', floor: '6', area }).area)
  assert.ok(validateDraft({ apartmentNumber: 'A_1', floor: '6', area: '40' }).apartmentNumber)
  for (const floor of ['5', '31', '6.5']) assert.ok(validateDraft({ apartmentNumber: 'A1', floor, area: '40' }).floor)
})

test('write obtains CSRF and sends exact area, ID and current version', async () => {
  const oldFetch = globalThis.fetch
  const calls = []
  globalThis.fetch = async (path, options) => {
    calls.push({ path, options })
    return new Response(JSON.stringify(path === '/api/auth/csrf' ? { token: 'test-csrf', headerName: 'X-CSRF-TOKEN' } : { id: '9223372036854775807' }))
  }
  try {
    await apartmentApi.update({ id: '9223372036854775807', version: 7 }, { apartmentNumber: '601', floor: '6', area: '75.50' })
    assert.equal(calls[0].path, '/api/auth/csrf')
    assert.equal(calls[1].path, '/api/apartments/9223372036854775807')
    assert.equal(calls[1].options.headers['X-CSRF-TOKEN'], 'test-csrf')
    assert.deepEqual(JSON.parse(calls[1].options.body), { apartmentNumber: '601', floor: 6, area: '75.50', version: 7 })
    assert.equal(calls[1].options.credentials, 'same-origin')
  } finally { globalThis.fetch = oldFetch }
})

test('apartment filters are encoded together', async () => {
  const oldFetch = globalThis.fetch
  let url
  globalThis.fetch = async path => { url = path; return new Response(JSON.stringify({ items: [], page: 0, size: 10, totalElements: 0, totalPages: 0 })) }
  try {
    await apartmentApi.list(0, undefined, { apartmentNumber: 'A-601', floor: '6', minArea: '40', maxArea: '99.50', status: 'ACTIVE' })
    const params = new URL(url, 'http://localhost').searchParams
    assert.equal(params.get('apartmentNumber'), 'A-601')
    assert.equal(params.get('floor'), '6')
    assert.equal(params.get('minArea'), '40')
    assert.equal(params.get('maxArea'), '99.50')
    assert.equal(params.get('status'), 'ACTIVE')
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
test('maintenance sends the selected apartment version without deletion', async () => {
  const oldFetch = globalThis.fetch
  globalThis.fetch = async (path, init) => { if (path === '/api/auth/csrf') return new Response(JSON.stringify({ token: 'test', headerName: 'X-CSRF-TOKEN' })); assert.equal(path, '/api/apartments/1/maintenance?expectedVersion=0'); assert.equal(init.method, 'POST'); return new Response(null, { status: 204 }) }
  try { assert.equal(await apartmentApi.maintenance({ id: '1', version: 0 }), undefined) }
  finally { globalThis.fetch = oldFetch }
})
