import assert from 'node:assert/strict'
import { browserFixture } from './browser-fixture.mjs'

for (const role of ['MANAGER', 'RESIDENT']) {
  const ui = await browserFixture(process.argv[2], process.argv[3], ({ path }) => {
    const reply = body => ({ body })
    if (path === '/api/account/me') return reply({ id: '1', full_name: 'Người dùng thử', roles: [role], status: 'ACTIVE' })
    if (path === '/api/statistics/fees') return reply({ items: [] })
    if (path === '/api/statistics/residents') return reply({ totals: { households: 0, residents: 0 } })
    if (path === '/api/fees/types') return reply([])
    if (path === '/api/resident-portal/billing') return reply({ householdCode: 'H-TEST', apartmentNumber: '601', invoices: [{ id: 1, name: 'Phí dịch vụ tháng 12', type: 'Phí dịch vụ', period: '2026-12-01', dueDate: '2026-12-31', amount: '100000.00', paid: '1000.00', remaining: '99000.00', status: 'PARTIAL' }], receipts: [{ invoiceId: 1, amount: '1000.00', recordedAt: '2026-12-20', status: 'ACTIVE' }] })
    if (path === '/api/resident-portal/voluntary') return reply({ householdCode: 'H-TEST', campaigns: [{ id: 2, name: 'Quỹ cộng đồng', startsOn: '2026-12-01', endsOn: '2026-12-31', open: true, contributed: '25000.00' }], receipts: [{ id: 3, voluntary_fee_id: 2, amount: '25000.00', recorded_at: '2026-12-20', status: 'ACTIVE' }] })
    return { status: 404, body: { message: 'Unexpected request: ' + path } }
  })
  try {
    const { wait, evaluate, click, screenshot, requests, call } = ui
    await wait(`!!document.querySelector('.sidebar-nav')`)
    assert.equal(await evaluate(`document.querySelector('.sidebar-nav').innerText.includes('Xác nhận thanh toán')`), false)
    if (role === 'RESIDENT') {
      await wait(`document.body.innerText.includes('Phí dịch vụ tháng 12')`)
      await click('Xem')
      await wait(`!!document.querySelector('dialog[open]')`)
      assert.equal(await evaluate(`document.querySelector('dialog[open]').innerText.includes('Lịch sử thanh toán')`), true)
      assert.equal(await evaluate(`!!document.querySelector('dialog[open] form, input[type="file"]')`), false)
      assert.equal(await evaluate(`document.body.innerText.includes('Gửi minh chứng')`), false)
      await screenshot('resident-billing-without-confirmation.png')
      await evaluate(`document.querySelector('dialog[open] button[aria-label="Đóng hộp thoại"]').click()`)
      await evaluate(`[...document.querySelectorAll('.service-tabs button')].find(b=>b.querySelector('strong')?.textContent==='Đóng góp tự nguyện').click()`)
      await wait(`document.body.innerText.includes('Quỹ cộng đồng')`)
      assert.equal(await evaluate(`document.body.innerText.includes('Lịch sử đóng góp')`), true)
      assert.equal(await evaluate(`!!document.querySelector('input[type="file"], form')`), false)
      await call('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: true })
      await screenshot('resident-donations-without-confirmation-mobile.png')
    } else { await wait(`!!document.querySelector('#dashboard-title')`); await screenshot('manager-without-confirmation-module.png') }
    assert.ok(requests.every(r => !r.path.includes('claims')))
  } finally { await ui.close() }
}
console.log('Removed confirmation UI passed: no staff module, no resident upload/submission, billing and donation history remain; desktop/mobile.')
