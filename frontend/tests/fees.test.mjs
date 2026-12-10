import test from 'node:test'
import assert from 'node:assert/strict'
import { feeActions } from '../src/fees/feeActions.ts'

test('fee actions send the selected ID, method and preview through the shared CSRF client', async () => {
  const original = globalThis.fetch
  const calls = []
  globalThis.fetch = async (path, options) => {
    calls.push({ path, options })
    if (path === '/api/auth/csrf') return new Response(JSON.stringify({ token: 'csrf', headerName: 'X-CSRF-TOKEN' }))
    return path.endsWith('/notices') ? new Response('[]') : new Response(null, { status: 204 })
  }
  try {
    const preview = [{ householdId: '9', amount: '201250.00' }]
    await feeActions.edit(42, { name: 'Tên mới', description: null })
    await feeActions.remove(42)
    await feeActions.publish(42, preview)
    await feeActions.notices(42)
    const requests = calls.filter(call => call.path !== '/api/auth/csrf')
    assert.deepEqual(requests.map(call => [call.options.method, call.path]), [
      ['PUT', '/api/fees/42'], ['DELETE', '/api/fees/42'], ['POST', '/api/fees/42/publish'], ['GET', '/api/fees/42/notices'],
    ])
    assert.deepEqual(JSON.parse(requests[2].options.body), preview)
    for (const call of requests.slice(0, 3)) assert.equal(call.options.headers['X-CSRF-TOKEN'], 'csrf')
  } finally { globalThis.fetch = original }
})
