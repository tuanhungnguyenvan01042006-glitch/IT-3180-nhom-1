// Real session/CSRF browser integration. The proxy forwards cookies without adding authorization.
import { createServer, request as proxyRequest } from 'node:http'
import { readFile, mkdtemp, mkdir, writeFile, readdir } from 'node:fs/promises'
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
  const fixture=JSON.parse(process.env.BLUEMOON_STATISTICS_FIXTURE)
  await call('Browser.setDownloadBehavior',{behavior:'allow',downloadPath:artifacts})
  await login('manager')
  await wait("!!document.querySelector('.dashboard-page')")
  await evaluate('window.confirm=()=>true')
  await click('Thống kê khoản thu')
  await wait("!!document.querySelector('#statistics-fee-type option[value=\"'+fixture.feeTypeId+'\"]')".replace("'+fixture.feeTypeId+'",fixture.feeTypeId))
  await fill('#statistics-fee-type',fixture.feeTypeId,true)
  await click('Áp dụng')
  await wait("document.querySelectorAll('.fee-statistics-table tbody tr').length===1")
  assert.ok((await evaluate("document.querySelector('.fee-statistics-metrics').innerText")).includes('300 đ'))
  await click('Xuất công nợ')
  for(let i=0;i<100;i++){if((await readdir(artifacts)).includes('blue-moon-cong-no.xlsx'))break;await new Promise(r=>setTimeout(r,100))}
  assert.ok((await readFile(join(artifacts,'blue-moon-cong-no.xlsx'))).subarray(0,2).equals(Buffer.from('PK')))
  await click('Thống kê theo hộ')
  await wait("!!document.querySelector('#household-statistics-household option[value=\"'+fixture.householdId+'\"]')".replace("'+fixture.householdId+'",fixture.householdId))
  await fill('#household-statistics-household',fixture.householdId,true)
  await click('Tra cứu')
  await wait("!!document.querySelector('#contribution-fee')")
  await fill('#contribution-fee',fixture.voluntaryFeeId,true)
  await fill('#contribution-amount','123.45')
  await click('Ghi nhận đóng góp')
  await wait("document.body.innerText.includes('Đã ghi nhận đóng góp.')")
  assert.ok((await evaluate('document.body.innerText')).includes('123,45 đ'))
  assert.equal((await api('/api/statistics/households?householdId='+fixture.householdId)).value.contributionTotal,'123.45')
  await click('Thống kê theo thời gian')
  await wait("!!document.querySelector('.time-statistics-page') && !document.body.innerText.includes('Đang tải số liệu')")
  await click('Thống kê dân cư')
  await wait("!!document.querySelector('.resident-statistics-page') && document.body.innerText.includes('Biến động nhân khẩu')")
  await call('Emulation.setDeviceMetricsOverride',{width:320,height:900,deviceScaleFactor:1,mobile:false})
  await evaluate('new Promise(r=>setTimeout(r,150))')
  assert.equal(await evaluate('document.documentElement.scrollWidth<=window.innerWidth'),true,'Resident page must fit 320px')
  await writeFile(join(artifacts,'residents-320.png'),Buffer.from((await call('Page.captureScreenshot',{format:'png',captureBeyondViewport:true})).data,'base64'))
  await call('Emulation.setDeviceMetricsOverride',{width:1440,height:1000,deviceScaleFactor:1,mobile:false})
  await click('Tổng quan')
  await wait("!!document.querySelector('.dashboard-page') && document.body.innerText.includes('Tổng phải thu')")
  await writeFile(join(artifacts,'dashboard-1440.png'),Buffer.from((await call('Page.captureScreenshot',{format:'png',captureBeyondViewport:true})).data,'base64'))
  console.log('PASS statistics browser: dashboard, fee filters, Excel download, household voluntary receipt, time, residents and mobile layout')
} finally { if(socket) socket.close(); browser.kill(); server.close() }
