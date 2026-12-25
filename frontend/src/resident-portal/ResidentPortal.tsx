import { useEffect, useState } from 'react'
import { request } from '../api'
import WorkspaceDialog from '../components/WorkspaceDialog'
import { formatVnd } from '../payments/paymentApi'
import ResidentVoluntary from './ResidentVoluntary'
import '../components/service-workspace.css'

type Invoice = { id: number; name: string; type: string; period: string | null; dueDate: string | null; amount: string; paid: string; remaining: string; status: string }
type Receipt = { invoiceId: number; amount: string; recordedAt: string; status: string }
type Portal = { householdCode: string; apartmentNumber: string | null; invoices: Invoice[]; receipts: Receipt[] }
const date = (value: string | null) => value ? value.slice(0, 10).split('-').reverse().join('/') : 'Chưa có'
const today = () => new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date())
const state = (i: Invoice) => i.status === 'PAID_LATE' ? 'Đóng quá hạn' : Number(i.remaining) <= 0 ? 'Đóng đúng hạn' : i.status === 'OVERDUE' ? 'Quá hạn' : Number(i.paid) > 0 ? 'Đóng một phần' : 'Chưa đóng'

export default function ResidentPortal() {
  const [tab, setTab] = useState<'billing' | 'voluntary'>('billing')
  const [data, setData] = useState<Portal | null>(null)
  const [error, setError] = useState('')
  const [selected, setSelected] = useState<Invoice | null>(null)
  useEffect(() => {
    const controller = new AbortController()
    const load = () => request<Portal>('/api/resident-portal/billing', 'GET', undefined, controller.signal)
      .then(result => { if (!controller.signal.aborted) { setData(result); setError(''); setSelected(current => current ? result.invoices.find(i => i.id === current.id) ?? null : null) } })
      .catch(e => { if (!controller.signal.aborted) setError(e instanceof Error ? e.message : 'Không thể tải hóa đơn.') })
    void load()
    const timer = window.setInterval(() => { if (!document.hidden) void load() }, 30000)
    return () => { window.clearInterval(timer); controller.abort() }
  }, [])
  return <section className="service-workspace">
    <header className="page-heading"><div><p className="eyebrow">CỔNG CƯ DÂN</p><h1>Khoản thu của hộ</h1><p>Theo dõi hóa đơn, thanh toán và các đợt đóng góp của hộ gia đình.</p></div></header>
    <nav className="service-tabs" aria-label="Khoản thu của hộ">
      <button aria-pressed={tab === 'billing'} onClick={() => setTab('billing')}><span className="service-tab-icon" aria-hidden="true">▤</span><span><strong>Hóa đơn của hộ</strong><small>Khoản thu và thanh toán</small></span></button>
      <button aria-pressed={tab === 'voluntary'} onClick={() => setTab('voluntary')}><span className="service-tab-icon" aria-hidden="true">♡</span><span><strong>Đóng góp tự nguyện</strong><small>Đợt đóng góp và lịch sử</small></span></button>
    </nav>
    {tab === 'voluntary' ? <ResidentVoluntary /> : <>
      {error && <p className="form-error" role="alert">{error}</p>}
      {data && data.invoices.some(i => Number(i.remaining) > 0 && i.dueDate && i.dueDate < today()) && <p className="form-error" role="status">Hộ có khoản thu quá hạn chưa đóng đủ. Vui lòng xem hạn đóng của từng khoản.</p>}
      {data && data.invoices.some(i => Number(i.remaining) > 0 && i.dueDate && i.dueDate >= today()) && <p className="form-notice" role="status">Hộ có khoản cần đóng trong thời hạn. Vui lòng liên hệ quản lý để đóng tiền.</p>}
      {!data && !error && <p role="status">Đang tải hóa đơn…</p>}
      {data && <section className="form-card service-panel"><div className="service-panel-head"><h2>Căn hộ {data.apartmentNumber || 'Chưa cập nhật số nhà'}</h2><p>Các khoản thu đã được quản lý phát hành.</p></div>
        {!data.invoices.length ? <div className="empty-state">Chưa có khoản thu được phát hành cho hộ.</div> : <div className="table-wrap"><table>
          <thead><tr><th>Khoản thu</th><th>Kỳ</th><th>Hạn đóng</th><th>Phải đóng</th><th>Đã đóng</th><th>Còn lại</th><th>Trạng thái</th><th>Chi tiết</th></tr></thead>
          <tbody>{data.invoices.map(i => <tr key={i.id}><td><strong>{i.name}</strong><br/><small>{i.type}</small></td><td>{date(i.period)}</td><td>{date(i.dueDate)}</td><td>{formatVnd(i.amount)}</td><td>{formatVnd(i.paid)}</td><td>{formatVnd(i.remaining)}</td><td>{state(i)}</td><td><button className="secondary-button" onClick={() => setSelected(i)}>Xem</button></td></tr>)}</tbody>
        </table></div>}
      </section>}
      {selected && <WorkspaceDialog title={selected.name} busy={false} onClose={() => setSelected(null)}>
        <div className="form-stack"><p>Hạn đóng {date(selected.dueDate)}</p><p>Phải đóng {formatVnd(selected.amount)} · Đã đóng {formatVnd(selected.paid)} · Còn lại {formatVnd(selected.remaining)}</p><p>Trạng thái · {state(selected)}</p>
          <h3>Lịch sử thanh toán</h3>{data?.receipts.filter(r => r.invoiceId === selected.id).length ? data.receipts.filter(r => r.invoiceId === selected.id).map((r, index) => <p key={index}>{date(r.recordedAt)} · {formatVnd(r.amount)} · {r.status === 'CANCELLED' ? 'Đã hủy' : r.status === 'ADJUSTED' ? 'Đã điều chỉnh' : 'Đã ghi nhận'}</p>) : <p>Chưa có thanh toán.</p>}
        </div>
      </WorkspaceDialog>}
    </>}
  </section>
}
