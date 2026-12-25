import assert from 'node:assert/strict'
import { browserFixture } from './browser-fixture.mjs'
let revision = 1, stale = true
const batches = [{ month: '2026-11', name: 'Phí xe đã phát hành cũ', dueDate: '2026-11-20', description: '', feeId: 6, total: '70000.00' }]
const detail = b => ({ batch: b, draftVersion: String(revision), lines: b.month.startsWith('2050') ? [] : [{ householdId: '1', householdCode: 'H0001', bikes: revision > 3 ? 2 : 1, cars: 1, bikeRate: '70000.00', carRate: '1200000.00', amount: b.total }] })
const ui = await browserFixture(process.argv[2], process.argv[3], ({ path, method, body }) => {
  const reply = (body, status = 200) => ({ body, status })
  if (path === '/api/account/me') return reply({ id: '1', full_name: 'Quản trị thử nghiệm', roles: ['MANAGER'], status: 'ACTIVE' })
  if (path === '/api/auth/csrf') return reply({ token: 'fixture', headerName: 'X-CSRF-TOKEN' })
  if (path === '/api/statistics/fees') return reply({ items: [] })
  if (path === '/api/statistics/residents') return reply({ totals: { households: 0, residents: 0 } })
  if (path === '/api/statistics/households/options') return reply({ households: [] })
  if (path === '/api/fees/types') return reply([{ id: 1, code: 'MANAGEMENT', mandatory: true, calculation_method: 'AREA', active: true }, { id: 2, code: 'ELECTRICITY_V2', mandatory: true, calculation_method: 'MANUAL', active: true }, { id: 3, code: 'PARKING_V2', mandatory: true, calculation_method: 'VEHICLE', active: true }])
  if (path === '/api/parking/finance/receivables/options' || path === '/api/parking/finance/history/options') return reply({ households: [], feeTypes: [], collectionPeriods: [], fees: [] })
  if (path === '/api/parking/finance/receivables' || path === '/api/parking/finance/history') return reply({ items: [], page: 0, size: 5, totalElements: 0, totalPages: 0, incompleteCount: 0 })
  if (path === '/api/utilities') return reply([])
  if (path === '/api/parking/finance/statistics') return reply([])
  if (path === '/api/parking/rates') return reply([{ type: 'MOTORBIKE', amount: '70000.00' }, { type: 'CAR', amount: '1200000.00' }])
  if (path === '/api/parking/batches') {
    if (method === 'GET') return reply(batches)
    assert.equal('cutoff' in body, false)
    batches.push({ ...body, feeId: null, total: body.month.startsWith('2050') ? '0.00' : '1270000.00' }); revision++; return reply(null, 201)
  }
  const match = path.match(/^\/api\/parking\/batches\/(\d{4}-\d{2})(\/issue)?$/)
  if (match) {
    const b = batches.find(item => item.month === match[1])
    if (match[2]) {
      assert.equal(body.draftVersion, String(revision))
      if (stale) { stale = false; revision++; b.total = '1340000.00'; return reply({ message: 'Dữ liệu xe, đơn giá hoặc bản nháp đã thay đổi. Hãy kiểm tra lại danh sách rồi phát hành lại.' }, 409) }
      b.feeId = 20; return reply(null, 204)
    }
    if (method === 'GET') return reply(detail(b))
    if (method === 'PUT') { Object.assign(b, body); revision++; return reply(null, 204) }
    if (method === 'DELETE') { batches.splice(batches.indexOf(b), 1); return reply(null, 204) }
  }
  return reply({ message: 'Unexpected fixture request ' + path }, 404)
})
try {
  const { click, fill, wait, evaluate, screenshot, call, requests } = ui
  const modal = 'document.querySelector("dialog[open]")'
  const row = text => `[...document.querySelectorAll('.fee-current-list>li')].find(el=>el.innerText.includes(${JSON.stringify(text)}))`
  await click('Phí tiện ích', 'document.querySelector(".sidebar-nav")')
  await wait(`!!document.querySelector('#payments-title')`)
  assert.equal(await evaluate(`document.querySelector('.payments-page').innerText.includes('Phát hành phí gửi xe')`), false)
  await click('Phí gửi xe', 'document.querySelector(".sidebar-nav")')
  await wait(`document.querySelector('#payments-title')?.innerText === 'Phí gửi xe'`)
  assert.equal(await evaluate(`document.querySelector('.sidebar-nav [aria-current="page"]').closest('section').getAttribute('aria-labelledby')`), 'nav-parking-title')
  await click('Danh sách khoản thu'); await wait(`!!document.querySelector('#parking-fee-year')`)
  await fill('#parking-fee-year', '2026'); await fill('#parking-fee-month-filter', '11')
  await wait(`!!(${row('Phí xe đã phát hành cũ')})`)
  assert.equal(await evaluate(`${row('Phí xe đã phát hành cũ')}.innerText.includes('Xóa')`), false)
  await evaluate(`document.querySelector('dialog[open] button[aria-label="Đóng hộp thoại"]').click()`)
  await click('Tạo bản nháp khoản thu'); await wait(`!!document.querySelector('#parking-fee-month')`)
  assert.equal(await evaluate(`!!document.querySelector('#parking-fee-cutoff')`), false)
  await fill('#parking-fee-name', 'Phí xe tháng 3'); await fill('#parking-fee-month', '2037-03'); await fill('#parking-fee-due', '2037-01-31')
  await click('Tạo bản nháp khoản thu', modal)
  await wait(`document.querySelector('#parking-fee-date-error')?.innerText.includes('Hạn đóng')`)
  assert.equal(batches.length, 1)
  await fill('#parking-fee-due', '2037-03-20'); await click('Tạo bản nháp khoản thu', modal)
  await wait(`!!(${row('Phí xe tháng 3')})`)
  await click('Sửa bản nháp', row('Phí xe tháng 3'))
  await fill('#parking-fee-name', 'Phí xe tháng 4'); await fill('#parking-fee-month', '2037-04'); await fill('#parking-fee-due', '2037-04-20'); await fill('#parking-fee-description', 'Kiểm tra chuyển module')
  await click('Lưu thay đổi', modal); await wait(`!!(${row('Phí xe tháng 4')})`)
  await screenshot('parking-billing-desktop.png')
  await click('Phát hành', row('Phí xe tháng 4'))
  await call('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: true })
  await screenshot('parking-issue-mobile.png')
  await click('Phát hành khoản thu', modal)
  await wait(`document.querySelector('dialog[open]')?.innerText.includes('Dữ liệu xe')`)
  assert.equal(batches.find(b => b.month === '2037-04').feeId, null)
  await click('Phát hành', row('Phí xe tháng 4')); await click('Phát hành khoản thu', modal)
  await wait(`${row('Phí xe tháng 4')}?.innerText.includes('Đã phát hành')`)
  assert.equal(await evaluate(`${row('Phí xe tháng 4')}.innerText.includes('Sửa bản nháp')`), false)
  await click('Xem khoản thu', row('Phí xe tháng 4'))
  await wait(`document.querySelector('dialog[open]')?.innerText.includes('1.200.000')`)
  await evaluate(`document.querySelector('dialog[open] button[aria-label="Đóng hộp thoại"]').click()`)
  await click('Lịch sử giao dịch'); await wait(`!!document.querySelector('#history-title')`)
  assert.ok(requests.some(r => r.path === '/api/parking/finance/history' && r.query.feeCategory === 'PARKING'))
  await click('Thống kê', 'document.querySelector(".payments-page")')
  await wait(`!!document.querySelector('[aria-label="Thống kê phí gửi xe"]')`)
  assert.ok(requests.some(r => r.path === '/api/parking/finance/receivables' && r.query.feeCategory === 'PARKING'))
  assert.ok(requests.every(r => r.path !== '/api/parking/preview' && r.path !== '/api/parking/publish'))
  console.log('Parking billing UI passed: moved to garage, utility entry removed, year/month drafts, edit dates, issue without preview, stale vehicle data, published details/protection, separate history/statistics, desktop/mobile.')
} finally { await ui.close() }
