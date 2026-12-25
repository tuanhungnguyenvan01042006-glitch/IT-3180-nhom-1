import { useEffect, useState } from 'react'
import { request } from '../api'
import { formatVnd } from '../payments/paymentApi'

type Campaign = { id: number; name: string; startsOn: string | null; endsOn: string | null; open: boolean; contributed: string }
type Receipt = { id: number; voluntary_fee_id: number; amount: number | string; recorded_at: string; status: string }
type Data = { householdCode: string; campaigns: Campaign[]; receipts: Receipt[] }
const date = (value: string | null) => value ? value.slice(0, 10).split('-').reverse().join('/') : 'Chưa có'

export default function ResidentVoluntary() {
  const [data, setData] = useState<Data | null>(null)
  const [error, setError] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    const refresh = () => request<Data>('/api/resident-portal/voluntary', 'GET', undefined, controller.signal).then(result => { if (!controller.signal.aborted) { setData(result); setError('') } }).catch(e => { if (!controller.signal.aborted) setError(e instanceof Error ? e.message : 'Không tải được đóng góp.') })
    void refresh()
    const timer = window.setInterval(() => { if (!document.hidden) void refresh() }, 30000)
    return () => { window.clearInterval(timer); controller.abort() }
  }, [])
  return <section className="form-card service-panel"><div className="service-panel-head"><h2>Đóng góp tự nguyện{data && ` · ${data.householdCode}`}</h2><p>Theo dõi các đợt đóng góp và số tiền đã được ghi nhận của hộ. Vui lòng liên hệ quản lý để đóng góp.</p></div>
    {error && <p className="form-error" role="alert">{error}</p>}{!data && !error && <p role="status">Đang tải đóng góp…</p>}
    {data && (data.campaigns.length ? <div className="table-wrap"><table><thead><tr><th>Đợt đóng góp</th><th>Thời gian</th><th>Hộ đã đóng</th><th>Trạng thái</th></tr></thead><tbody>{data.campaigns.map(c => <tr key={c.id}><td>{c.name}</td><td>{date(c.startsOn)} – {date(c.endsOn)}</td><td>{formatVnd(c.contributed)}</td><td>{c.open ? 'Đang nhận' : 'Đã kết thúc'}</td></tr>)}</tbody></table></div> : <div className="empty-state">Chưa có đợt đóng góp đang mở hoặc lịch sử của hộ.</div>)}
    {data && data.receipts.length > 0 && <div className="service-panel-head"><h2>Lịch sử đóng góp</h2>{data.receipts.map(r => <p key={r.id}>{data.campaigns.find(c => c.id === Number(r.voluntary_fee_id))?.name ?? 'Đóng góp'} · {date(r.recorded_at)} · {formatVnd(String(r.amount))} · {r.status === 'CANCELLED' ? 'Đã hủy' : r.status === 'ADJUSTED' ? 'Đã điều chỉnh' : 'Đã ghi nhận'}</p>)}</div>}
  </section>
}
