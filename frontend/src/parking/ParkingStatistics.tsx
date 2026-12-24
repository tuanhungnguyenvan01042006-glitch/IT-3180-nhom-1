import { useEffect, useState } from 'react'
import { request } from '../api'
import { formatVnd } from '../payments/paymentApi'
import { downloadExcel } from '../statistics/exportReportApi'
import '../statistics/mandatoryOverview.css'

type Row = { feeId: string; feeName: string; month: string; householdId: string; householdCode: string; amountDue: string; amountPaid: string }
const cents = (s: string) => { const [a, b = ''] = s.split('.'); return BigInt(a) * 100n + BigInt(b.padEnd(2, '0')) }
const money = (n: bigint) => formatVnd(`${n / 100n}.${String(n % 100n).padStart(2, '0')}`)
export default function ParkingStatistics() {
  const [rows, setRows] = useState<Row[]>([])
  const [month, setMonth] = useState(() => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit' }).format(new Date()))
  const [annual, setAnnual] = useState(false)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [exporting, setExporting] = useState(false)
  useEffect(() => { const c = new AbortController(); request<Row[]>('/api/parking/finance/statistics', 'GET', undefined, c.signal).then(setRows).catch(e => { if (!c.signal.aborted) setError(e.message) }).finally(() => { if (!c.signal.aborted) setLoading(false) }); return () => c.abort() }, [])
  const selected = rows.filter(r => r.month.startsWith(annual ? month.slice(0, 4) : month))
  const due = selected.reduce((s, r) => s + cents(r.amountDue), 0n)
  const paid = selected.reduce((s, r) => s + cents(r.amountPaid), 0n)
  const homes = new Map<string, { code: string; due: bigint; paid: bigint }>()
  for (const r of selected) { const h = homes.get(r.householdId) ?? { code: r.householdCode, due: 0n, paid: 0n }; h.due += cents(r.amountDue); h.paid += cents(r.amountPaid); homes.set(r.householdId, h) }
  const values = [...homes.values()]
  return <section className="unified-statistics internal-fee-overview" aria-label="Thống kê phí gửi xe">
    <div className="internal-overview-toolbar"><h2>Kết quả thu phí gửi xe</h2><label className="field">{annual ? 'Năm' : 'Tháng'}{annual ? <input type="number" min="1900" max="9999" value={month.slice(0, 4)} onChange={e => { if (/^\d{4}$/.test(e.target.value)) setMonth(`${e.target.value}-${month.slice(5)}`) }} /> : <input type="month" value={month} onChange={e => setMonth(e.target.value)} />}</label><button className="secondary-button" onClick={() => setAnnual(!annual)}>{annual ? 'Thống kê theo tháng' : 'Thống kê theo năm'}</button><button className="secondary-button" disabled={loading || exporting} onClick={async () => { setExporting(true); setError(''); try { await downloadExcel('/api/parking/finance/debts.xlsx', 'cong-no-gui-xe.xlsx') } catch (e) { setError(e instanceof Error ? e.message : 'Không xuất được báo cáo.') } finally { setExporting(false) } }}>Xuất Excel công nợ gửi xe (tất cả kỳ)</button></div>
    {loading && <p role="status">Đang tải thống kê…</p>}{error && <p className="form-error" role="alert">{error}</p>}
    {!loading && !error && <><dl className="parking-capacity-summary"><div><dt>Phải thu</dt><dd>{money(due)}</dd></div><div><dt>Đã thu</dt><dd>{money(paid)}</dd></div><div><dt>Còn phải thu</dt><dd>{money(due - paid)}</dd></div></dl><p>{values.filter(h => h.paid >= h.due).length} hộ đóng đủ · {values.filter(h => h.paid > 0n && h.paid < h.due).length} hộ đóng một phần · {values.filter(h => h.paid === 0n && h.due > 0n).length} hộ chưa đóng</p>
      {!selected.length ? <p>Chưa có khoản thu gửi xe trong thời gian đã chọn.</p> : <div className="payment-table-scroll"><table className="payment-table"><thead><tr><th>Hộ</th><th>Phải thu</th><th>Đã đóng</th><th>Còn thiếu</th></tr></thead><tbody>{[...homes].map(([id, h]) => <tr key={id}><th scope="row">{h.code}</th><td>{money(h.due)}</td><td>{money(h.paid)}</td><td>{money(h.due - h.paid)}</td></tr>)}</tbody></table></div>}</>}
  </section>
}
