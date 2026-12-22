import test from 'node:test'
import assert from 'node:assert/strict'
import React from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { createServer } from 'vite'

test('residence page initially presents an accessible filter and registration beside the list', async () => {
  const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: 'custom' })
  try {
    const { default: ResidencePage } = await server.ssrLoadModule('/src/residence/ResidencePage.tsx')
    const html = renderToStaticMarkup(React.createElement(ResidencePage))
    assert.match(html, /aria-haspopup="dialog"/)
    assert.match(html, /aria-expanded="false"/)
    assert.match(html, /<svg[^>]*aria-hidden="true"/)
    assert.match(html, /Bộ lọc cư trú/)
    assert.doesNotMatch(html, /id="residence-type-filter"/)
    assert.match(html, /aria-label="Danh sách cư trú"/)
    assert.match(html, /Hồ sơ cư trú/)
    assert.match(html, /Đăng ký cư trú/)
    assert.match(html, /<label for="registration-household">Hộ gia đình · Căn hộ<\/label>/)
    assert.doesNotMatch(html, /id="registration-resident"/)
    assert.match(html, /<label for="guest-fullName">Họ và tên<\/label>/)
    assert.match(html, /<label for="guest-identityNumber">CCCD<\/label>/)
    assert.match(html, /disabled=""[^>]*>Đăng ký cư trú/)
  } finally { await server.close() }
})
