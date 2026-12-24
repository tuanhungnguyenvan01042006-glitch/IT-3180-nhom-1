import test from 'node:test'
import assert from 'node:assert/strict'
import { residenceApi } from '../src/residence/residenceApi.ts'

test('residence list sends selected filters, page and abort signal together', async () => {
  const originalFetch = globalThis.fetch
  const controller = new AbortController()
  let request
  globalThis.fetch = async (url, options) => {
    request = { url, options }
    return new Response(JSON.stringify({ items: [], totalElements: 0, totalPages: 0 }))
  }
  try {
    await residenceApi.list(2, { householdId: '11', residentId: '12', type: 'TEMPORARY_STAY', status: 'ACTIVE' }, controller.signal)
    const query = new URL(request.url, 'http://localhost').searchParams
    assert.equal(query.get('page'), '2')
    assert.equal(query.get('size'), '5')
    assert.equal(query.get('householdId'), '11')
    assert.equal(query.get('residentId'), '12')
    assert.equal(query.get('type'), 'TEMPORARY_STAY')
    assert.equal(query.get('status'), 'ACTIVE')
    assert.equal(request.options.signal.aborted, false)
    controller.abort()
    assert.equal(request.options.signal.aborted, true)
  } finally { globalThis.fetch = originalFetch }
})

test('clearing filters removes them from the next request', async () => {
  const originalFetch = globalThis.fetch
  let url
  globalThis.fetch = async path => { url = path; return new Response(JSON.stringify({ items: [] })) }
  try {
    await residenceApi.list(0, { householdId: '', residentId: '', type: '', status: '' })
    const query = new URL(url, 'http://localhost').searchParams
    for (const name of ['householdId', 'residentId', 'type', 'status']) assert.equal(query.has(name), false)
    assert.equal(query.get('page'), '0')
  } finally { globalThis.fetch = originalFetch }
})
