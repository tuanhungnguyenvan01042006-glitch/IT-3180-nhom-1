import test from 'node:test'
import assert from 'node:assert/strict'
import { getReportRows, outstanding, sumMoney } from '../src/statistics/statisticsReportModel.ts'
import { formatVnd, validPaymentAmount } from '../src/payments/paymentApi.ts'

test('unit: sums decimal amounts exactly beyond the safe integer range', () => {
  assert.equal(sumMoney(['9007199254740993.01', '0.09', '12.9']), '9007199254741006.00')
  assert.equal(sumMoney([]), '0.00')
})

test('unit: maps building-wide statistics with original order and debt', () => {
  const fees = [
    { feeId: '8', amountCollected: '120.05', amountOutstanding: '0.00' },
    { feeId: '7', amountCollected: '20.10', amountOutstanding: '50.00' },
  ]
  const rows = getReportRows({ items: fees }, null, true)
  assert.deepEqual(rows.map(row => [row.fee.feeId, row.received, outstanding(row)]), [
    ['8', '120.05', '0.00'],
    ['7', '20.10', '50.00'],
  ])
})

test('unit: joins household debt only to matching mandatory fees', () => {
  const payment = { id: '10', amount: '25.00', status: 'ACTIVE', recordedAt: '2026-12-16T00:00:00Z' }
  const obligation = { feeId: '7', amountCollected: '25.00', amountOutstanding: '75.00', payments: [payment] }
  const report = { items: [{ feeId: '7', amountCollected: '300.00', amountOutstanding: '150.00' }, { feeId: '8' }] }
  const rows = getReportRows(report, { items: [obligation, { feeId: '999' }] }, true)
  assert.equal(rows.length, 1)
  assert.equal(rows[0].fee.feeId, '7')
  assert.equal(rows[0].received, '25.00')
  assert.equal(outstanding(rows[0]), '75.00')
  assert.deepEqual(rows[0].transactions, [payment])
})

test('unit: groups voluntary receipts while excluding cancelled amounts from totals', () => {
  const receipt = (id, feeId, amount, status) => ({ id, feeId, amount, status, recordedAt: '2026-12-16T00:00:00Z' })
  const contributions = [
    receipt('1', '8', '9007199254740993.05', 'ACTIVE'),
    receipt('2', '8', '50.00', 'CANCELLED'),
    receipt('3', '8', '0.95', 'ADJUSTED'),
    receipt('4', '7', '20.00', 'CANCELLED'),
    receipt('5', '999', '100.00', 'ACTIVE'),
  ]
  const report = { items: [{ feeId: '8' }, { feeId: '7' }, { feeId: '6' }] }
  const rows = getReportRows(report, { contributions }, false)
  assert.deepEqual(rows.map(row => [row.fee.feeId, row.received, row.transactions.map(item => item.id)]), [
    ['8', '9007199254740994.00', ['1', '2', '3']],
    ['7', '0.00', ['4']],
  ])
})

test('unit: formats large VND amounts without losing fractional digits', () => {
  assert.equal(formatVnd('9007199254740993.10'), '9.007.199.254.740.993,1 \u0111')
  assert.equal(formatVnd('0.00'), '0 \u0111')
})

test('unit: rejects payment when the supplied remaining balance is unusable', () => {
  for (const remaining of ['', 'NaN', '1e2', '-1.00', '0.001', '0.00']) {
    assert.equal(validPaymentAmount('0.01', remaining), false, remaining)
  }
})
