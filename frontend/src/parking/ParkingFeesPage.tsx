import { useState } from 'react'
import { request } from '../api'
import '../components/service-workspace.css'

type Line = { householdId: string; householdCode: string; bikes: number; cars: number; bikeRate: string; carRate: string; amount: string }
const money = (v: string) => Number(v).toLocaleString('vi-VN') + ' đ'

export default function ParkingFeesPage() {
  const [month,setMonth] = useState('')
  const [cutoff,setCutoff] = useState('')
  const [dueDate,setDueDate] = useState('')
  const [lines,setLines] = useState<Line[] | null>(null)
  const [busy,setBusy] = useState(false)
  const [error,setError] = useState('')
  const [notice,setNotice] = useState('')
  async function run(action: () => Promise<void>) {
    if (busy) return
    setBusy(true); setError(''); setNotice('')
    try { await action() } catch(e) { setError(e instanceof Error ? e.message : 'Có lỗi xảy ra.') } finally { setBusy(false) }
  }
  const change = (setter: (v: string) => void, value: string) => { setter(value); setLines(null) }
  return <section className="service-workspace">
    <header className="page-heading"><div><p className="eyebrow">QUẢN LÝ KHOẢN THU</p><h1>Phí gửi xe</h1><p>Phát hành phí gửi xe hàng tháng cho từng hộ.</p></div></header>
    {error && <p className="form-error" role="alert">{error}</p>}
    {notice && <p className="form-notice" role="status">{notice}</p>}
    <section className="form-card service-panel"><div className="service-panel-head"><h2>Phát hành phí gửi xe</h2><p>Chọn kỳ thu và ngày chốt để xem trước số tiền từng hộ.</p></div><div className="service-panel-body">
      <div className="form-stack">
        <label>Kỳ thu <input type="month" value={month} onChange={e => change(setMonth,e.target.value)} /></label>
        <label>Ngày chốt <input type="date" value={cutoff} onChange={e => change(setCutoff,e.target.value)} /></label>
        <label>Hạn đóng <input type="date" value={dueDate} onChange={e => change(setDueDate,e.target.value)} /></label>
        <button className="primary-button" disabled={busy || !month || !cutoff || !dueDate} onClick={() => void run(async () => setLines(await request<Line[]>('/api/parking/preview','POST',{ month,cutoff,dueDate })))}>Xem trước</button>
      </div>
      {lines && <><div className="table-wrap"><table><thead><tr><th>Hộ</th><th>Xe máy</th><th>Ô tô</th><th>Số tiền</th></tr></thead><tbody>{lines.map(l => <tr key={l.householdId}><td>{l.householdCode}</td><td>{l.bikes}</td><td>{l.cars}</td><td>{money(l.amount)}</td></tr>)}</tbody></table></div>
        <p>Tổng {money(String(lines.reduce((n,l) => n + Number(l.amount),0)))}</p>
        <button className="primary-button" disabled={busy || !lines.length} onClick={() => void run(async () => {
          await request('/api/parking/publish','POST',{ request: { month,cutoff,dueDate }, expected: lines }); setLines(null); setNotice('Đã phát hành phí gửi xe.')
        })}>Xác nhận phát hành</button></>}</div>
    </section>
  </section>
}
