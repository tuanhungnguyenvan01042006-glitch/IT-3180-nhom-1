import test from 'node:test'
import assert from 'node:assert/strict'
import { PendingChange, expectedVersions, changeApi } from '../src/changes/changeApi.ts'

test('lost response retries the same frozen command and key without refreshing versions', async () => {
  const pending = new PendingChange()
  let builds = 0
  const build = async () => ({ path: '/api/resident-changes/add', body: { expectedVersions: { 'household:1': ++builds } } })
  const first = await pending.prepare('same user inputs', build)
  const retry = await pending.prepare('same user inputs', build)
  assert.equal(builds, 1); assert.equal(retry.key, first.key); assert.deepEqual(retry.body, first.body)
  const changed = await pending.prepare('changed user inputs', build)
  assert.notEqual(changed.key, first.key); assert.equal(builds, 2)
  pending.clear()
  assert.notEqual((await pending.prepare('changed user inputs', build)).key, changed.key)
})

test('commands preserve BIGINT version keys and send actor-free payload with idempotency and CSRF', async () => {
  const original = globalThis.fetch
  const calls = []
  globalThis.fetch = async (path, options) => { calls.push({ path, options }); return new Response(JSON.stringify(path === '/api/auth/csrf' ? { token: 'token', headerName: 'X-CSRF-TOKEN' } : {})) }
  try {
    const versions = expectedVersions([{ id: '9223372036854775807', version: 4 }], [{ id: '9223372036854775806', version: 2 }])
    assert.deepEqual(versions, { 'household:9223372036854775807': 4, 'resident:9223372036854775806': 2 })
    await changeApi.execute('/api/households/5/change-head', { expectedVersions: versions, reason: 'Lý do' }, 'test-uuid')
    assert.equal(calls[1].options.headers['Idempotency-Key'], 'test-uuid')
    assert.equal(calls[1].options.headers['X-CSRF-TOKEN'], 'token')
    assert.equal(calls[1].options.credentials, 'same-origin')
    assert.equal(JSON.parse(calls[1].options.body).actorId, undefined)
  } finally { globalThis.fetch = original }
})
