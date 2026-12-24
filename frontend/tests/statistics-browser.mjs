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
  const select = async (selector, value) => {
    await wait(`document.querySelector(${JSON.stringify(`${selector} option[value="${value}"]`)})`)
    await fill(selector, value, true)
  }
  const download = async (label, filename) => {
    await click(label)
    for (let attempt = 0; attempt < 100; attempt++) {
      if ((await readdir(artifacts)).includes(filename)) {
        const content = await readFile(join(artifacts, filename))
        assert.ok(content.subarray(0, 2).equals(Buffer.from('PK')), filename)
        return
      }
      await new Promise(done => setTimeout(done, 100))
    }
    throw new Error(`Browser download timed out: ${filename}`)
  }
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
  await evaluate(`document.querySelector('[aria-controls="statistics-subnav"]').click()`)
  await click('Thu phí bắt buộc')
  await wait(`!!document.querySelector('.unified-statistics input[type="month"]')`)
  const debtExportAvailable = await evaluate("[...document.querySelectorAll('button')].some(button => button.textContent.trim() === 'Xuất công nợ Excel')")
  console.log(`ACCEPTANCE US28 debt export button: ${debtExportAvailable ? 'PRESENT' : 'MISSING'}`)
  await fill('.unified-statistics input[type="month"]', fixture.mandatoryMonth)
  await wait(`JSON.stringify([...document.querySelectorAll('.unified-metrics dd')].slice(0, 3).map(cell => cell.textContent)) === '["300 đ","150 đ","150 đ"]'`)
  await select('.overview-type select', fixture.feeTypeId)
  await wait("!!document.querySelector('.overview-group .partial')")
  await evaluate(`document.querySelector('.overview-group .partial').closest('button').click()`)
  await wait(`document.querySelector('dialog[open]')?.innerText.includes(${JSON.stringify(fixture.householdCode)})`)
  await evaluate(`document.querySelector('dialog[open] button[aria-label="Đóng hộp thoại"]').click()`)
  console.log('PASS E2E-12 mandatory statistics by month and drilldown to partially paid households')
  await evaluate(`(()=>{window.__bluemoonDebtExportRequests=[];const originalFetch=window.fetch.bind(window);window.fetch=(input,init)=>{const url=typeof input==='string'?input:input.url;if(url.includes('/api/statistics/reports/debts.xlsx'))window.__bluemoonDebtExportRequests.push(url);return originalFetch(input,init)}})()`)
  await download('Xuất công nợ Excel', 'blue-moon-cong-no.xlsx')
  const debtExportUrl = new URL(await evaluate('window.__bluemoonDebtExportRequests.at(-1)'), origin)
  assert.equal(debtExportUrl.searchParams.get('mandatory'), 'true')
  assert.equal(debtExportUrl.searchParams.get('feeTypeId'), fixture.feeTypeId)
  assert.equal(debtExportUrl.searchParams.get('collectionPeriodId'), fixture.mandatoryPeriodId)
  await click('Thống kê theo năm')
  assert.equal(await evaluate("document.querySelector('button[aria-describedby=\"overview-export-hint\"]').disabled"), true)
  assert.ok(await evaluate("document.querySelector('#overview-export-hint').innerText.includes('một kỳ thu')"))
  console.log('PASS E2E-16 download debt workbook from the filtered mandatory statistics page')

  await wait(`!!document.querySelector('#statistics-subnav')`)
  await evaluate(`[...document.querySelectorAll('#statistics-subnav button')].find(button=>button.textContent.trim()==='Đóng góp tự nguyện').click()`)
  await select('#statistics-period', fixture.voluntaryPeriodId)
  await select('#statistics-household', fixture.householdId)
  assert.equal(await evaluate("document.querySelector('#statistics-household').value"), fixture.householdId)
  await fill('#statistics-from', fixture.cashFlowDay)
  await fill('#statistics-to', fixture.cashFlowDay)
  await wait("document.querySelector('.unified-metrics .unified-received dd')?.textContent === '123,45 đ' && document.querySelector('.unified-cash-total strong')?.textContent === '123,45 đ'")
  assert.equal(await evaluate("document.querySelector('.unified-table').innerText.includes('Còn thiếu')"), false)
  await wait(`!!document.querySelector('button[aria-label^="Xem giao dịch"]')`)
  await evaluate(`document.querySelector('button[aria-label^="Xem giao dịch"]').click()`)
  await wait(`document.querySelector('dialog[open]')?.innerText.includes('123,45 đ')`)
  await evaluate(`document.querySelector('dialog[open] button[aria-label="Đóng hộp thoại"]').click()`)
  console.log('PASS E2E-13 voluntary statistics scoped by period and household, transaction details and exact cash totals')
  await download('Xuất đóng góp Excel', 'blue-moon-dong-gop.xlsx')
  console.log('PASS E2E-14 download contribution workbook from the filtered statistics page')
  await call('Emulation.setDeviceMetricsOverride', { width: 320, height: 900, deviceScaleFactor: 1, mobile: false })
  await wait('window.innerWidth === 320')
  assert.equal(await evaluate('document.documentElement.scrollWidth <= window.innerWidth'), true, 'Statistics page must fit 320px')
  await writeFile(join(artifacts, 'statistics-320.png'), Buffer.from((await call('Page.captureScreenshot', { format: 'png', captureBeyondViewport: true })).data, 'base64'))
  await call('Emulation.setDeviceMetricsOverride', { width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false })
  await writeFile(join(artifacts, 'statistics-1440.png'), Buffer.from((await call('Page.captureScreenshot', { format: 'png', captureBeyondViewport: true })).data, 'base64'))
  await click('Thống kê dân cư')
  await wait("!!document.querySelector('.resident-statistics-page') && document.body.innerText.includes('Biến động nhân khẩu')")
  await download('Xuất báo cáo nhân khẩu', 'blue-moon-nhan-khau.xlsx')
  console.log('PASS E2E-15 download resident workbook and verify statistics navigation')
  await click('Tổng quan')
  await wait("!!document.querySelector('.dashboard-page') && document.body.innerText.includes('Tổng phải thu')")
  console.log('PASS statistics browser: shared filters, household transactions, scoped cash flow and Excel, mobile layout, resident and dashboard navigation')
} finally { if(socket) socket.close(); browser.kill(); server.close() }
