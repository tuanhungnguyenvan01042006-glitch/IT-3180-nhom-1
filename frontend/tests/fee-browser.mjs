// Real session/CSRF browser integration. The proxy forwards cookies without adding authorization.
import { createServer, request as proxyRequest } from 'node:http'
import { readFile, mkdtemp, mkdir, writeFile } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { resolve, join, extname, sep } from 'node:path'
import { spawn } from 'node:child_process'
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
  const fill = (selector, value, select = false) => evaluate(`(()=>{const input=document.querySelector(${JSON.stringify(selector)});const prototype=input.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype:${select ? 'HTMLSelectElement' : 'HTMLInputElement'}.prototype;Object.getOwnPropertyDescriptor(prototype,'value').set.call(input,${JSON.stringify(value)});input.dispatchEvent(new Event('${select ? 'change' : 'input'}',{bubbles:true}));})()`)
  const api = (path, method = 'GET', body) => evaluate(`(async()=>{const headers={'Content-Type':'application/json'};if('${method}'!=='GET'){const csrf=await fetch('/api/auth/csrf').then(r=>r.json());headers[csrf.headerName]=csrf.token}const response=await fetch(${JSON.stringify(path)},{method:'${method}',headers,body:${body === undefined ? 'undefined' : JSON.stringify(JSON.stringify(body))}});const text=await response.text();return {status:response.status,value:text?JSON.parse(text):null}})()`)
  const login = async role => {
    await wait(`!!document.querySelector('#login-phone')`)
    await fill('#login-phone', accounts[role].phoneNumber); await fill('#login-password', accounts[role].password)
    await evaluate(`document.querySelector('#login-phone').form.querySelector('button').click()`)
  }
  await call('Page.enable'); await call('Runtime.enable')
  await login('manager')
  await wait(`!!document.querySelector('.sidebar-nav')`)
  await click('Khoản thu')
  await wait(`document.querySelector('.fees-page')?.innerText.includes('Khoản thu đã tạo')`)
  assert.deepEqual(await evaluate(`[...document.querySelectorAll('.fee-actions > button')].map(b=>b.textContent.trim())`), ['Danh sách phí bắt buộc', 'Tạo khoản thu'])
  assert.equal(await evaluate(`!![...document.querySelectorAll('.fees-page > section h2')].find(h=>h.textContent==='Loại phí bắt buộc')`), false)
  await click('Tạo khoản thu')
  await wait(`!!document.querySelector('#fee-kind')`)
  assert.equal(await evaluate(`!!document.querySelector('#fee-name')`), false)
  await fill('#fee-kind','mandatory',true)
  await wait(`!!document.querySelector('#fee-type option[value="1"]')`)
  assert.equal(await evaluate(`document.querySelector('.fee-dialog').open`), true)
  await evaluate(`window.print=()=>{window.feePrinted=true}`)
  await fill('#fee-type','1',true); await fill('#fee-name','Thu phí browser')
  await fill('#fee-month','2026-01'); await fill('#fee-due','2026-01-31'); await fill('#fee-unit','2500')
  await click('Lưu khoản thu'); await wait(`document.body.innerText.includes('Thu phí browser')`)
  await click('Sửa tên'); await wait(`!!document.querySelector('#fee-action-value')`); await fill('#fee-action-value', 'Đã sửa'); await click('Lưu thay đổi'); await wait(`document.body.innerText.includes('Đã sửa')`)
  await click('Xem trước theo hộ'); await wait(`document.body.innerText.includes('201250.00')`)
  await click('Xác nhận phát hành'); await click('Phát hành khoản thu'); await wait(`document.body.innerText.includes('Đã phát hành')`)
  await click('Thông báo'); await wait(`document.body.innerText.includes('FEE_BROWSER_H') && document.body.innerText.includes('FEE601')`)
  await click('In thông báo'); assert.equal(await evaluate('window.feePrinted'),true)
  const fees=(await api('/api/fees')).value
  assert.equal(fees.find(f=>f.name==='Đã sửa').published,true)
  assert.equal((await api('/api/fees/'+fees.find(f=>f.name==='Đã sửa').id,'DELETE')).status,409)
  await click('Tạo khoản thu'); await fill('#fee-kind','mandatory',true); await fill('#fee-type','1',true); await fill('#fee-name','Thu phí xóa'); await fill('#fee-month','2026-02'); await click('Lưu khoản thu')
  await wait(`document.body.innerText.includes('Thu phí xóa')`); await click('Xóa'); await click('Xóa khoản thu')
  await wait(`!document.body.innerText.includes('Thu phí xóa')`)
  await click('Danh sách phí bắt buộc')
  await wait(`document.querySelector('.fee-dialog[open]')?.innerText.includes('Phí quản lý')`)
  await click('Thêm loại phí bắt buộc')
  assert.equal(await evaluate(`!!document.querySelector('#fee-code') || !!document.querySelector('#fee-kind')`), false)
  await fill('#fee-type-name','Phí browser'); await click('Lưu loại phí')
  await wait(`document.querySelector('.fee-dialog[open]')?.innerText.includes('Phí browser')`)
  await evaluate(`document.querySelector('.fee-dialog [aria-label="Đóng"]').click()`)
  await click('Tạo khoản thu')
  await fill('#fee-kind','voluntary',true); await fill('#fee-name','Đợt tự nguyện')
  assert.equal(await evaluate(`!!document.querySelector('#fee-type')`), false)
  await fill('#fee-start','2026-03-01'); await fill('#fee-end','2026-03-31'); await fill('#fee-description','Mô tả đợt thu')
  await click('Lưu khoản thu')
  await wait(`document.body.innerText.includes('Đợt tự nguyện')`)
  const voluntaryFee=(await api('/api/fees')).value.find(f=>f.name==='Đợt tự nguyện')
  assert.equal(voluntaryFee.mandatory,false)
  assert.ok(voluntaryFee.starts_on.startsWith('2026-02-28') || voluntaryFee.starts_on.startsWith('2026-03-01'))
  assert.equal(voluntaryFee.description,'Mô tả đợt thu')
  await click('Phát hành đóng góp')
  await wait(`document.querySelector('dialog[open]')?.innerText.includes('không tạo nghĩa vụ hoặc công nợ')`)
  assert.equal(await evaluate(`document.activeElement?.textContent.trim()`),'Hủy')
  await call('Emulation.setDeviceMetricsOverride',{width:375,height:812,deviceScaleFactor:1,mobile:false})
  assert.equal(await evaluate(`document.documentElement.scrollWidth<=window.innerWidth`),true)
  await writeFile(join(artifacts,'voluntary-publish-375.png'),Buffer.from((await call('Page.captureScreenshot',{format:'png',captureBeyondViewport:true})).data,'base64'))
  await call('Emulation.setDeviceMetricsOverride',{width:1440,height:1000,deviceScaleFactor:1,mobile:false})
  await writeFile(join(artifacts,'voluntary-publish-1440.png'),Buffer.from((await call('Page.captureScreenshot',{format:'png',captureBeyondViewport:true})).data,'base64'))
  await evaluate(`[...document.querySelectorAll('dialog[open] button')].find(b=>b.textContent.trim()==='Phát hành đóng góp').click()`)
  await wait(`!document.querySelector('dialog[open]') && ![...document.querySelectorAll('button')].some(b=>b.textContent.trim()==='Phát hành đóng góp')`)
  assert.equal((await api('/api/fees')).value.find(f=>f.id===voluntaryFee.id).published,true)
  assert.deepEqual((await api('/api/fees/'+voluntaryFee.id+'/preview')).value,[])
  await click('Tìm kiếm khoản thu')
  await fill('#fee-filter-type',String(voluntaryFee.fee_type_id),true)
  await click('Tìm kiếm')
  await wait(`(()=>{const section=[...document.querySelectorAll('h2')].find(h=>h.textContent==='Khoản thu đã tạo').closest('section');return !section.innerText.includes('Đã sửa') && section.innerText.includes('Đợt tự nguyện')})()`)
  await click('Tìm kiếm khoản thu')
  await click('Xóa điều kiện'); await click('Tìm kiếm')
  await wait(`[...document.querySelectorAll('h2')].find(h=>h.textContent==='Khoản thu đã tạo').closest('section').innerText.includes('Đã sửa')`)
  console.log('PASS fee browser: create, edit, preview, publish, notices, print, delete')
} finally { if(socket) socket.close(); browser.kill(); server.close() }
