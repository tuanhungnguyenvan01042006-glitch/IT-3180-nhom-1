// Real session/CSRF browser integration. The proxy forwards cookies without adding authorization.
import { createServer, request as proxyRequest } from 'node:http'
import { readFile, mkdtemp, mkdir } from 'node:fs/promises'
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
  const press = async selector => {
    const button = `document.querySelector(${JSON.stringify(selector)})`
    await wait(`!!(${button}) && !(${button}).disabled`)
    await evaluate(`${button}.click()`)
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
  await evaluate(`document.querySelector('.collection-parent').click()`)
  await click('Phí bắt buộc')
  await wait(`!!document.querySelector('#receivables-title')`)
  assert.equal(await evaluate(`!!document.querySelector('.payments-page .payment-tabs')`),false)
  await click('Tạo khoản thu tháng')
  await wait(`!!document.querySelector('#fee-name')`)
  assert.equal(await evaluate(`!!document.querySelector('#fee-kind')`),false)
  await evaluate(`window.print=()=>{window.feePrinted=true}`)
  await fill('#fee-type','1',true); await fill('#fee-name','Thu phí browser')
  const today=new Date().toLocaleDateString('en-CA',{timeZone:'Asia/Ho_Chi_Minh'})
  await fill('#fee-month','2026-01'); await fill('#fee-due',today); await fill('#fee-unit','2500')
  await click('Lưu và xem trước')
  await wait(`document.querySelector('dialog[open]')?.innerText.includes('201250.00')`)
  assert.equal(await evaluate(`document.querySelectorAll('dialog[open]').length`),1)
  await click('Xác nhận phát hành'); await click('Phát hành khoản thu')
  await wait(`document.querySelector('.fee-current-list')?.innerText.includes('Thu phí browser')`)
  assert.equal(await evaluate(`!!document.querySelector('dialog[open] .fee-visibility')`),false)
  await click('Xem thông báo'); await wait(`document.querySelector('dialog[open]')?.innerText.includes('FEE_BROWSER_H')`)
  await click('In thông báo'); assert.equal(await evaluate('window.feePrinted'),true)
  const fees=(await api('/api/fees')).value
  const publishedFee = fees.find(f => f.name === 'Thu phí browser')
  assert.equal(publishedFee.published,true)
  assert.equal((await api('/api/fees/'+publishedFee.id,'DELETE')).status,409)
  await evaluate(`document.querySelector('dialog[open] [aria-label="Đóng hộp thoại"]').click()`)
  console.log('PASS E2E-08 create, preview, publish and view fee notice for 201250.00')

  await click('Tìm kiếm và bộ lọc')
  await fill('#payment-search', 'FEE_BROWSER_H')
  await click('Áp dụng bộ lọc')
  const receivable = `[...document.querySelectorAll('[aria-labelledby="receivables-title"] tbody tr')].find(row=>row.innerText.includes('FEE_BROWSER_H') && row.innerText.includes('Thu phí browser'))`
  await wait(`(${receivable})?.querySelector('.payment-remaining')?.textContent.includes('201.250')`)
  await evaluate(`(${receivable}).querySelector('button').click()`)
  await wait(`!!document.querySelector('#payment-amount')`)
  await fill('#payment-amount', '201250.01')
  await click('Xác nhận thanh toán')
  await wait(`document.querySelector('#payment-amount-error')?.textContent.includes('không vượt quá')`)
  await fill('#payment-amount', '50000.25')
  await click('Xác nhận thanh toán')
  await wait(`(${receivable})?.querySelector('.payment-remaining')?.textContent.includes('151.249,75')`)
  assert.match(await evaluate(`(${receivable}).innerText`), /Thanh toán một phần/)
  console.log('PASS E2E-09 filter receivables, reject overpayment and record 50000.25 with remaining balance 151249.75')

  await press('.payment-utilities > button:nth-of-type(3)')
  await press('dialog[open] .payment-search-button')
  await wait(`!!document.querySelector('#history-fee option[value="${publishedFee.id}"]')`)
  await fill('#history-fee', String(publishedFee.id), true)
  await click('Áp dụng bộ lọc')
  await wait(`document.querySelector('dialog[open] tbody')?.innerText.includes('50.000,25')`)
  await click('Xem chi tiết')
  await click('Xem trước biên nhận')
  await wait(`document.querySelector('#payment-receipt-title')?.textContent.includes('BIÊN NHẬN')`)
  assert.match(await evaluate(`document.querySelector('dialog[open]').innerText`), /50\.000,25/)
  await click('Quay lại giao dịch')
  await click('Điều chỉnh số tiền')
  await fill('#adjustment-amount', '60000.25')
  await fill('#adjustment-reason', 'Đối chiếu E2E')
  await click('Xác nhận điều chỉnh')
  await wait(`document.querySelector('dialog[open] tbody')?.innerText.includes('60.000,25')`)
  await click('Xem chi tiết')
  await click('Hủy giao dịch')
  await fill('#adjustment-reason', 'Hủy giao dịch E2E')
  await click('Xác nhận hủy')
  await wait(`document.querySelector('dialog[open] tbody')?.innerText.includes('Đã hủy')`)
  await press('dialog[open] button[aria-label="Đóng hộp thoại"]')
  await wait(`(${receivable})?.querySelector('.payment-remaining')?.textContent.includes('201.250')`)
  console.log('PASS E2E-10 payment history, receipt, amount adjustment, cancellation and restored balance')

  await press('.payment-utilities > button:nth-of-type(2)')
  await wait(`document.querySelector('.fee-dialog[open]')?.innerText.includes('Phí quản lý')`)
  await click('Thêm loại phí bắt buộc')
  assert.equal(await evaluate(`!!document.querySelector('#fee-code') || !!document.querySelector('#fee-kind')`), false)
  await fill('#fee-type-name','Phí browser'); await click('Lưu loại phí')
  await wait(`document.querySelector('.fee-dialog[open]')?.innerText.includes('Phí browser')`)
  await evaluate(`document.querySelector('.fee-dialog [aria-label="Đóng"]').click()`)
  await click('Đóng góp tự nguyện'); await click('Tạo đợt đóng góp')
  await fill('#campaign-name','Đợt tự nguyện')
  assert.equal(await evaluate(`!!document.querySelector('#fee-start') || !!document.querySelector('#fee-type')`),false)
  const campaignEnd=new Date(`${today}T00:00:00Z`); campaignEnd.setUTCDate(campaignEnd.getUTCDate()+2)
  await fill('#campaign-end',campaignEnd.toISOString().slice(0,10)); await fill('#campaign-description','Mô tả đợt thu')
  await click('Tạo và phát hành')
  await wait(`!document.querySelector('dialog[open]') && document.body.innerText.includes('Đã tạo và phát hành')`)
  const voluntaryFee=(await api('/api/fees')).value.find(f=>f.name==='Đợt tự nguyện')
  assert.equal(voluntaryFee.mandatory,false); assert.equal(voluntaryFee.published,true)
  assert.equal(voluntaryFee.starts_on,today)
  assert.equal(voluntaryFee.description,'Mô tả đợt thu')
  assert.deepEqual((await api('/api/fees/'+voluntaryFee.id+'/preview')).value,[])
  await click('Phí bắt buộc')
  await evaluate(`document.querySelector('.payment-utilities > button').click()`)
  await wait(`!!document.querySelector('.fee-current-list')`)
  assert.equal(await evaluate(`document.querySelector('dialog[open]').innerText.includes('Đợt tự nguyện')`),false)
  assert.equal(await evaluate(`!!document.querySelector('dialog[open] #fee-search')`),false)
  console.log('PASS E2E-11 manage fee types and separate published voluntary campaigns from mandatory fees')
  console.log('PASS fee browser: create, preview, publish, current campaigns, notices, print, voluntary separation')
} finally { if(socket) socket.close(); browser.kill(); server.close() }
