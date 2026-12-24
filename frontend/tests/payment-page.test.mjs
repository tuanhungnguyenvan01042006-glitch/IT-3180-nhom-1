import test from 'node:test'
import assert from 'node:assert/strict'
import { paymentApi, validPaymentAmount } from '../src/payments/paymentApi.ts'

test('payment amount validation accepts partial payments without floating-point rounding', () => {
  assert.equal(validPaymentAmount('0.01', '0.01'), true)
  assert.equal(validPaymentAmount('12.3', '12.30'), true)
  assert.equal(validPaymentAmount('9007199254740993.01', '9007199254740993.01'), true)
  assert.equal(validPaymentAmount('12.31', '12.30'), false)
  assert.equal(validPaymentAmount('0', '12.30'), false)
  assert.equal(validPaymentAmount('-1', '12.30'), false)
  assert.equal(validPaymentAmount('1.001', '12.30'), false)
  assert.equal(validPaymentAmount('01', '12.30'), false)
})

test('payment recording preserves decimal strings and the idempotency key', async () => {
  const previousFetch = globalThis.fetch
  const calls = []
  globalThis.fetch = async (path, options) => {
    calls.push({ path, options })
    return new Response(JSON.stringify(path === '/api/auth/csrf'
      ? { token: 'test-csrf', headerName: 'X-CSRF-TOKEN' }
      : { id: '42' }))
  }
  try {
    await paymentApi.record('9223372036854775807', '9007199254740993.01', 'request-key')
    assert.equal(calls[1].path, '/api/payments')
    assert.equal(calls[1].options.headers['X-CSRF-TOKEN'], 'test-csrf')
    assert.equal(calls[1].options.headers['Idempotency-Key'], 'request-key')
    assert.deepEqual(JSON.parse(calls[1].options.body), {
      householdFeeId: '9223372036854775807',
      amount: '9007199254740993.01',
    })
    assert.equal(calls[1].options.credentials, 'same-origin')
  } finally {
    globalThis.fetch = previousFetch
  }
})

test('payment history filters remain mandatory-source and encode household and date conditions', async () => {
  const previousFetch = globalThis.fetch
  const calls = []
  globalThis.fetch = async (path, options) => {
    calls.push({ path, options })
    return new Response(JSON.stringify({ items: [], page: 1, size: 20, totalElements: 0, totalPages: 0 }))
  }
  try {
    await paymentApi.history(1, {
      fromDate: '2026-12-01',
      toDate: '2026-12-31',
      householdId: '17',
      feeId: '23',
      sort: 'amount,desc',
    })
    const url = new URL(calls[0].path, 'http://localhost')
    assert.equal(url.pathname, '/api/payments/history')
    assert.equal(url.searchParams.get('source'), 'MANDATORY')
    assert.equal(url.searchParams.get('householdId'), '17')
    assert.equal(url.searchParams.get('fromDate'), '2026-12-01')
    assert.equal(url.searchParams.get('toDate'), '2026-12-31')
    assert.equal(url.searchParams.get('feeId'), '23')
    assert.equal(url.searchParams.get('sort'), 'amount,desc')
  } finally {
    globalThis.fetch = previousFetch
  }
})
