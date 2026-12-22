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
    assert.match(history, /Bộ lọc lịch sử/)
    assert.match(history, /Loại biến động/)
    assert.match(history, /id="history-fromDate"/)
    assert.match(history, /id="history-toDate"/)
    assert.match(history, /Xóa bộ lọc lịch sử/)
    assert.doesNotMatch(history, /<form[^>]*novalidate/)
    assert.doesNotMatch(history, /id="change-type"/)
    assert.match(history, /id="history-household"/)
    assert.doesNotMatch(history, /id="scope-resident"/)
    for (const key of ['ADD', 'MOVE_OUT']) assert.match(history, new RegExp(`<option value="${key}"`))
    for (const key of ['MOVE_IN', 'TRANSFER', 'HEAD_CHANGE', 'SPLIT']) assert.doesNotMatch(history, new RegExp(`<option value="${key}"`))

    const editor = renderToStaticMarkup(React.createElement(ChangesPage, { editHouseholdId: '1' }))
    assert.match(editor, /Ghi nhận biến động/)
    assert.match(editor, /id="change-type"/)
    for (const label of ['Thêm nhân khẩu', 'Chuyển đến', 'Chuyển đi']) assert.ok(editor.includes(label))
    for (const key of ['TRANSFER', 'HEAD_CHANGE', 'SPLIT']) assert.doesNotMatch(editor, new RegExp(`<option value="${key}"`))
    assert.match(editor, /id="scope-household" disabled=""/)
    assert.match(editor, /id="scope-resident"/)
    assert.doesNotMatch(editor, /Lịch sử biến động/)

    const inactive = renderToStaticMarkup(React.createElement(ChangesPage, { editHouseholdId: '2', inactiveHousehold: true }))
    assert.match(inactive, /<option value="MOVE_IN" selected="">Chuyển đến/)
    assert.doesNotMatch(inactive, /<option value="TRANSFER"/)

    const { default: ResidentWorkspace } = await server.ssrLoadModule('/src/changes/ResidentWorkspace.tsx')
    const workspace = renderToStaticMarkup(React.createElement(ResidentWorkspace))
    assert.match(workspace, /aria-label="Các mục biến động và thống kê dân cư"/)
    assert.match(workspace, /aria-current="page"[^>]*>Biến động nhân khẩu/)
    assert.match(workspace, /<div hidden=""><section class="resident-statistics-page"/)
    const statistics = renderToStaticMarkup(React.createElement(ResidentWorkspace, { initialPage: 'statistics' }))
    assert.match(statistics, /aria-current="page"[^>]*>Thống kê dân cư/)
  } finally { await server.close() }
})
