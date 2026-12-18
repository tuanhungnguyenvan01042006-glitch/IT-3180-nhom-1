import test from 'node:test'
import assert from 'node:assert/strict'
import React from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { createServer } from 'vite'

test('history filter groups household, movement type and dates without a resident selector', async () => {
  const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: 'custom' })
  try {
    const { default: ChangesPage } = await server.ssrLoadModule('/src/changes/ChangesPage.tsx')
    const html = renderToStaticMarkup(React.createElement(ChangesPage))
    assert.match(html, /aria-labelledby="history-filter-title"/)
    for (const id of ['history-household', 'history-type', 'history-fromDate', 'history-toDate']) assert.ok(html.includes(`id="${id}"`))
    assert.ok(html.includes('Xóa bộ lọc lịch sử'))
    assert.ok(html.includes('Lịch sử biến động'))
    assert.ok(!html.includes('id="scope-resident"'))
    assert.ok(!html.includes('<option value="MOVE_IN"'))
  } finally { await server.close() }
})
