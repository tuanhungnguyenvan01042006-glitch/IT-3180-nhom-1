import test from 'node:test'
import assert from 'node:assert/strict'
import { householdApi } from '../src/households/householdApi.ts'
import { residenceApi, validateResidence } from '../src/residence/residenceApi.ts'

test('search encodes combined filters and preserves page and cancellation signal', async () => {
  const original = globalThis.fetch
  let captured
  globalThis.fetch = async (path, options) => { captured = { path, options }; return new Response(JSON.stringify({ items: [] })) }
  try {
    await householdApi.list(2, new AbortController().signal, { code: ' HH ', headName: 'Nguyễn & Ánh', apartmentCode: 'A%', status: 'ACTIVE' })
    const query = new URL(captured.path, 'http://test').searchParams
    assert.equal(query.get('page'), '2'); assert.equal(query.get('code'), 'HH'); assert.equal(query.get('headName'), 'Nguyễn & Ánh')
    assert.equal(query.get('apartmentCode'), 'A%'); assert.ok(captured.options.signal)
  } finally { globalThis.fetch = original }
})

test('editing personal details preserves undisplayed identity and active membership', async () => {
  const original = globalThis.fetch
  const calls = []
  globalThis.fetch = async (path, options) => { calls.push({ path, options }); return new Response(JSON.stringify(path === '/api/auth/csrf' ? { token: 'token', headerName: 'X-CSRF-TOKEN' } : {})) }
  try {
    const resident = { id: '9223372036854775807', version: 5 }
    const draft = { fullName: 'Name', dateOfBirth: '1990-01-01', gender: 'OTHER', relationship: 'CHILD', identityNumber: '' }
    await householdApi.updateResident(resident, draft, false, false)
    assert.deepEqual(JSON.parse(calls[1].options.body), { fullName: 'Name', dateOfBirth: '1990-01-01', gender: 'OTHER', version: 5 })
    await householdApi.updateResident(resident, draft, true, true)
    assert.equal(JSON.parse(calls[3].options.body).identityNumber, null)
    assert.equal(JSON.parse(calls[3].options.body).relationship, 'CHILD')
  } finally { globalThis.fetch = original }
})

test('unit: residence validates inclusive and open-ended dates', () => {
  const draft = { residentId: '2', type: 'TEMPORARY_STAY', startDate: '2026-12-10', endDate: '', note: '' }
  assert.deepEqual(validateResidence(draft), {})
  assert.deepEqual(validateResidence({ ...draft, endDate: draft.startDate }), {})
  assert.ok(validateResidence({ ...draft, startDate: '2026-02-30' }).startDate)
  assert.ok(validateResidence({ ...draft, endDate: '2026-12-09' }).endDate)
})

test('residence sends null end with the shared CSRF client', async () => {
  const draft = { residentId: '2', type: 'TEMPORARY_STAY', startDate: '2026-12-10', endDate: '', note: '' }
  const original = globalThis.fetch
  const calls = []
  globalThis.fetch = async (path, options) => { calls.push({ path, options }); return new Response(JSON.stringify(path === '/api/auth/csrf' ? { token: 'token', headerName: 'X-CSRF-TOKEN' } : {})) }
  try {
    await residenceApi.create(draft)
    assert.equal(JSON.parse(calls[1].options.body).endDate, null)
    assert.equal(calls[1].options.headers['X-CSRF-TOKEN'], 'token')
    await residenceApi.cancel({ id: '5', version: 3 }, ' Nhầm ')
    assert.deepEqual(JSON.parse(calls[3].options.body), { reason: 'Nhầm', version: 3 })
  } finally { globalThis.fetch = original }
})
