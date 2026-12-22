import http from 'node:http'
import { createReadStream } from 'node:fs'
import { stat } from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const root = path.join(path.dirname(fileURLToPath(import.meta.url)), 'ui-dist')
const apiHost = process.env.API_HOST ?? '127.0.0.1'
const apiPort = Number(process.env.API_PORT ?? 18082)
const listenHost = process.env.LISTEN_HOST ?? '127.0.0.1'
const listenPort = Number(process.env.PORT ?? 15175)
const types = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8', '.svg': 'image/svg+xml', '.png': 'image/png',
  '.jpg': 'image/jpeg', '.ico': 'image/x-icon', '.woff2': 'font/woff2' }

http.createServer(async (req, res) => {
  if (req.url === '/api' || req.url?.startsWith('/api/')) {
    const upstream = http.request({ hostname: apiHost, port: apiPort, path: req.url,
      method: req.method, headers: req.headers }, response => {
      res.writeHead(response.statusCode ?? 502, response.headers)
      response.pipe(res)
    })
    upstream.on('error', () => { if (!res.headersSent) res.writeHead(502); res.end() })
    req.pipe(upstream)
    return
  }
  if (req.method !== 'GET' && req.method !== 'HEAD') { res.writeHead(405); res.end(); return }
  try {
    const pathname = decodeURIComponent(new URL(req.url ?? '/', 'http://127.0.0.1').pathname)
    let file = path.resolve(root, '.' + pathname)
    if (file !== root && !file.startsWith(root + path.sep)) { res.writeHead(403); res.end(); return }
    try { if (!(await stat(file)).isFile()) file = path.join(root, 'index.html') }
    catch { file = path.join(root, 'index.html') }
    await stat(file)
    res.writeHead(200, { 'Content-Type': types[path.extname(file)] ?? 'application/octet-stream' })
    if (req.method === 'HEAD') res.end()
    else createReadStream(file).pipe(res)
  } catch { res.writeHead(404); res.end() }
}).listen(listenPort, listenHost)
