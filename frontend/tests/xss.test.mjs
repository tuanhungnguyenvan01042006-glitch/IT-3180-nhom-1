import { test } from 'node:test'
import assert from 'node:assert/strict'
import React from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { createServer } from 'vite'

test('user-provided name is rendered as text in the administrator list', async () => {
  const server = await createServer({ server: { middlewareMode: true }, appType: 'custom' })
  try {
    const { default: AccountManagementPage } = await server.ssrLoadModule('/src/AccountManagementPage.tsx')
    const payload = '<img src=x onerror=alert(1)>'
    const html = renderToStaticMarkup(React.createElement(AccountManagementPage, {
      users: [{ id: 1, username: 'sample', full_name: payload, status: 'PENDING', roles: [] }],
      selfId: 2, onUpdated: async () => {},
    }))
    assert.ok(html.includes('&lt;img src=x onerror=alert(1)&gt;'))
    assert.ok(!html.includes('<img src=x onerror=alert(1)>'))
  } finally {
    await server.close()
  }
})

test('administrator table renders ten accounts and numbered pagination without role controls', async () => {
  const server = await createServer({ server: { middlewareMode: true }, appType: 'custom' })
  try {
    const { default: AccountManagementPage } = await server.ssrLoadModule('/src/AccountManagementPage.tsx')
    const users = Array.from({length: 21}, (_, i) => ({id: i + 1, username: `sample${i + 1}`, full_name: `Name ${i + 1}`, status: 'ACTIVE', roles: ['MANAGER']}))
    users.push({id: 99, username: 'resident_only', full_name: 'Resident sample', status: 'ACTIVE', roles: ['RESIDENT'], householdCode: 'H0099'})
    const html = renderToStaticMarkup(React.createElement(AccountManagementPage, {users, selfId: 1, onUpdated: async () => {}}))
    assert.equal((html.match(/<tr>/g) || []).length, 11)
    assert.ok(html.includes('aria-label="Trang 3"'))
    assert.ok(html.includes('Đang đăng nhập'))
    assert.ok(html.includes('Cư dân'))
    assert.ok(!html.includes('resident_only'))
    assert.ok(!html.includes('<select'))
    assert.ok(!html.includes('type="checkbox"'))
  } finally { await server.close() }
})
