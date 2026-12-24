import assert from 'node:assert/strict'
import { createServer } from 'node:http'
import { readFile, writeFile, mkdir, mkdtemp } from 'node:fs/promises'
import { resolve, join, sep, extname } from 'node:path'
import { tmpdir } from 'node:os'
import { spawn } from 'node:child_process'

export async function browserFixture(distPath, artifactPath, api) {
  const dist = resolve(distPath), artifacts = resolve(artifactPath)
  await mkdir(artifacts, { recursive: true })
  const requests = []
  const server = createServer(async (req, res) => {
    try {
      const url = new URL(req.url, 'http://localhost')
      if (url.pathname.startsWith('/api/')) {
        let raw = ''; for await (const chunk of req) raw += chunk
        const input = { path: url.pathname, query: Object.fromEntries(url.searchParams), method: req.method, body: raw ? JSON.parse(raw) : null, headers: req.headers }
        requests.push(input)
        if (typeof api === 'string') {
          const headers = { Accept: 'application/json' }
          for (const name of ['cookie', 'content-type', 'x-csrf-token', 'x-xsrf-token', 'idempotency-key']) if (req.headers[name]) headers[name] = req.headers[name]
          const upstream = await fetch(api + url.pathname + url.search, { method: req.method, headers, body: ['GET', 'HEAD'].includes(req.method) ? undefined : raw, redirect: 'manual' })
          input.status = upstream.status
          const outputHeaders = { 'Content-Type': upstream.headers.get('content-type') ?? 'application/json' }
          const cookies = upstream.headers.getSetCookie()
          if (cookies.length) outputHeaders['Set-Cookie'] = cookies
          res.writeHead(upstream.status, outputHeaders)
          res.end(Buffer.from(await upstream.arrayBuffer())); return
        }
        const result = await api(input)
        res.writeHead(result?.status ?? 200, { 'Content-Type': 'application/json; charset=utf-8' })
        res.end(result?.status === 204 ? '' : JSON.stringify(result?.body ?? {})); return
      }
      const path = resolve(dist, '.' + (url.pathname === '/' ? '/index.html' : decodeURIComponent(url.pathname)))
      if (!path.startsWith(dist + sep)) { res.writeHead(403); res.end(); return }
      res.setHeader('Content-Type', { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.png': 'image/png' }[extname(path)] ?? 'application/octet-stream')
      res.end(await readFile(path))
    } catch (e) { res.writeHead(500); res.end(String(e)) }
  })
  await new Promise(done => server.listen(0, '127.0.0.1', done))
  const profile = await mkdtemp(join(tmpdir(), 'bluemoon-ui-fixture-'))
  const browser = spawn(process.env.BROWSER_PATH ?? 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', ['--headless=new', '--disable-gpu', '--no-first-run', '--no-default-browser-check', '--remote-debugging-port=0', `--user-data-dir=${profile}`, 'about:blank'], { windowsHide: true, stdio: 'ignore' })
  let socket
  const close = async () => { socket?.close(); browser.kill(); await new Promise(done => server.close(done)) }
  try {
    let port
    for (let i = 0; i < 100; i++) { try { port = (await readFile(join(profile, 'DevToolsActivePort'), 'utf8')).split('\n')[0]; break } catch { await new Promise(done => setTimeout(done, 100)) } }
    assert.ok(port, 'Browser debugging port is required')
    const origin = `http://127.0.0.1:${server.address().port}`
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
      const expression = `[...((${scope})?.querySelectorAll('button') ?? [])].find(b=>b.textContent.trim()===${JSON.stringify(text)}&&!b.disabled)`
      await wait(`!!(${expression})`); await evaluate(`${expression}.click()`)
    }
    const fill = async (selector, value) => evaluate(`(()=>{const el=document.querySelector(${JSON.stringify(selector)});Object.getOwnPropertyDescriptor(el.tagName==='SELECT'?HTMLSelectElement.prototype:el.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype:HTMLInputElement.prototype,'value').set.call(el,${JSON.stringify(value)});el.dispatchEvent(new Event(el.tagName==='SELECT'?'change':'input',{bubbles:true}))})()`)
    const screenshot = async name => { const result = await call('Page.captureScreenshot', { format: 'png', captureBeyondViewport: false }); await writeFile(join(artifacts, name), Buffer.from(result.data, 'base64')) }
    await call('Page.enable'); await call('Runtime.enable')
    await call('Emulation.setDeviceMetricsOverride', { width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false })
    return { call, evaluate, wait, click, fill, screenshot, requests, close }
  } catch (e) { await close(); throw e }
}
