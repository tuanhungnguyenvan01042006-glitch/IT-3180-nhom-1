import test from 'node:test'
import assert from 'node:assert/strict'
import React from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { createServer } from 'vite'

test('history and household workspace present their respective actions', async () => {
  const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: 'custom' })
  try {
    const { default: ChangesPage } = await server.ssrLoadModule('/src/changes/ChangesPage.tsx')
    const history = renderToStaticMarkup(React.createElement(ChangesPage))
    assert.match(history, /Lịch sử biến động/)
    assert.match(history, /Lọc loại biến động/)
    assert.doesNotMatch(history, /<form[^>]*novalidate/)
    assert.doesNotMatch(history, /id="change-type"/)

    const editor = renderToStaticMarkup(React.createElement(ChangesPage, { editHouseholdId: '1' }))
    assert.match(editor, /Ghi nhận biến động/)
    assert.match(editor, /id="change-type"/)
    for (const label of ['Chuyển đến', 'Chuyển đi', 'Chuyển hộ', 'Đổi chủ hộ', 'Tách hộ']) assert.ok(editor.includes(label))
    assert.match(editor, /id="scope-household" disabled=""/)
    assert.doesNotMatch(editor, /Lịch sử biến động/)

    const inactive = renderToStaticMarkup(React.createElement(ChangesPage, { editHouseholdId: '2', inactiveHousehold: true }))
    assert.match(inactive, /<option value="MOVE_IN" selected="">Chuyển đến/)
    assert.doesNotMatch(inactive, /<option value="TRANSFER"/)
  } finally { await server.close() }
})
