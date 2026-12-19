// Real session/CSRF browser integration. The proxy forwards cookies without adding authorization.
import { createServer, request as proxyRequest } from 'node:http'
import { readFile, mkdtemp, mkdir, writeFile } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { resolve, join, extname, sep } from 'node:path'
import { spawn } from 'node:child_process'
import { randomUUID } from 'node:crypto'
import assert from 'node:assert/strict'

const [backend, distArgument, artifactsArgument] = process.argv.slice(2)
const dist = resolve(distArgument)
const artifacts = resolve(artifactsArgument)
const accounts = JSON.parse(process.env.BLUEMOON_BROWSER_ACCOUNTS)
await mkdir(artifacts, { recursive: true })
const server = createServer(async (req, res) => {
  try {
    if (req.url.startsWith('/api/')) {
      const upstream = proxyRequest(new URL(req.url, backend), { method: req.method, headers: { ...req.headers, host: new URL(backend).host } }, response => {
        res.writeHead(response.statusCode, response.headers)
        response.pipe(res)
      })
      upstream.on('error', () => { res.writeHead(503); res.end('Backend unavailable') })
      req.pipe(upstream)
      return
    }
    const path = resolve(dist, '.' + decodeURIComponent(req.url.split('?')[0] === '/' ? '/index.html' : req.url.split('?')[0]))
    if (!path.startsWith(dist + sep)) { res.writeHead(403); res.end(); return }
    res.setHeader('Content-Type', { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css' }[extname(path)] ?? 'application/octet-stream')
    res.end(await readFile(path))
  } catch { res.writeHead(503); res.end('Test server unavailable') }
})
await new Promise(done => server.listen(0, '127.0.0.1', done))
const origin = process.env.BLUEMOON_BROWSER_ORIGIN ?? `http://127.0.0.1:${server.address().port}`
const profile = await mkdtemp(join(tmpdir(), 'bluemoon-integration-edge-'))
const executable = process.env.BROWSER_PATH ?? 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe'
const browser = spawn(executable, ['--headless=new', '--disable-gpu', '--no-first-run', '--no-default-browser-check', '--remote-debugging-port=0', '--remote-debugging-address=127.0.0.1', `--user-data-dir=${profile}`, 'about:blank'], { windowsHide: true, stdio: 'ignore' })
let socket
try {
  let port
  for (let attempt = 0; attempt < 100; attempt++) {
    try { port = (await readFile(join(profile, 'DevToolsActivePort'), 'utf8')).split('\n')[0]; break } catch { await new Promise(done => setTimeout(done, 100)) }
  }
  assert.ok(port, 'Headless browser must expose a debugging port')
  const target = await (await fetch(`http://127.0.0.1:${port}/json/new?${encodeURIComponent(origin)}`, { method: 'PUT' })).json()
  socket = new WebSocket(target.webSocketDebuggerUrl)
  await new Promise((done, reject) => { socket.addEventListener('open', done, { once: true }); socket.addEventListener('error', reject, { once: true }) })
  let id = 0
  const pending = new Map()
  socket.addEventListener('message', event => {
    const value = JSON.parse(event.data)
    if (value.id && pending.has(value.id)) { const { done, reject, timer } = pending.get(value.id); clearTimeout(timer); pending.delete(value.id); if (value.error) reject(new Error(value.error.message)); else done(value.result) }
  })
  const call = (method, params = {}) => new Promise((done, reject) => {
    const key = ++id
    const timer = setTimeout(() => { pending.delete(key); reject(new Error(`CDP timeout: ${method}`)) }, 12000)
    pending.set(key, { done, reject, timer }); socket.send(JSON.stringify({ id: key, method, params }))
  })
  const evaluate = async expression => {
    const value = await call('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true })
    if (value.exceptionDetails) throw new Error('Browser evaluation failed')
    return value.result.value
  }
  const wait = async expression => {
    for (let attempt = 0; attempt < 100; attempt++) { if (await evaluate(`!!(${expression})`)) return; await new Promise(done => setTimeout(done, 100)) }
    throw new Error(`Browser assertion timed out: ${expression}\n${await evaluate('document.body.innerText')}`)
  }
  const click = async text => {
    const button = `[...document.querySelectorAll('button')].find(b=>b.textContent.trim()===${JSON.stringify(text)} && !b.disabled)`
    await wait(`!!(${button})`)
    return evaluate(`${button}.click()`)
  }
  const clickSelector = async selector => {
    const button = `document.querySelector(${JSON.stringify(selector)})`
    await wait(`!!(${button}) && !(${button}).disabled`)
    await evaluate(`${button}.click()`)
  }
  const fill = (selector, value, select = false) => evaluate(`(()=>{const input=document.querySelector(${JSON.stringify(selector)});const prototype=input.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype:${select ? 'HTMLSelectElement' : 'HTMLInputElement'}.prototype;Object.getOwnPropertyDescriptor(prototype,'value').set.call(input,${JSON.stringify(value)});input.dispatchEvent(new Event('${select ? 'change' : 'input'}',{bubbles:true}));})()`)
  const screenshot = async name => { const value = await call('Page.captureScreenshot', { format: 'png' }); await writeFile(join(artifacts, name), Buffer.from(value.data, 'base64')) }
  const api = (path, method = 'GET', body) => evaluate(`(async()=>{const headers={'Content-Type':'application/json'};if('${method}'!=='GET'){const csrf=await fetch('/api/auth/csrf').then(r=>r.json());headers[csrf.headerName]=csrf.token}const response=await fetch(${JSON.stringify(path)},{method:'${method}',headers,body:${body === undefined ? 'undefined' : JSON.stringify(JSON.stringify(body))}});const text=await response.text();return {status:response.status,value:text?JSON.parse(text):null}})()`)
  const verifyXssPayloads = async () => {
    const code = `XSS-${Date.now().toString(36).toUpperCase()}`
    const storedXss = '<img src=x onerror="window.__bluemoonXssExecuted=true">'
    const xssApartment = await api('/api/apartments', 'POST', {
      apartmentNumber: code, floor: 6, area: '75.50',
    })
    assert.equal(xssApartment.status, 201)
    const xssHousehold = await api('/api/households', 'POST', {
      apartmentId: xssApartment.value.id,
      head: {
        fullName: storedXss,
        dateOfBirth: '1990-01-01',
        gender: 'OTHER',
        identityNumber: String(Date.now()).slice(-12),
      },
    })
    assert.equal(xssHousehold.status, 201)
    const storedHousehold = (await api('/api/households?size=100')).value.items
      .find(item => item.apartmentId === xssApartment.value.id)
    assert.ok(storedHousehold)
    assert.equal((await api('/api/residents/' + storedHousehold.headResidentId)).value.fullName, storedXss)
    await evaluate('window.__bluemoonXssExecuted=false')
    await click('Hộ gia đình và nhân khẩu')
    await wait(`document.querySelector('[aria-label="Danh sách hộ gia đình"]')?.getAttribute('aria-busy')==='false'`)
    await click('Tra cứu hộ gia đình')
    await fill('#search-code', storedHousehold.code)
    await fill('#search-headName', storedXss)
    await click('Tìm kiếm')
    await wait(`document.querySelector('[aria-label="Danh sách hộ gia đình"] tbody')?.textContent.includes(${JSON.stringify(storedXss)})`)
    assert.equal(await evaluate(`document.querySelectorAll('img[src="x"][onerror]').length`), 0)
    assert.ok(await evaluate(`document.querySelector('[aria-label="Danh sách hộ gia đình"] tbody').innerHTML.includes('&lt;img')`))
    await new Promise(done => setTimeout(done, 500))
    assert.equal(await evaluate('window.__bluemoonXssExecuted'), false)

    const reflectedXss = '<svg onload="window.__bluemoonXssExecuted=true"></svg>'
    await click('Tra cứu hộ gia đình')
    await fill('#search-headName', reflectedXss)
    await click('Tìm kiếm')
    await wait(`document.querySelector('[aria-label="Danh sách hộ gia đình"] .empty')`)
    assert.equal(await evaluate(`document.querySelectorAll('svg[onload]').length`), 0)
    await new Promise(done => setTimeout(done, 500))
    assert.equal(await evaluate('window.__bluemoonXssExecuted'), false)
  }
  const login = async role => {
    await wait(`!!document.querySelector('#login-phone')`)
    await fill('#login-phone', accounts[role].phoneNumber); await fill('#login-password', accounts[role].password)
    await evaluate(`document.querySelector('#login-phone').form.querySelector('button').click()`)
  }
  const openApartments = async () => {
    await click('Căn hộ')
    await wait(`document.querySelector('[aria-label="Danh sách căn hộ"]')?.getAttribute('aria-busy')==='false'`)
  }
  const addApartment = async code => {
    await click('Thêm căn hộ')
    await fill('#apartment-apartmentNumber', code); await fill('#apartment-floor', '6'); await fill('#apartment-area', '75.50')
    await click('Lưu căn hộ')
    await wait(`document.querySelector('.apartments > [role="status"]')?.textContent === 'Đã thêm căn hộ.'`)
    await fill('.apartment-filters input', code)
    await clickSelector('form.apartment-card button[type="submit"]')
    await wait(`!!document.querySelector('tr[data-code="${code}"]')`)
  }
  await call('Page.enable'); await call('Runtime.enable')
  await call('Emulation.setDeviceMetricsOverride', { width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false })
  await login('manager')
  await wait(`!!document.querySelector('.dashboard-page')`)
  if (process.env.BLUEMOON_XSS_ONLY === 'true') {
    await verifyXssPayloads()
    console.log('PASS stored and reflected XSS payloads remain text in household search UI')
  } else {
  await click('Hồ sơ cá nhân')
  await fill('#current-password', 'incorrect-secret')
  await fill('#new-password', 'newpassword123')
  await evaluate(`document.querySelector('#current-password').form.querySelector('button').click()`)
  await wait(`document.querySelector('[role="alert"]')?.textContent.includes('Mật khẩu hiện tại không đúng.')`)
  assert.ok(await evaluate(`!!document.querySelector('#current-password')`), 'Rejected change must keep the session')
  const changedPassword = randomUUID()
  await fill('#current-password', accounts.manager.password)
  await fill('#new-password', changedPassword)
  await evaluate(`document.querySelector('#current-password').form.querySelector('button').click()`)
  await wait(`!!document.querySelector('#login-phone') && document.body.innerText.includes('Đã đổi mật khẩu.')`)
  accounts.manager.password = changedPassword
  await login('manager')
  await wait(`!!document.querySelector('.dashboard-page')`)
  console.log('PASS E2E-01 login, rejected password change and successful sign-in after changing password')
  await openApartments()
  const code = `UI-${Date.now().toString(36).toUpperCase()}`
  await addApartment(code)
  await click('Thêm căn hộ'); await fill('#apartment-apartmentNumber', code); await fill('#apartment-floor', '6'); await fill('#apartment-area', '75.50'); await click('Lưu căn hộ')
  await wait(`document.querySelector('form [role="alert"]')?.textContent.includes('đã tồn tại')`)
  assert.equal(await evaluate(`document.querySelector('#apartment-area').value`), '75.50')
  await click('Hủy')
  await evaluate(`document.querySelector('tr[data-code="${code}"] button').click()`)
  assert.equal(await evaluate(`document.querySelector('#apartment-apartmentNumber').readOnly`), false)
  await fill('#apartment-floor', '7'); await fill('#apartment-area', '80.25'); await click('Lưu căn hộ')
  await wait(`document.querySelector('tr[data-code="${code}"]')?.textContent.includes('80.25')`)
  await evaluate(`document.querySelector('tr[data-code="${code}"] button.danger-link').click()`)
  await wait(`document.querySelector('dialog')?.open`); await click('Xác nhận ngừng sử dụng')
  await wait(`document.querySelector('tr[data-code="${code}"] .badge')?.textContent==='Ngừng sử dụng' && !document.querySelector('dialog')?.open`)
  await screenshot('apartments-desktop.png')
  await call('Emulation.setDeviceMetricsOverride', { width: 320, height: 850, deviceScaleFactor: 1, mobile: true })
  await wait('window.innerWidth===320')
  assert.ok(await evaluate('document.documentElement.scrollWidth<=window.innerWidth+1'), 'Mobile page must not overflow horizontally')
  await screenshot('apartments-mobile.png')
  await call('Emulation.setDeviceMetricsOverride', { width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false })
  console.log('PASS E2E-02 apartment create, duplicate, edit, deactivate and mobile layout')

  const apartmentCode = code + '-H'
  await addApartment(apartmentCode)
  const apartment = (await api('/api/apartments?apartmentNumber=' + apartmentCode)).value.items.find(a => a.apartmentNumber === apartmentCode)
  assert.ok(apartment)
  await click('Hộ gia đình và nhân khẩu')
  await wait(`document.querySelector('[aria-label="Danh sách hộ gia đình"]')?.getAttribute('aria-busy')==='false'`)
  await click('Thêm hộ gia đình')
  await fill('#household-apartment', apartment.id, true)
  await fill('#household-note', 'Ghi chu kiem thu')
  await fill('#head-name', 'Cu Dan Kiem Thu'); await fill('#head-dob', '1990-01-01')
  await fill('#head-identity', '123'); await click('Thêm hộ')
  await wait(`document.querySelector('#head-identity')?.getAttribute('aria-invalid')==='true'`)
  await fill('#head-identity', '012345678980')
  await click('Thêm hộ')
  await wait(`document.querySelector('dialog[open]')?.innerText.includes('Đã thêm hộ gia đình và chủ hộ.')`)
  await screenshot('household-active.png')
  const household = (await api('/api/households?size=100')).value.items.find(h => h.apartmentId === apartment.id)
  assert.equal(household.status, 'ACTIVE'); assert.ok(household.headResidentId)
  assert.match(household.code, /^H\d{4,}$/)
  assert.equal(household.note, 'Ghi chu kiem thu')
  const resident = (await api('/api/residents/' + household.headResidentId)).value
  assert.equal(resident.fullName, 'Cu Dan Kiem Thu'); assert.equal(resident.relationship, 'HEAD')
  await clickSelector('dialog[open] button[aria-label="Đóng chi tiết hộ"]')
  console.log('PASS E2E-03 create an active household with its head, generated code and identity validation')

  await verifyXssPayloads()
  console.log('PASS stored and reflected XSS payloads remain text in household search UI')

  // Search and personal edit use the UI and the real database. The CCCD field is not required for editing.
  await click('Tra cứu hộ gia đình')
  await fill('#search-code', household.code); await fill('#search-headName', 'Cu Dan'); await fill('#search-apartmentCode', apartmentCode)
  await click('Tìm kiếm')
  await wait(`document.querySelector('[aria-label="Danh sách hộ gia đình"]')?.getAttribute('aria-busy')==='false' && document.body.innerText.includes('Cu Dan Kiem Thu')`)
  assert.equal(await evaluate(`document.querySelector('[aria-label="Danh sách hộ gia đình"] tbody').rows.length`), 1)
  await click('Quản lý')
  await clickSelector('button[aria-label="Sửa thông tin Cu Dan Kiem Thu"]')
  assert.equal(await evaluate(`document.querySelectorAll('dialog[open]').length`), 1)
  await fill('#edit-member-fullName', 'Cu Dan Da Sua')
  await fill('#edit-member-dateOfBirth', '2099-01-01'); await click('Lưu nhân khẩu')
  await wait(`document.querySelector('#edit-member-dateOfBirth-error')?.textContent.includes('tương lai')`)
  await fill('#edit-member-dateOfBirth', '1990-01-01')
  await evaluate(`document.querySelector('#edit-member-fullName').form.querySelector('input[type="checkbox"]').click()`)
  await fill('#edit-member-identity', '123'); await click('Lưu nhân khẩu')
  await wait(`document.querySelector('#edit-member-identity-error')?.textContent.includes('12 chữ số')`)
  await fill('#edit-member-identity', '012345678990')
  await click('Lưu nhân khẩu')
  await wait(`!!document.querySelector('button[aria-label="Sửa thông tin Cu Dan Da Sua"]')`)
  assert.equal((await api('/api/residents/' + household.headResidentId)).value.fullName, 'Cu Dan Da Sua')
  await clickSelector('dialog[open] button[aria-label="Đóng chi tiết hộ"]')
  await click('Tra cứu hộ gia đình')
  await fill('#search-headName', 'Nobody'); await click('Tìm kiếm')
  await wait(`document.querySelector('[aria-label="Danh sách hộ gia đình"]')?.getAttribute('aria-busy')==='false' && document.querySelector('[aria-label="Danh sách hộ gia đình"] .empty')`)
  await click('Tra cứu hộ gia đình'); await click('Xóa bộ lọc')
  const householdList = `document.querySelector('[aria-label="Danh sách hộ gia đình"]')`
  const matchingHousehold = `[...(${householdList}?.querySelectorAll('tbody tr') ?? [])].some(row => row.cells[0].textContent === ${JSON.stringify(household.code)} && row.cells[3].textContent === 'Cu Dan Da Sua')`
  const resetList = (await api('/api/households?size=10&sort=code,asc')).value
  let foundAfterReset = false
  for (let page = 1; page <= resetList.totalPages; page++) {
    await wait(`${householdList}?.getAttribute('aria-busy') === 'false' && ${householdList}.querySelector('nav span')?.textContent === 'Trang ${page} / ${resetList.totalPages}'`)
    if (await evaluate(matchingHousehold)) {
      foundAfterReset = true
      break
    }
    if (page < resetList.totalPages) await click('Trang sau')
  }
  assert.ok(foundAfterReset, 'The edited household is visible in the unfiltered paginated list')
  console.log('PASS E2E-04 combined household search/reset and resident editing with date and identity validation')

  await click('Tạm trú, tạm vắng')
  await wait(`!!document.querySelector('#scope-household option[value="${household.id}"]')`)
  await fill('#scope-household', household.id, true)
  await wait(`!!document.querySelector('#scope-resident option[value="${household.headResidentId}"]')`)
  await fill('#scope-resident', household.headResidentId, true)
  await fill('#residence-startDate', '2026-01-01'); await fill('#residence-endDate', '2025-12-31')
  await click('Đăng ký cư trú'); await wait(`document.querySelector('#residence-endDate-error')?.textContent.includes('không trước')`)
  await fill('#residence-endDate', '')
  await click('Đăng ký cư trú'); await wait(`document.body.innerText.includes('Đã đăng ký hồ sơ cư trú.')`)
  let record = (await api('/api/residence-records?residentId=' + household.headResidentId)).value.items[0]
  assert.equal(record.type, 'TEMPORARY_STAY'); assert.equal(record.endDate, null); assert.equal(record.status, 'ACTIVE')
  await click('Đăng ký cư trú'); await wait(`document.querySelector('[role="alert"]')?.textContent.includes('trùng hồ sơ')`)
  await evaluate(`window.confirm=()=>true`)
  await click('Kết thúc #' + record.id); await fill('#residence-end', '2026-01-01'); await click('Xác nhận hồ sơ')
  await wait(`document.querySelector('[aria-label="Danh sách cư trú"] .member-list')?.textContent.includes('Đã kết thúc')`)
  await fill('#residence-type', 'TEMPORARY_ABSENCE', true); await fill('#residence-startDate', '2090-01-01')
  await click('Đăng ký cư trú'); await wait(`document.querySelector('[aria-label="Danh sách cư trú"] .member-list')?.textContent.includes('Sắp diễn ra')`)
  record = (await api('/api/residence-records?residentId=' + household.headResidentId + '&status=SCHEDULED')).value.items[0]
  await click('Hủy #' + record.id); await fill('#residence-reason', 'Huy kiem thu'); await click('Xác nhận hồ sơ')
  await wait(`document.body.innerText.includes('Lý do hủy: Huy kiem thu')`)
  await fill('#residence-status-filter', 'CANCELLED', true)
  await wait(`document.querySelector('[aria-label="Danh sách cư trú"]')?.getAttribute('aria-busy')==='false' && document.querySelector('[aria-label="Danh sách cư trú"] h2')?.textContent.includes('1')`)
  await call('Emulation.setDeviceMetricsOverride', { width: 320, height: 850, deviceScaleFactor: 1, mobile: false })
  assert.ok(await evaluate(`document.documentElement.scrollWidth<=document.documentElement.clientWidth`), 'Residence page fits 320px including scrollbars')
  await screenshot('residence-320.png')
  console.log('PASS E2E-05 residence registration, overlap, end, cancellation, filter and mobile layout')
  await call('Emulation.setDeviceMetricsOverride', { width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false })

  // Target households/apartments are setup via the same authenticated APIs; every change command below uses the form.
  const destinationApartment = (await api('/api/apartments', 'POST', { apartmentNumber: code + '-DST', floor: 6, area: '65.00' })).value
  const splitApartment = (await api('/api/apartments', 'POST', { apartmentNumber: code + '-SPL', floor: 6, area: '65.00' })).value
  const destinationResponse = await api('/api/households', 'POST', { apartmentId: destinationApartment.id,
    head: { fullName: 'Chu Ho Dich', dateOfBirth: '1980-01-01', gender: 'OTHER', identityNumber: '012345678981' } })
  assert.equal(destinationResponse.status, 201)
  const destination = destinationResponse.value
  await click('Biến động nhân khẩu')
  await wait(`!!document.querySelector('#scope-household option[value="${household.id}"]')`)
  await fill('#scope-household', household.id, true)
  const submitChange = async reason => {
    await fill('#change-reason', reason); await click('Ghi nhận biến động')
    await wait(`!!document.querySelector('.success')?.textContent.includes('Đã ghi nhận biến động')`)
    await wait(`!![...document.querySelectorAll('button')].find(b=>b.textContent==='Ghi nhận biến động'&&!b.disabled)`)
  }
  const chooseResident = async id => { await wait(`!!document.querySelector('#scope-resident option[value="${id}"]')`); await fill('#scope-resident', id, true) }
  await fill('#change-fullName', 'Nguoi Bien Dong'); await fill('#change-dateOfBirth', '2000-01-01')
  await submitChange('Them nhan khau kiem thu')
  const newcomer = (await api('/api/residents?householdId=' + household.id)).value.items.find(r => r.fullName === 'Nguoi Bien Dong')
  assert.ok(newcomer)
  await chooseResident(newcomer.id); await fill('#change-type', 'MOVE_OUT', true)
  await submitChange('Chuyen di kiem thu')
  assert.equal((await api('/api/residents/' + newcomer.id)).value.status, 'INACTIVE')
  await chooseResident(newcomer.id); await fill('#change-type', 'MOVE_IN', true); await fill('#change-target', household.id, true)
  await submitChange('Chuyen den kiem thu')
  assert.equal((await api('/api/residents/' + newcomer.id)).value.status, 'ACTIVE')
  await chooseResident(newcomer.id); await fill('#change-type', 'HEAD_CHANGE', true)
  await submitChange('Doi chu ho kiem thu')
  assert.equal((await api('/api/households/' + household.id)).value.headResidentId, newcomer.id)
  await chooseResident(household.headResidentId); await fill('#change-type', 'TRANSFER', true); await fill('#change-target', destination.id, true)
  await submitChange('Chuyen ho kiem thu')
  assert.equal((await api('/api/residents/' + household.headResidentId)).value.householdId, destination.id)
  await fill('#change-type', 'ADD', true); await fill('#change-fullName', 'Nguoi Tach Ho'); await fill('#change-dateOfBirth', '2001-01-01')
  await submitChange('Them nguoi tach ho')
  const splitting = (await api('/api/residents?householdId=' + household.id)).value.items.find(r => r.fullName === 'Nguoi Tach Ho')
  await fill('#change-type', 'SPLIT', true)
  await wait(`!!document.querySelector('#change-source-head option[value="${newcomer.id}"]')`)
  await evaluate(`[...document.querySelectorAll('.change-fields input[type="checkbox"]')].find(input=>input.closest('label').textContent.includes('ID ${splitting.id})')).click()`)
  await fill('#change-source-head', newcomer.id, true); await fill('#change-target-head', splitting.id, true)
  await fill('#change-apartment', splitApartment.id, true)
  await submitChange('Tach ho kiem thu')
  const movedResident = (await api('/api/residents/' + splitting.id)).value
  assert.notEqual(movedResident.householdId, household.id)
  const splitHousehold = (await api('/api/households/' + movedResident.householdId)).value
  assert.equal(splitHousehold.headResidentId, splitting.id)
  assert.equal(splitHousehold.apartmentId, splitApartment.id)
  await wait(`document.querySelector('[aria-label="Lịch sử biến động"] .change-timeline')?.textContent.includes('Tách hộ')`)
  await fill('#history-type', 'SPLIT', true)
  await wait(`document.querySelector('[aria-label="Lịch sử biến động"]')?.getAttribute('aria-busy')==='false' && document.querySelectorAll('.change-timeline li').length===2`)
  await call('Emulation.setDeviceMetricsOverride', { width: 320, height: 850, deviceScaleFactor: 1, mobile: false })
  assert.ok(await evaluate(`document.documentElement.scrollWidth<=document.documentElement.clientWidth`), 'Changes page fits 320px including scrollbars')
  await screenshot('changes-320.png')
  console.log('PASS E2E-06 resident movements and split history')
  await call('Emulation.setDeviceMetricsOverride', { width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false })

  // End the real session outside the app, then trigger the shared client's 401 handling.
  assert.equal((await api('/api/auth/logout', 'POST', {})).status, 200)
  await click('Căn hộ'); await wait(`!!document.querySelector('#login-phone')`)
  await login('viewer'); await click('Hồ sơ cá nhân')
  await wait(`document.body.innerText.includes('Thông tin cá nhân')`)
  assert.equal(await evaluate(`[...document.querySelectorAll('.sidebar-nav button')].some(button => button.textContent.trim() === 'Căn hộ')`), false)
  assert.equal((await api('/api/apartments')).status, 403)
  assert.equal((await api('/api/households')).status, 403)
  assert.equal((await api('/api/residents?householdId=' + household.id)).status, 403)
  await click('Đăng xuất'); await wait(`!!document.querySelector('#login-phone')`)
  for (const role of ['pending', 'locked']) {
    await login(role)
    await wait(`document.querySelector('[role="alert"]')?.textContent.includes('chưa được cấp quyền')`)
    assert.ok(await evaluate(`!!document.querySelector('#login-phone')`))
  }
  await login('admin'); await wait(`!!document.querySelector('.dashboard-page')`)
  await openApartments(); await click('Quản lý tài khoản')
  await wait(`!!document.querySelector('.users-card')`)
  await screenshot('admin-users.png')
  await click('Đăng xuất')
  console.log('PASS E2E-07 session expiry, restricted accounts and admin navigation')
  console.log('PASS real session/CSRF/roles, account/password regression, apartments/households/residents, combined search/reset, personal edit/date/CCCD validation, residence both types/open end/overlap/end/cancel/filter, ADD/MOVE_OUT/MOVE_IN/HEAD_CHANGE/TRANSFER/SPLIT with history, 320px layouts.')
  await call('Browser.close').catch(() => {})
  }
} finally {
  socket?.close(); browser.kill(); server.closeAllConnections(); await new Promise(done => server.close(done))
}
