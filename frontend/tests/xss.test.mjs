import { test } from 'node:test'
import assert from 'node:assert/strict'
import React from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { createServer } from 'vite'

test('user-provided name is rendered as text in the administrator list', async () => {
  const server = await createServer({ server: { middlewareMode: true }, appType: 'custom' })
  try {
    const { UserEditor } = await server.ssrLoadModule('/src/App.tsx')
    const payload = '<img src=x onerror=alert(1)>'
    const html = renderToStaticMarkup(React.createElement(UserEditor, {
      user: { id: 1, username: 'sample', full_name: payload, status: 'PENDING', roles: [] },
      self: false, busy: false, save: async () => {},
    }))
    assert.ok(html.includes('&lt;img src=x onerror=alert(1)&gt;'))
    assert.ok(!html.includes('<img src=x onerror=alert(1)>'))
  } finally {
    await server.close()
  }
})
