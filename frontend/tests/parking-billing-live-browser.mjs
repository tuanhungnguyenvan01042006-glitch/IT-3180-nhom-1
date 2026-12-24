import assert from 'node:assert/strict'
import { browserFixture } from './browser-fixture.mjs'

// Run only against the disposable backend seeded with the synthetic E2E-PARK household.
const backend = process.argv[4]
assert.ok(backend?.startsWith('http://127.0.0.1:') && !backend.endsWith(':8080'), 'Use a disposable test backend, never the user database')
const ui = await browserFixture(process.argv[2], process.argv[3], backend)
try {
  const { evaluate, wait, click, fill, screenshot, requests, call } = ui
  const login = await evaluate(`(async()=>{const c=await(await fetch('/api/auth/csrf')).json();const r=await fetch('/api/auth/login',{method:'POST',headers:{'Content-Type':'application/json',[c.headerName]:c.token},body:JSON.stringify({phoneNumber:'0900000002',password:'BlueMoon@123'})});return r.status})()`)
  assert.equal(login, 200)
  await evaluate('location.reload()'); await wait(`!!document.querySelector('.sidebar-nav')`)
  await click('Phí gửi xe', 'document.querySelector(".sidebar-nav")')
  await click('Tạo bản nháp khoản thu'); await wait(`!!document.querySelector('#parking-fee-month')`)
  const modal = 'document.querySelector("dialog[open]")'
  assert.equal(await evaluate(`!!document.querySelector('#parking-fee-cutoff')`), false)
  await fill('#parking-fee-name', 'Phí gửi xe tháng 08/2046')
  await fill('#parking-fee-month', '2046-08')
  await fill('#parking-fee-due', '2046-08-01')
  await fill('#parking-fee-description', 'Thử thực tế: 1 xe máy và 1 ô tô, không nhập ngày chốt')
  await screenshot('parking-form-no-cutoff.png')
  await click('Tạo bản nháp khoản thu', modal)
  const row = `[...document.querySelectorAll('.fee-current-list>li')].find(el=>el.innerText.includes('Phí gửi xe tháng 08/2046'))`
  await wait(`!!(${row})`)
  assert.ok((await evaluate(`${row}.innerText`)).includes('1.270.000'))
  assert.equal(requests.find(r => r.path === '/api/parking/batches' && r.method === 'POST')?.status, 201)
  assert.equal('cutoff' in requests.find(r => r.path === '/api/parking/batches' && r.method === 'POST').body, false)
  await click('Phát hành', row)
  await call('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: true })
  await screenshot('parking-live-issue-mobile.png')
  await click('Phát hành khoản thu', modal)
  await wait(`${row}?.innerText.includes('Đã phát hành')`)
  assert.equal(requests.find(r => r.path.endsWith('/2046-08/issue'))?.status, 204)
  await screenshot('parking-live-issued.png')
  await click('Xem khoản thu', row)
  await wait(`document.querySelector('dialog[open]')?.innerText.includes('E2E-PARK')`)
  assert.ok((await evaluate(`${modal}.innerText`)).includes('1.270.000'))
  const verification = await evaluate(`(async()=>{const d=await(await fetch('/api/parking/batches/2046-08')).json();const r=await(await fetch('/api/payments/receivables?scope=ALL&feeCategory=PARKING')).json();return {feeId:d.batch.feeId,lines:d.lines,total:d.batch.total,obligations:r.totalElements}})()`)
  assert.ok(verification.feeId); assert.equal(verification.lines.length, 1)
  assert.equal(verification.lines[0].bikes, 1); assert.equal(verification.lines[0].cars, 1)
  assert.equal(verification.total, '1270000.00'); assert.equal(verification.obligations, 1)
  console.log('Real browser + Spring + MySQL passed: filled name/month/due/description without cutoff; draft 201; direct issue 204; 1 bike + 1 car = 1,270,000 VND; 1 obligation with matching snapshots.')
} finally { await ui.close() }
