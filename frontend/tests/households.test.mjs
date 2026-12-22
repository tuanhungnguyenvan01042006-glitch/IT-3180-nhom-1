import test from 'node:test'
import assert from 'node:assert/strict'
import { householdApi, validateHouseholdDraft, validateResidentDraft } from '../src/households/householdApi.ts'
import { createHouseholdCloseCommand } from '../src/households/householdPageModel.ts'

test('household and resident forms validate values before sending', () => {
  assert.deepEqual(validateHouseholdDraft({ code: ' HH-01 ', apartmentId: '4', note: 'Ghi chú' }), {})
  assert.deepEqual(validateResidentDraft({
    fullName: 'Nguyen Van A', dateOfBirth: '1990-02-28', gender: 'OTHER',
    identityNumber: '012345678901', relationship: 'CHILD',
  }), {})
  assert.ok(validateHouseholdDraft({ code: '', apartmentId: '', note: 'x'.repeat(501) }).note)
  assert.ok(validateHouseholdDraft({ code: 'A1', apartmentId: '', note: '' }).apartmentId)
  for (const dateOfBirth of ['2025-02-30', '2099-01-01', '']) {
    assert.ok(validateResidentDraft({
      fullName: 'A', dateOfBirth, gender: 'OTHER', identityNumber: '', relationship: 'OTHER',
    }).dateOfBirth)
  }
  assert.ok(validateResidentDraft({
    fullName: 'A', dateOfBirth: '1990-01-01', gender: 'OTHER',
    identityNumber: '123', relationship: 'OTHER',
  }).identityNumber)
})

test('household write APIs request CSRF and preserve string IDs and version', async () => {
  const oldFetch = globalThis.fetch
  const calls = []
  globalThis.fetch = async (path, options) => {
    calls.push({ path, options })
    if (path === '/api/auth/csrf')
      return new Response(JSON.stringify({ token: 'test-csrf', headerName: 'X-CSRF-TOKEN' }))
    return new Response(JSON.stringify({ id: '9223372036854775807' }))
  }
  try {
    const household = { id: '9223372036854775807', version: 3 }
    await householdApi.activate(household, '9223372036854775806', '2026-12-09')
    assert.equal(calls[0].path, '/api/auth/csrf')
    assert.equal(calls[1].path, '/api/households/9223372036854775807/activate')
    assert.equal(calls[1].options.headers['X-CSRF-TOKEN'], 'test-csrf')
    assert.deepEqual(JSON.parse(calls[1].options.body), {
      headResidentId: '9223372036854775806', startedOn: '2026-12-09', version: 3,
    })
    assert.equal(calls[1].options.credentials, 'same-origin')
  } finally { globalThis.fetch = oldFetch }
})

test('adding a draft resident sends only household-scoped identity fields', async () => {
  const oldFetch = globalThis.fetch
  const calls = []
  globalThis.fetch = async (path, options) => {
    calls.push({ path, options })
    return new Response(JSON.stringify(path === '/api/auth/csrf'
      ? { token: 'test-csrf', headerName: 'X-CSRF-TOKEN' }
      : { id: '12' }))
  }
  try {
    await householdApi.createResident('9223372036854775807', {
      fullName: ' Resident ', dateOfBirth: '1990-01-01', gender: 'OTHER',
      identityNumber: '', relationship: 'CHILD',
    })
    assert.equal(calls[1].path, '/api/residents')
    assert.deepEqual(JSON.parse(calls[1].options.body), {
      householdId: '9223372036854775807', fullName: 'Resident', dateOfBirth: '1990-01-01',
      gender: 'OTHER', identityNumber: null, relationship: 'CHILD',
    })
  } finally { globalThis.fetch = oldFetch }
})

test('resident list pagination stays scoped to the selected household', async () => {
  const oldFetch = globalThis.fetch
  const calls = []
  globalThis.fetch = async path => {
    calls.push(path)
    const second = path.includes('page=1')
    return new Response(JSON.stringify({
      items: [{ id: second ? '2' : '1' }], page: second ? 1 : 0, size: 100,
      totalElements: 2, totalPages: 2,
    }))
  }
  try {
    const page = await householdApi.residents('9876543210')
    assert.equal(page.items.length, 2)
    assert.equal(calls.length, 2)
    assert.ok(calls.every(path => path.includes('householdId=9876543210') && path.includes('status=ACTIVE')))
    assert.ok(calls[1].includes('page=1'))
  } finally { globalThis.fetch = oldFetch }
})

test('household close command keeps Vietnam date, trimmed reason, and expected versions', () => {
  const household = { id: '9007199254740993', version: 7 }
  const residents = [{ id: '9007199254740994', version: 3 }]
  const command = createHouseholdCloseCommand(
    household,
    residents,
    '  Chủ hộ chuyển đi  ',
    new Date('2026-12-15T17:30:00.000Z'),
  )

  assert.equal(command.path, '/api/households/9007199254740993/close')
  assert.deepEqual(command.body, {
    effectiveOn: '2026-12-16',
    reason: 'Chủ hộ chuyển đi',
    expectedVersions: {
      'household:9007199254740993': 7,
      'resident:9007199254740994': 3,
    },
  })
  assert.equal(command.signature, JSON.stringify({ id: household.id, body: command.body }))
})


test('closing a household preserves the exclusive departure month in the command signature', () => {
  const household = { id: '51', version: 2 }
  const command = createHouseholdCloseCommand(household, [], 'Chuyển đi', new Date('2026-12-16T01:00:00Z'), '2027-03')
  assert.equal(command.body.endMonth, '2027-03')
  assert.equal(command.signature, JSON.stringify({ id: household.id, body: command.body }))
})
