// UI interaction regression with a controlled API fixture. Backend rules are tested on MySQL separately.
// node tests/internal-fees-browser.mjs <frontend-dist> <artifact-directory>
import assert from 'node:assert/strict'
import { createServer } from 'node:http'
import { readFile, writeFile, mkdir, mkdtemp } from 'node:fs/promises'
import { resolve, join, sep, extname } from 'node:path'
import { tmpdir } from 'node:os'
import { spawn } from 'node:child_process'

const dist = resolve(process.argv[2])
const artifacts = resolve(process.argv[3])
await mkdir(artifacts, { recursive: true })
const types = [{ id: 1, code: 'MANAGEMENT', name: 'Phí quản lý', mandatory: true, calculation_method: 'AREA', unit_price: 7000, active: true }, { id: 2, code: 'SERVICE', name: 'Phí dịch vụ', mandatory: true, calculation_method: 'AREA', unit_price: 2500, active: true }]
let fees = [{ id: 7, name: 'Khoản nháp tháng 3', fee_type_id: 1, type_name: 'Phí quản lý', mandatory: true, published: false, description: null, due_date: '2037-01-31', unit_price: 7000, period_month: '2037-03-01' }]
fees.push({ ...fees[0], id: 9, fee_type_id: 2, type_name: 'Phí dịch vụ', name: 'Đã phát hành tháng 4', published: true, period_month: '2037-04-01', due_date: '2037-04-30' })
const preview = [{ householdId: '1', householdCode: 'H0001', area: '80.00', unitPrice: '7000.00', amount: '560000.00' }]
const requests = []
let stale = true
const server = createServer(async (req, res) => {
  try {
    const url = new URL(req.url, 'http://localhost')
    const reply = (body, status = 200) => { res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8' }); res.end(status === 204 ? '' : JSON.stringify(body)) }
    if (url.pathname.startsWith('/api/')) {
      let raw = ''; for await (const chunk of req) raw += chunk
      const body = raw ? JSON.parse(raw) : null
      requests.push({ method: req.method, path: url.pathname, query: Object.fromEntries(url.searchParams), body })
      if (url.pathname === '/api/account/me') return reply({ id: '1', full_name: 'Quản trị thử nghiệm', roles: ['MANAGER'], status: 'ACTIVE' })
      if (url.pathname === '/api/auth/csrf') return reply({ token: 'fixture', headerName: 'X-CSRF-TOKEN' })
      if (url.pathname === '/api/fees/types') return reply(types)
      if (url.pathname === '/api/fees') {
        if (req.method === 'GET') return reply(fees)
        const fee = { ...fees[0], id: 8, name: body.name, fee_type_id: body.feeTypeId, type_name: types.find(t => t.id === body.feeTypeId).name, mandatory: true, published: false, description: body.description, due_date: body.dueDate, unit_price: body.unitPrice, period_month: `${body.month}-01` }
        fees.push(fee); return reply(fee, 201)
      }
      const match = url.pathname.match(/^\/api\/fees\/(\d+)(?:\/(preview|publish))?$/)
      if (match) {
        const fee = fees.find(item => item.id === Number(match[1]))
        if (match[2] === 'preview') return reply(preview)
        if (match[2] === 'publish') {
          if (stale) { stale = false; preview[0] = { ...preview[0], area: '81.00', amount: '567000.00' }; return reply({ message: 'Dữ liệu đã thay đổi.' }, 409) }
          assert.deepEqual(body, preview); fee.published = true; return reply(null, 204)
        }
        if (req.method === 'PUT') { if (fee.published) return reply({ message: 'Không thể sửa khoản đã phát hành.' }, 409); Object.assign(fee, { name: body.name, due_date: body.dueDate, unit_price: body.unitPrice, fee_type_id: body.feeTypeId, type_name: types.find(t => t.id === body.feeTypeId).name, period_month: `${body.month}-01`, description: body.description }); return reply(null, 204) }
        if (req.method === 'DELETE') { if (fee.published) return reply({ message: 'Không thể xóa khoản đã phát hành.' }, 409); fees = fees.filter(item => item !== fee); return reply(null, 204) }
      }
      if (url.pathname === '/api/payments/receivables/options') return reply({ households: [], feeTypes: [], collectionPeriods: [{ id: '12', periodMonth: '2037-03-01', feeName: 'Quản lý tháng 3', feeTypeName: 'Phí quản lý' }, { id: '13', periodMonth: '2037-03-01', feeName: 'Dịch vụ tháng 3', feeTypeName: 'Phí dịch vụ' }] })
      if (url.pathname === '/api/payments/receivables') {
        const count = url.searchParams.get('collectionPeriodId') === '12' ? (url.searchParams.get('scope') === 'OVERDUE' ? 2 : 0) : 0
        const items = Array.from({ length: count }, (_, i) => ({ householdFeeId: String(90+i), householdId: String(i+1), householdCode: `H000${i+1}`, headName: `Hộ thử nghiệm ${i+1}`, apartmentNumber: `60${i+1}`, feeId: '20', feeName: 'Quản lý tháng 3', feeTypeName: 'Phí quản lý', collectionPeriodId: '12', periodMonth: '2037-03-01', dueDate: '2037-03-31', amountDue: '560000.00', paidAmount: i ? '100000.00' : '0.00', remainingAmount: i ? '460000.00' : '560000.00', status: i ? 'PARTIALLY_PAID' : 'UNPAID' }))
        return reply({ items, page: 0, size: 5, totalElements: count, totalPages: count ? 1 : 0, incompleteCount: count })
      }
      if (url.pathname === '/api/statistics/fees') return reply({ items: [] })
      if (url.pathname === '/api/statistics/residents') return reply({ totals: { households: 0, residents: 0 } })
      return reply({ message: `Unexpected fixture request: ${url.pathname}` }, 404)
    }
    const path = resolve(dist, '.' + (url.pathname === '/' ? '/index.html' : decodeURIComponent(url.pathname)))
    if (!path.startsWith(dist + sep)) { res.writeHead(403); res.end(); return }
    res.setHeader('Content-Type', { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.png': 'image/png' }[extname(path)] ?? 'application/octet-stream')
    res.end(await readFile(path))
  } catch (error) { res.writeHead(500); res.end(String(error)) }
})
await new Promise(done => server.listen(0, '127.0.0.1', done))
const origin = `http://127.0.0.1:${server.address().port}`
const profile = await mkdtemp(join(tmpdir(), 'bluemoon-internal-fees-'))
const browser = spawn(process.env.BROWSER_PATH ?? 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', ['--headless=new', '--disable-gpu', '--no-first-run', '--no-default-browser-check', '--remote-debugging-port=0', `--user-data-dir=${profile}`, 'about:blank'], { windowsHide: true, stdio: 'ignore' })
let socket
try {
  let port
  for (let i = 0; i < 100; i++) {
    try { port = (await readFile(join(profile, 'DevToolsActivePort'), 'utf8')).split('\n')[0]; break } catch { await new Promise(done => setTimeout(done, 100)) }
  }
  assert.ok(port, 'Browser must expose a debugging port')
  const target = await (await fetch(`http://127.0.0.1:${port}/json/new?${encodeURIComponent(origin)}`, { method: 'PUT' })).json()
  socket = new WebSocket(target.webSocketDebuggerUrl)
  await new Promise(done => socket.addEventListener('open', done, { once: true }))
  let id = 0
  const pending = new Map()
  socket.addEventListener('message', event => {
    const value = JSON.parse(event.data)
    if (pending.has(value.id)) { const { done, reject, timer } = pending.get(value.id); clearTimeout(timer); pending.delete(value.id); if (value.error) reject(Error(value.error.message)); else done(value.result) }
  })
  const call = (method, params = {}) => new Promise((done, reject) => {
    const key = ++id
    const timer = setTimeout(() => { pending.delete(key); reject(Error(`CDP timeout ${method}`)) }, 12000)
    pending.set(key, { done, reject, timer }); socket.send(JSON.stringify({ id: key, method, params }))
  })
  const evaluate = async expression => {
    const result = await call('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true })
    if (result.exceptionDetails) throw Error(JSON.stringify(result.exceptionDetails))
    return result.result.value
  }
  const wait = async expression => {
    for (let i = 0; i < 100; i++) { if (await evaluate(expression)) return; await new Promise(done => setTimeout(done, 100)) }
    throw Error(`Timed out: ${expression}\n${await evaluate('document.body.innerText')}`)
  }
  const click = async (text, scope = 'document') => {
    await wait(`!!(${scope})`)
    const selector = `[...${scope}.querySelectorAll('button')].find(b=>b.textContent.trim()===${JSON.stringify(text)}&&!b.disabled)`
    await wait(`!!(${selector})`); await evaluate(`${selector}.click()`)
  }
  const fill = async (selector, value) => {
    await evaluate(`(()=>{const el=document.querySelector(${JSON.stringify(selector)});Object.getOwnPropertyDescriptor(el.tagName==='SELECT'?HTMLSelectElement.prototype:el.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype:HTMLInputElement.prototype,'value').set.call(el,${JSON.stringify(value)});el.dispatchEvent(new Event(el.tagName==='SELECT'?'change':'input',{bubbles:true}))})()`)
  }
  const screenshot = async name => { const result = await call('Page.captureScreenshot', { format: 'png', captureBeyondViewport: false }); await writeFile(join(artifacts, name), Buffer.from(result.data, 'base64')) }
  await call('Page.enable'); await call('Runtime.enable')
  await call('Emulation.setDeviceMetricsOverride', { width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false })
  await click('Phí nội bộ', 'document.querySelector(".sidebar-nav")')
  await click('Danh sách khoản thu')
  await wait(`!!document.querySelector('#fee-list-year')`)
  await fill('#fee-list-year', '2037'); await fill('#fee-list-month', '03')
  await wait(`document.querySelector('.fee-current-list')?.innerText.includes('Khoản nháp tháng 3')`)
  assert.equal(await evaluate(`document.querySelectorAll('.fee-current-list > li').length`), 1)
  await fill('#fee-list-month', '04')
  await wait(`document.querySelector('.fee-current-list')?.innerText.includes('Đã phát hành tháng 4')`)
  assert.equal(await evaluate(`document.querySelector('.fee-current-list').innerText.includes('Xóa')`), false)
  await screenshot('published-desktop.png')
  await fill('#fee-list-month', '')
  await wait(`document.querySelectorAll('.fee-current-list > li').length === 2`)
  await fill('#fee-list-month', '03')
  await screenshot('drafts-desktop.png')
  await click('Sửa bản nháp')
  await fill('#fee-action-value', 'Nháp dịch vụ đã sửa')
  await fill('#draft-type', '2'); await fill('#draft-month', '2037-05'); await fill('#draft-due', '2037-04-30')
  const editsBefore = requests.filter(r => r.method === 'PUT').length
  await click('Lưu thay đổi', 'document.querySelector("dialog[open]")')
  await wait(`document.querySelector('#draft-due-error')?.innerText.includes('Hạn đóng không được trước tháng thu')`)
  assert.equal(requests.filter(r => r.method === 'PUT').length, editsBefore)
  await fill('#draft-due', '2037-05-31'); await fill('#draft-price', '3000'); await fill('#draft-description', 'Mô tả đã cập nhật')
  await screenshot('edit-draft-desktop.png')
  await call('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: true })
  assert.equal(await evaluate(`document.querySelector('dialog[open]').getBoundingClientRect().width <= innerWidth`), true)
  await evaluate(`document.querySelector('#draft-description').scrollIntoView({block:'center'})`)
  await screenshot('edit-draft-mobile.png')
  await call('Emulation.setDeviceMetricsOverride', { width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false })
  await click('Lưu thay đổi', 'document.querySelector("dialog[open]")')
  await wait(`document.querySelector('.fee-current-list')?.innerText.includes('31/05/2037')`)
  assert.deepEqual({ name: fees[0].name, type: fees[0].fee_type_id, month: fees[0].period_month, description: fees[0].description, price: fees[0].unit_price }, { name: 'Nháp dịch vụ đã sửa', type: 2, month: '2037-05-01', description: 'Mô tả đã cập nhật', price: '3000' })
  await call('Page.reload')
  await click('Phí nội bộ', 'document.querySelector(".sidebar-nav")')
  await click('Danh sách khoản thu')
  await wait(`!!document.querySelector('#fee-list-year')`)
  await fill('#fee-list-year', '2037'); await fill('#fee-list-month', '05')
  await click('Xóa bản nháp')
  await click('Xóa khoản thu', 'document.querySelector("dialog[open]")')
  await wait(`document.querySelector('dialog[open]')?.innerText.includes('Không có khoản thu phù hợp.')`)
  assert.equal(fees.length, 1)
  assert.equal(fees[0].published, true)
  await evaluate(`document.querySelector('dialog[open] button[aria-label="Đóng hộp thoại"]').click()`)
  await click('Tạo bản nháp khoản thu')
  await fill('#fee-type', '1'); await fill('#fee-name', 'Khoản thu tạo lại'); await fill('#fee-month', '2037-03'); await fill('#fee-due', '2037-01-31')
  const createsBefore = requests.filter(r => r.path === '/api/fees' && r.method === 'POST').length
  await click('Tạo bản nháp khoản thu', 'document.querySelector("dialog[open]")')
  await wait(`document.querySelector('#fee-due-error')?.innerText.includes('Không thể tạo bản nháp')`)
  assert.equal(requests.filter(r => r.path === '/api/fees' && r.method === 'POST').length, createsBefore)
  await screenshot('invalid-deadline.png')
  await fill('#fee-due', '2037-03-31')
  const previewsBefore = requests.filter(r => r.path.endsWith('/preview')).length
  await click('Tạo bản nháp khoản thu', 'document.querySelector("dialog[open]")')
  await wait(`document.querySelector('.fee-current-list')?.innerText.includes('Khoản thu tạo lại')`)
  assert.equal(requests.filter(r => r.path.endsWith('/preview')).length, previewsBefore)
  assert.equal(await evaluate(`!!document.querySelector('.fee-preview-content')`), false)
  await click('Xem trước và phát hành')
  await wait(`!!document.querySelector('.fee-preview-content')`)
  assert.equal(await evaluate(`document.body.innerText.includes('Tải lại dự tính')`), false)
  await click('Xác nhận phát hành')
  await click('Phát hành khoản thu', 'document.querySelector("dialog[open]")')
  await wait(`document.querySelector('.fee-preview-content')?.innerText.includes('567000.00')`)
  assert.equal(fees.find(f => f.id === 8).published, false)
  await click('Xác nhận phát hành')
  await click('Phát hành khoản thu', 'document.querySelector("dialog[open]")')
  await wait(`document.querySelector('.fee-current-list')?.innerText.includes('Đã phát hành')`)
  assert.equal(fees.find(f => f.id === 8).published, true)
  assert.equal(await evaluate(`document.querySelector('.fee-current-list').innerText.includes('Xóa')`), false)
  await evaluate(`document.querySelector('dialog[open] button[aria-label="Đóng hộp thoại"]').click()`)
  await click('Tìm kiếm và bộ lọc')
  await wait(`!!document.querySelector('#payment-period')`)
  assert.match(await evaluate(`document.querySelector('#payment-period').innerText`), /Quản lý tháng 3 · Phí quản lý · 03\/2037/)
  await fill('#payment-period', '12')
  assert.equal(await evaluate(`document.querySelector('#payment-status').value`), 'OUTSTANDING')
  await call('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: true })
  await screenshot('filters-mobile.png')
  assert.equal(await evaluate(`document.querySelector('dialog[open]').getBoundingClientRect().width <= innerWidth`), true)
  await click('Áp dụng bộ lọc')
  await wait(`document.querySelector('.payment-notice')?.innerText.includes('2 hộ còn nợ')`)
  assert.equal(await evaluate(`document.querySelectorAll('[aria-labelledby="overdue-title"] tbody tr').length`), 2)
  const filtered = requests.filter(item => item.path === '/api/payments/receivables' && item.query.collectionPeriodId === '12')
  assert.deepEqual(new Set(filtered.map(item => item.query.scope)), new Set(['ACTIVE', 'OVERDUE']))
  assert.ok(filtered.every(item => item.query.status === 'OUTSTANDING'))
  await screenshot('filtered-mobile.png')
  await writeFile(join(artifacts, 'result.json'), JSON.stringify({ passed: true, checks: ['year and month filters', 'published fee has no delete action', 'restore draft after reload', 'edit all draft fields', 'invalid edit date blocked', 'delete draft', 'invalid create shows error without POST', 'create draft without fetching preview', 'refresh stale publication', 'publish refreshed values', 'distinct collection labels', 'outstanding filter in both scopes', 'mobile dialog fits viewport'], apiMode: 'controlled fixture' }, null, 2))
  console.log('Internal fee UI checks passed; artifacts:', artifacts)
} finally {
  socket?.close(); browser.kill(); await new Promise(done => server.close(done))
}
