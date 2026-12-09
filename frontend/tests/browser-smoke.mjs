// Test-only browser harness: serves a built frontend and proxies to a Spring test server.
// The authorization header below exists ONLY in test source, never in the app bundle.
import { createServer } from 'node:http'
import { readFile, mkdtemp, mkdir, writeFile } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { resolve, join, extname, sep } from 'node:path'
import { spawn } from 'node:child_process'
import assert from 'node:assert/strict'

const [backend, distArgument, artifactsArgument] = process.argv.slice(2)
const dist = resolve(distArgument)
const artifacts = resolve(artifactsArgument)
await mkdir(artifacts, { recursive: true })
let access = 'write'
const server = createServer(async (req, res) => {
  try {
    if (req.url.startsWith('/api/')) {
      if (access === 'empty') { res.setHeader('Content-Type', 'application/json'); res.end(JSON.stringify({ items: [], page: 0, size: 10, totalElements: 0, totalPages: 0 })); return }
      if (access === 'delay') await new Promise(done => setTimeout(done, 600))
      const chunks = []
      for await (const chunk of req) chunks.push(chunk)
      const headers = { ...req.headers }
      delete headers.host
      if (access) headers['X-Test-Access'] = access === 'delay' ? 'write' : access
      const result = await fetch(backend + req.url, { method: req.method, headers, body: ['GET', 'HEAD'].includes(req.method) ? undefined : Buffer.concat(chunks) })
      res.writeHead(result.status, { 'Content-Type': result.headers.get('content-type') ?? 'application/json' })
      res.end(Buffer.from(await result.arrayBuffer())); return
    }
    const path = resolve(dist, '.' + decodeURIComponent(req.url.split('?')[0] === '/' ? '/index.html' : req.url.split('?')[0]))
    if (!path.startsWith(dist + sep)) { res.writeHead(403); res.end(); return }
    res.setHeader('Content-Type', { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css' }[extname(path)] ?? 'application/octet-stream')
    res.end(await readFile(path))
  } catch (error) { res.writeHead(503); res.end('Test proxy unavailable: ' + error.message) }
})
await new Promise(done => server.listen(0, '127.0.0.1', done))
const origin = `http://127.0.0.1:${server.address().port}`
const profile = await mkdtemp(join(tmpdir(), 'bluemoon-us05-edge-'))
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
    if (value.exceptionDetails) throw new Error(JSON.stringify(value.exceptionDetails))
    return value.result.value
  }
  const wait = async expression => {
    for (let attempt = 0; attempt < 100; attempt++) { if (await evaluate(expression)) return; await new Promise(done => setTimeout(done, 100)) }
    throw new Error(`Browser assertion timed out: ${expression}\n${await evaluate('document.body.innerText')}`)
  }
  const click = text => evaluate(`[...document.querySelectorAll('button')].find(b=>b.textContent.trim()===${JSON.stringify(text)} && !b.disabled).click()`)
  const fill = (name, value) => evaluate(`(()=>{const input=document.querySelector('#apartment-${name}');Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set.call(input,${JSON.stringify(value)});input.dispatchEvent(new Event('input',{bubbles:true}));})()`)
  const screenshot = async name => { const value = await call('Page.captureScreenshot', { format: 'png' }); await writeFile(join(artifacts, name), Buffer.from(value.data, 'base64')) }
  await call('Page.enable'); await call('Runtime.enable')
  await call('Emulation.setDeviceMetricsOverride', { width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false })
  await wait(`document.querySelector('[aria-label="Danh sách căn hộ"]')?.getAttribute('aria-busy')==='false'`)
  await click('Thêm căn hộ')
  await wait(`document.activeElement?.id==='apartment-code'`)
  await call('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Tab', code: 'Tab', windowsVirtualKeyCode: 9 })
  await call('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Tab', code: 'Tab', windowsVirtualKeyCode: 9 })
  assert.equal(await evaluate('document.activeElement?.id'), 'apartment-floor', 'Form must support keyboard navigation')
  const code = `UI-${Date.now().toString(36).toUpperCase()}`
  await fill('code', code); await fill('floor', '2'); await fill('area', '0'); await click('Lưu căn hộ')
  await wait(`!!document.querySelector('#area-error')`)
  await screenshot('apartments-form.png')
  await fill('area', '75.50'); await click('Lưu căn hộ')
  await wait(`!!document.querySelector('tr[data-code="${code}"]')`)
  await click('Thêm căn hộ'); await fill('code', code); await fill('floor', '2'); await fill('area', '75.50'); await click('Lưu căn hộ')
  await wait(`document.querySelector('form [role="alert"]')?.textContent.includes('đã tồn tại')`)
  assert.equal(await evaluate(`document.querySelector('#apartment-area').value`), '75.50', 'Conflict must preserve the form')
  await click('Hủy')
  await evaluate(`document.querySelector('tr[data-code="${code}"] button').click()`)
  assert.equal(await evaluate(`document.querySelector('#apartment-code').readOnly`), true)
  await fill('floor', '3'); await fill('area', '80.25'); await click('Lưu căn hộ')
  await wait(`document.querySelector('tr[data-code="${code}"]')?.textContent.includes('80.25')`)
  await evaluate(`document.querySelector('tr[data-code="${code}"] button.danger-link').click()`)
  await wait(`document.querySelector('dialog')?.open`)
  await click('Xác nhận ngừng sử dụng')
  await wait(`document.querySelector('tr[data-code="${code}"] .badge')?.textContent==='Ngừng sử dụng' && document.querySelector('[aria-label="Danh sách căn hộ"]')?.getAttribute('aria-busy')==='false' && !document.querySelector('dialog')?.open`)
  const stored = await evaluate(`fetch('/api/apartments?size=100').then(r=>r.json()).then(page=>page.items.find(item=>item.code==='${code}'))`)
  assert.equal(stored.status, 'INACTIVE'); assert.equal(stored.area, '80.25')
  await screenshot('apartments-desktop.png')
  await call('Emulation.setDeviceMetricsOverride', { width: 320, height: 850, deviceScaleFactor: 1, mobile: true })
  await wait('window.innerWidth===320')
  assert.ok(await evaluate('document.documentElement.scrollWidth<=window.innerWidth+1'), 'Mobile page must not overflow horizontally')
  await screenshot('apartments-mobile.png')
  access = 'locked'; await call('Page.reload')
  await wait(`document.querySelector('[role="alert"]')?.textContent.includes('Không có quyền')`)
  access = ''; await call('Page.reload')
  await wait(`document.querySelector('[role="alert"]')?.textContent.includes('Cần đăng nhập')`)
  access = 'empty'; await call('Page.reload')
  await wait(`document.querySelector('.empty')?.textContent.includes('Chưa có căn hộ')`)
  access = 'delay'; await call('Page.reload')
  await wait(`document.body.innerText.includes('Đang tải danh sách')`)
  await wait(`document.querySelector('[aria-label="Danh sách căn hộ"]')?.getAttribute('aria-busy')==='false'`)
  console.log('PASS browser + real backend/DB: create, duplicate conflict, edit, deactivate, exact area, immutable code, 320px, 401/403 fixture permissions. PASS UI-only fixture states: empty/loading.')
  const reviewSeconds = Math.min(600, Math.max(0, Number(process.env.APARTMENTS_MANUAL_REVIEW_SECONDS) || 0))
  if (reviewSeconds) {
    access = 'write'
    await writeFile(join(artifacts, 'review-url.txt'), origin)
    console.log(`Manual review for ${reviewSeconds}s: ${origin} (test-only authorization, disposable DB)`)
    await new Promise(done => setTimeout(done, reviewSeconds * 1000))
  }
  await call('Browser.close').catch(() => {})
} finally {
  socket?.close(); browser.kill(); server.closeAllConnections(); await new Promise(done => server.close(done))
}
