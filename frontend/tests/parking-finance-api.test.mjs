import test from 'node:test'
import assert from 'node:assert/strict'
import { paymentApi, emptyReceivableFilters, emptyPaymentHistoryFilters } from '../src/payments/paymentApi.ts'

test('parking financial operations consistently use the scoped parking API', async () => {
  const original = globalThis.fetch, paths = []
  globalThis.fetch = async (path) => { paths.push(path); return new Response(JSON.stringify(path === '/api/auth/csrf' ? { token: 'test', headerName: 'X-CSRF-TOKEN' } : {})) }
  try {
    await paymentApi.list(0, emptyReceivableFilters, undefined, 'ACTIVE', 'PARKING')
    await paymentApi.filterOptions(undefined, 'PARKING')
    await paymentApi.record('1', '1000', 'uuid-key', 'PARKING')
    await paymentApi.history(0, emptyPaymentHistoryFilters, undefined, 'PARKING')
    await paymentApi.historyOptions(undefined, 'PARKING')
    await paymentApi.historyDetail('1', undefined, 'PARKING')
    await paymentApi.adjust('1', '2000', 'Correction', 'PARKING')
    await paymentApi.cancel('1', 'Cancellation', 'PARKING')
    const finance = paths.filter(p => p !== '/api/auth/csrf')
    assert.equal(finance.length, 8)
    assert.ok(finance.every(p => p.startsWith('/api/parking/finance')))
    assert.ok(finance.some(p => p.includes('feeCategory=PARKING')))
    assert.ok(finance.some(p => p.includes('source=MANDATORY')))
  } finally { globalThis.fetch = original }
})
