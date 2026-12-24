// UI fixture checks; financial and concurrency rules are tested separately on isolated MySQL.
import assert from 'node:assert/strict'
import { browserFixture } from './browser-fixture.mjs'
const invoices = []
let revision = 0, stale = true, nextId = 1
const labels = { ELECTRICITY: 'Điện', WATER: 'Nước', INTERNET: 'Internet' }
const total = lines => { const cents = lines.reduce((sum, line) => { const [whole, decimal = ''] = line.amount.split('.'); return sum + BigInt(whole) * 100n + BigInt(decimal.padEnd(2, '0')) }, 0n); return `${cents / 100n}.${String(cents % 100n).padStart(2, '0')}` }
const ui = await browserFixture(process.argv[2], process.argv[3], ({ path, method, body, headers }) => {
  const reply = (body, status = 200) => ({ body, status })
  if (path === '/api/account/me') return reply({ id: '1', full_name: 'Quản trị thử nghiệm', roles: ['MANAGER'], status: 'ACTIVE' })
  if (path === '/api/auth/csrf') return reply({ token: 'fixture', headerName: 'X-CSRF-TOKEN' })
  if (path === '/api/statistics/fees') return reply({ items: [] })
  if (path === '/api/statistics/residents') return reply({ totals: { households: 0, residents: 0 } })
  if (path === '/api/fees/types') return reply([{ id: 1, code: 'MANAGEMENT', mandatory: true, calculation_method: 'AREA', active: true }, ...Object.keys(labels).map((code, i) => ({ id: i + 2, code: code + '_V2', name: labels[code], mandatory: true, calculation_method: 'MANUAL', active: true }))])
  if (path === '/api/payments/receivables/options') return reply({ households: [], feeTypes: [], collectionPeriods: [] })
  if (path === '/api/payments/receivables') return reply({ items: [], page: 0, size: 5, totalElements: 0, totalPages: 0, incompleteCount: 0 })
  if (path === '/api/households') return reply({ items: [{ id: '1', code: 'H0001', headName: 'Hộ một' }, { id: '2', code: 'H0002', headName: 'Hộ hai' }], totalPages: 1 })
  if (path === '/api/utilities') {
    if (method === 'GET') return reply(invoices.map(i => ({ id: i.id, type: i.service_type, month: i.period_month, reference: i.reference_code, issuedOn: i.issued_on, dueOn: i.due_on, total: i.total_amount, note: i.note, feeId: i.fee_id })))
    const invoice = { id: nextId++, service_type: body.type, period_month: body.month + '-01', reference_code: 'AUTO-' + nextId, issued_on: body.issuedOn, due_on: body.dueOn, note: body.note, total_amount: total(body.lines ?? []), fee_id: null, lines: (body.lines ?? []).map(l => ({ household_id: l.householdId, code: `H000${l.householdId}`, amount: l.amount, effective_amount: l.amount })), adjustments: [] }
    invoices.push(invoice); return reply({ id: invoice.id }, 201)
  }
  const match = path.match(/^\/api\/utilities\/(\d+)(?:\/(allocations|preview|publish|issue))?$/)
  if (match) {
    const invoice = invoices.find(i => i.id === Number(match[1]))
    if (match[2] === 'issue') {
      assert.equal(body.draftVersion, String(revision))
      if (stale) { stale = false; revision++; invoice.note = 'Dữ liệu được sửa bởi phiên khác'; return reply({ message: 'Bản nháp đã thay đổi. Hãy kiểm tra lại danh sách rồi phát hành lại.' }, 409) }
      invoice.fee_id = 100 + invoice.id; return reply(null, 204)
    }
    if (match[2] === 'allocations') {
      invoice.lines = body.map(l => ({ household_id: l.householdId, code: `H000${l.householdId}`, amount: l.amount, effective_amount: l.amount }))
      invoice.total_amount = total(body); revision++; return reply(null, 204)
    }
    if (match[2] === 'preview') return reply({ lines: body, allocated: total(body), token: String(revision) })
    if (match[2] === 'publish') {
      assert.equal(headers['x-utility-preview'], String(revision))
      if (stale) { stale = false; revision++; invoice.note = 'Dữ liệu được sửa bởi phiên khác'; return reply({ message: 'Dữ liệu khoản thu đã thay đổi; hãy xem trước lại trước khi phát hành.' }, 409) }
      invoice.fee_id = 100 + invoice.id; return reply(null, 204)
    }
    if (method === 'GET') return reply({ ...invoice, draftVersion: String(revision) })
    if (method === 'PUT') {
      if (invoice.service_type !== body.type || invoice.period_month !== body.month + '-01') { invoice.lines = []; invoice.total_amount = '0.00' }
      Object.assign(invoice, { service_type: body.type, period_month: body.month + '-01', issued_on: body.issuedOn, due_on: body.dueOn, note: body.note, total_amount: total(body.lines ?? []), lines: (body.lines ?? []).map(l => ({ household_id: l.householdId, code: `H000${l.householdId}`, amount: l.amount, effective_amount: l.amount })) }); revision++; return reply(null, 204)
    }
    if (method === 'DELETE') { invoices.splice(invoices.indexOf(invoice), 1); return reply(null, 204) }
  }
  return reply({ message: 'Unexpected fixture request ' + path }, 404)
})
try {
  const { click, fill, wait, evaluate, call, screenshot, requests } = ui
  const modal = 'document.querySelector("dialog[open]")'
  const row = text => `[...document.querySelectorAll('.fee-current-list>li')].find(el=>el.innerText.includes(${JSON.stringify(text)}))`
  await click('Phí tiện ích', 'document.querySelector(".sidebar-nav")')
  await click('Tạo bản nháp khoản thu')
  await wait(`!!document.querySelector('#utility-month')`)
  await wait(`!!document.querySelector('#utility-draft-amount-1')`)
  assert.equal(await evaluate(`!!document.querySelector('#utility-reference')`), false)
  await fill('#utility-month', '2037-03'); await fill('#utility-issued', '2037-01-01'); await fill('#utility-due', '2037-01-31')
  await fill('#utility-draft-amount-1', '90000.01'); await fill('#utility-draft-amount-2', '5000.02')
  await screenshot('utility-create-money.png')
  await click('Tạo bản nháp khoản thu', modal)
  await wait(`document.querySelector('#utility-due-error')?.innerText.includes('Hạn đóng không được trước tháng thu')`)
  assert.equal(invoices.length, 0)
  await fill('#utility-due', '2037-03-31'); await click('Tạo bản nháp khoản thu', modal)
  await wait(`!!document.querySelector('#utility-list-year')`)
  assert.equal(requests.some(r => r.path.endsWith('/preview')), false)
  assert.equal(invoices[0].total_amount, '95000.03')
  await click('Sửa bản nháp', row('Phí Điện'))
  await wait(`document.querySelector('#utility-draft-amount-1')?.value === '90000.01'`)
  await fill('#utility-type', 'WATER'); await fill('#utility-month', '2037-04'); await fill('#utility-due', '2037-04-30')
  await fill('#utility-draft-amount-1', '100.01'); await fill('#utility-draft-amount-2', '50.02')
  await click('Lưu thay đổi', modal)
  await wait(`!!(${row('Phí Nước')})`)
  await evaluate(`document.querySelector('dialog[open] button[aria-label="Đóng hộp thoại"]').click()`)
  await call('Page.reload')
  await click('Phí tiện ích', 'document.querySelector(".sidebar-nav")'); await click('Danh sách khoản thu')
  await wait(`!!document.querySelector('#utility-list-year')`)
  await fill('#utility-list-year', '2037'); await fill('#utility-list-month', '04')
  await click('Sửa bản nháp', row('Phí Nước'))
  await wait(`document.querySelector('#utility-draft-amount-1')?.value === '100.01'`)
  await click('Lưu thay đổi', modal)
  await click('Phát hành', row('Phí Nước'))
  await wait(`document.querySelector('dialog[open]')?.innerText.includes('150,03')`)
  await call('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: true })
  await screenshot('utility-direct-issue-mobile.png')
  await click('Phát hành khoản thu', modal)
  await wait(`document.querySelector('dialog[open]')?.innerText.includes('Bản nháp đã thay đổi')`)
  assert.equal(invoices[0].fee_id, null)
  await click('Phát hành', row('Phí Nước')); await click('Phát hành khoản thu', modal)
  await wait(`!!(${row('Phí Nước')})`)
  assert.equal(await evaluate(`${row('Phí Nước')}.innerText.includes('Sửa bản nháp')`), false)
  assert.equal(await evaluate(`${row('Phí Nước')}.innerText.includes('Xóa bản nháp')`), false)
  await evaluate(`document.querySelector('dialog[open] button[aria-label="Đóng hộp thoại"]').click()`)
  await click('Tạo bản nháp khoản thu'); await wait(`!!document.querySelector('#utility-month')`)
  await wait(`!!document.querySelector('#utility-draft-amount-1')`)
  await fill('#utility-type', 'INTERNET'); await fill('#utility-month', '2037-04'); await fill('#utility-issued', '2037-04-01'); await fill('#utility-due', '2037-04-30')
  await click('Tạo bản nháp khoản thu', modal)
  await wait(`!!(${row('Phí Internet')})`)
  assert.equal(invoices.find(i => i.service_type === 'WATER').total_amount, '150.03')
  assert.equal(invoices.find(i => i.service_type === 'INTERNET').total_amount, '0.00')
  await click('Phát hành', row('Phí Internet'))
  await wait(`document.querySelector('dialog[open]')?.innerText.includes('Bản nháp chưa có số tiền')`)
  await call('Emulation.setDeviceMetricsOverride', { width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false })
  await screenshot('utility-list-desktop.png')
  await click('Xóa bản nháp', row('Phí Internet')); await click('Xóa bản nháp', modal)
  await wait(`!document.querySelector('dialog[open]')?.innerText.includes('Phí Internet')`)
  assert.equal(invoices.length, 1)
  assert.ok(requests.every(r => !r.path.includes('parking')))
  assert.ok(requests.every(r => !/\/(preview|publish|allocations)$/.test(r.path)))
  console.log('Utility UI passed: create/edit with money, reload, direct issue from list without preview/allocation steps, stale draft rejection, missing money rejection, published protection, delete and desktop/mobile; parking untouched.')
} finally { await ui.close() }
