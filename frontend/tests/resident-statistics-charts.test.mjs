import test from 'node:test'
import assert from 'node:assert/strict'
import React from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { createServer } from 'vite'

test('resident charts show counts, percentages, empty state and only current movement types', async () => {
  const server = await createServer({ server: { middlewareMode: true, hmr: false }, appType: 'custom' })
  try {
    const { DistributionChart } = await server.ssrLoadModule('/src/statistics/ResidentStatisticsPage.tsx')
    const { currentChangeTypes } = await server.ssrLoadModule('/src/statistics/residentStatisticsApi.ts')
    const items = [{ category: 'A', label: 'Nhóm A', count: 1 }, { category: 'B', label: 'Nhóm B', count: 3 }, { category: 'C', label: 'Nhóm C', count: 0 }]
    const html = renderToStaticMarkup(React.createElement(DistributionChart, { title: 'Biểu đồ', description: 'Mô tả', items }))
    assert.match(html, /conic-gradient/)
    assert.match(html, /1 người · 25%/)
    assert.match(html, /3 người · 75%/)
    assert.match(html, /0 người · 0%/)
    const empty = renderToStaticMarkup(React.createElement(DistributionChart, { title: 'Biểu đồ', description: '', items: [{ category: 'A', label: 'Nhóm A', count: 0 }] }))
    assert.match(empty, /Chưa có cư dân phù hợp/)
    assert.doesNotMatch(empty, /NaN|conic-gradient/)
    const changes = ['ADD', 'MOVE_IN', 'MOVE_OUT', 'TRANSFER', 'HEAD_CHANGE', 'SPLIT'].map(type => ({ type, label: type, count: 1 }))
    assert.deepEqual(currentChangeTypes(changes).map(item => item.type), ['ADD', 'MOVE_IN', 'MOVE_OUT'])
  } finally { await server.close() }
})
