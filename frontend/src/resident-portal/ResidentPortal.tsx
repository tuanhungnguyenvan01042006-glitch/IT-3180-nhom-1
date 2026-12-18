import { useEffect, useState } from 'react'
import { request } from '../api'
import WorkspaceDialog from '../components/WorkspaceDialog'
import '../components/service-workspace.css'

type Invoice = { id: number; name: string; type: string; period: string | null; dueDate: string | null; amount: string; paid: string; remaining: string }
type Receipt = { invoiceId: number; amount: string; recordedAt: string; status: string }
type Portal = { householdCode: string; invoices: Invoice[]; receipts: Receipt[] }
const money = (value: string) => new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(Number(value))
const date = (value: string | null) => value ? value.slice(0, 10).split('-').reverse().join('/') : 'Chưa có'

export default function ResidentPortal() {
  const [data, setData] = useState<Portal | null>(null)
  const [error, setError] = useState('')
  const [selected, setSelected] = useState<Invoice | null>(null)
  useEffect(() => {
    const controller = new AbortController()
    request<Portal>('/api/resident-portal/billing', 'GET', undefined, controller.signal)
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch(e => { if (!controller.signal.aborted) setError(e instanceof Error ? e.message : 'Không thể tải hóa đơn.') })
    return () => controller.abort()
  }, [])
  return <section className="service-workspace">
    <header className="page-heading"><div><p className="eyebrow">CỔNG CƯ DÂN</p><h1>Hóa đơn của hộ</h1><p>Theo dõi các khoản phải đóng và lịch sử thanh toán của hộ gia đình.</p></div></header>
    {error && <p className="form-error" role="alert">{error}</p>}
    {!data && !error && <p role="status">Đang tải hóa đơn…</p>}
    {data && <section className="form-card service-panel"><div className="service-panel-head"><h2>Hộ {data.householdCode}</h2><p>Các khoản thu đã được quản lý phát hành.</p></div>
      {!data.invoices.length ? <div className="empty-state">Chưa có khoản thu được phát hành cho hộ.</div> : <div className="table-wrap"><table>
        <thead><tr><th>Khoản thu</th><th>Kỳ</th><th>Hạn đóng</th><th>Phải đóng</th><th>Đã đóng</th><th>Còn lại</th><th>Chi tiết</th></tr></thead>
        <tbody>{data.invoices.map(i => <tr key={i.id}><td><strong>{i.name}</strong><br/><small>{i.type}</small></td><td>{date(i.period)}</td><td>{date(i.dueDate)}</td>
          <td>{money(i.amount)}</td><td>{money(i.paid)}</td><td>{money(i.remaining)}</td><td><button className="secondary-button" onClick={() => setSelected(i)}>Xem</button></td></tr>)}</tbody>
      </table></div>}
    </section>}
    {selected && <WorkspaceDialog title={selected.name} busy={false} onClose={() => setSelected(null)}>
      <div className="form-stack"><p>Hạn đóng {date(selected.dueDate)}</p><p>Phải đóng {money(selected.amount)} · Đã đóng {money(selected.paid)} · Còn lại {money(selected.remaining)}</p>
        <h3>Lịch sử thanh toán</h3>{data?.receipts.filter(r => r.invoiceId === selected.id).length ? data.receipts.filter(r => r.invoiceId === selected.id).map((r, index) =>
          <p key={index}>{date(r.recordedAt)} · {money(r.amount)} · {r.status === 'CANCELLED' ? 'Đã hủy' : r.status === 'ADJUSTED' ? 'Đã điều chỉnh' : 'Đã ghi nhận'}</p>) : <p>Chưa có thanh toán.</p>}
      </div>
    </WorkspaceDialog>}
  </section>
}
