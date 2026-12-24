import { useEffect, useState } from 'react'
import { request } from '../api'
import WorkspaceDialog from '../components/WorkspaceDialog'
import ResidentVoluntary from './ResidentVoluntary'
import '../components/service-workspace.css'

type Invoice = { id: number; name: string; type: string; period: string | null; dueDate: string | null; amount: string; paid: string; remaining: string; status: string }
type Receipt = { invoiceId: number; amount: string; recordedAt: string; status: string }
type Portal = { householdCode: string; apartmentNumber: string | null; invoices: Invoice[]; receipts: Receipt[] }
type Claim = { id: number; household_fee_id: number; amount: number; status: string; review_note: string | null }
const money = (value: string) => new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(Number(value))
const date = (value: string | null) => value ? value.slice(0, 10).split('-').reverse().join('/') : 'Chưa có'
const today = () => new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date())
const readImage = (file: File) => new Promise<string>((resolve, reject) => {
  const reader = new FileReader()
  reader.onload = () => resolve(String(reader.result).split(',')[1])
  reader.onerror = () => reject(new Error('Không đọc được ảnh.'))
  reader.readAsDataURL(file)
})

export default function ResidentPortal() {
  const [tab,setTab] = useState<'billing' | 'voluntary'>('billing')
  const [data, setData] = useState<Portal | null>(null)
  const [error, setError] = useState('')
  const [selected, setSelected] = useState<Invoice | null>(null)
  const [claims, setClaims] = useState<Claim[]>([])
  const [amount, setAmount] = useState('')
  const [file, setFile] = useState<File | null>(null)
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    const load = () => Promise.all([request<Portal>('/api/resident-portal/billing', 'GET', undefined, controller.signal),
      request<Claim[]>('/api/resident-portal/payment-claims', 'GET', undefined, controller.signal)])
      .then(([result, claims]) => { if (!controller.signal.aborted) { setData(result); setClaims(claims); setSelected(current => current ? result.invoices.find(i => i.id === current.id) ?? null : null) } })
      .catch(e => { if (!controller.signal.aborted) setError(e instanceof Error ? e.message : 'Không thể tải hóa đơn.') })
    void load()
    const timer = window.setInterval(() => { if (!document.hidden) void load() }, 30000)
    return () => { window.clearInterval(timer); controller.abort() }
  }, [])
  const latest = (id: number) => claims.find(c => Number(c.household_fee_id) === id)
  const state = (i: Invoice) => i.status === 'PAID_LATE' ? 'Đóng quá hạn' : Number(i.remaining) <= 0 ? 'Đóng đúng hạn' : latest(i.id)?.status === 'PENDING' ? 'Chờ duyệt' : i.status === 'OVERDUE' ? 'Quá hạn' : Number(i.paid) > 0 ? 'Đóng một phần' : 'Chưa đóng'
  function open(i: Invoice) { setSelected(i); setAmount(i.remaining); setFile(null); setError(''); setNotice('') }
  async function submit(event: React.FormEvent) {
    event.preventDefault()
    if (!selected || !file || busy) return
    if (!['image/png', 'image/jpeg'].includes(file.type) || file.size > 2097152) { setError('Chọn ảnh PNG hoặc JPEG tối đa 2 MB.'); return }
    setBusy(true); setError('')
    try {
      await request('/api/resident-portal/payment-claims', 'POST', { householdFeeId: String(selected.id), amount, image: await readImage(file) })
      setClaims(await request<Claim[]>('/api/resident-portal/payment-claims')); setFile(null); setNotice('Đã gửi minh chứng, vui lòng chờ quản lý duyệt.'); setSelected(null)
    } catch (e) { setError(e instanceof Error ? e.message : 'Không gửi được minh chứng.') }
    finally { setBusy(false) }
  }
  return <section className="service-workspace">
    <header className="page-heading"><div><p className="eyebrow">CỔNG CƯ DÂN</p><h1>Khoản thu của hộ</h1><p>Theo dõi hóa đơn, thanh toán và các đợt đóng góp của hộ gia đình.</p></div></header>
    <nav className="service-tabs" aria-label="Khoản thu của hộ">
      <button aria-pressed={tab === 'billing'} onClick={() => setTab('billing')}><span className="service-tab-icon" aria-hidden="true">▤</span><span><strong>Hóa đơn của hộ</strong><small>Khoản thu và thanh toán</small></span></button>
      <button aria-pressed={tab === 'voluntary'} onClick={() => setTab('voluntary')}><span className="service-tab-icon" aria-hidden="true">♡</span><span><strong>Đóng góp tự nguyện</strong><small>Đợt đóng góp và lịch sử</small></span></button>
    </nav>
    {tab === 'voluntary' ? <ResidentVoluntary /> : <>
    {error && <p className="form-error" role="alert">{error}</p>}
    {notice && <p className="form-notice" role="status">{notice}</p>}
    {data && data.invoices.some(i => Number(i.remaining) > 0 && i.dueDate && i.dueDate < today()) &&
      <p className="form-error" role="status">Hộ có khoản thu quá hạn chưa đóng đủ. Vui lòng xem hạn đóng của từng khoản.</p>}
    {data && data.invoices.some(i => Number(i.remaining) > 0 && i.dueDate && i.dueDate >= today()) &&
      <p className="form-notice" role="status">Hộ có khoản cần đóng trong thời hạn. Xem chi tiết để gửi minh chứng.</p>}
    {!data && !error && <p role="status">Đang tải hóa đơn…</p>}
    {data && <section className="form-card service-panel"><div className="service-panel-head"><h2>Căn hộ {data.apartmentNumber || 'Chưa cập nhật số nhà'}</h2><p>Các khoản thu đã được quản lý phát hành.</p></div>
      {!data.invoices.length ? <div className="empty-state">Chưa có khoản thu được phát hành cho hộ.</div> : <div className="table-wrap"><table>
        <thead><tr><th>Khoản thu</th><th>Kỳ</th><th>Hạn đóng</th><th>Phải đóng</th><th>Đã đóng</th><th>Còn lại</th><th>Trạng thái</th><th>Chi tiết</th></tr></thead>
        <tbody>{data.invoices.map(i => <tr key={i.id}><td><strong>{i.name}</strong><br/><small>{i.type}</small></td><td>{date(i.period)}</td><td>{date(i.dueDate)}</td>
          <td>{money(i.amount)}</td><td>{money(i.paid)}</td><td>{money(i.remaining)}</td><td>{state(i)}</td><td><button className="secondary-button" onClick={() => open(i)}>Xem</button></td></tr>)}</tbody>
      </table></div>}
    </section>}
    {selected && <WorkspaceDialog title={selected.name} busy={busy} onClose={() => setSelected(null)}>
      <div className="form-stack"><p>Hạn đóng {date(selected.dueDate)}</p><p>Phải đóng {money(selected.amount)} · Đã đóng {money(selected.paid)} · Còn lại {money(selected.remaining)}</p>
        <p>Trạng thái · {state(selected)}</p>
        {error && <p className="form-error" role="alert">{error}</p>}
        {latest(selected.id)?.status === 'REJECTED' && <p>Minh chứng bị từ chối · {latest(selected.id)?.review_note}</p>}
        {latest(selected.id)?.status === 'APPROVED' && <p className="form-notice">Minh chứng đã được duyệt.</p>}
        {Number(selected.remaining) > 0 && latest(selected.id)?.status !== 'PENDING' && <form className="form-stack" onSubmit={submit}>
          <h3>Gửi xác nhận thanh toán</h3><label className="field">Số tiền đã chuyển<input type="number" min="0.01" step="0.01" max={selected.remaining} required value={amount} onChange={e => setAmount(e.target.value)} /></label>
          <label className="field">Ảnh minh chứng hoặc mã QR<input type="file" accept="image/png,image/jpeg" required onChange={e => setFile(e.target.files?.[0] ?? null)} /><small>PNG hoặc JPEG, tối đa 2 MB.</small></label>
          <button className="primary-button" disabled={busy || !file}>Xác nhận đã chuyển tiền</button></form>}
        <h3>Lịch sử thanh toán</h3>{data?.receipts.filter(r => r.invoiceId === selected.id).length ? data.receipts.filter(r => r.invoiceId === selected.id).map((r, index) =>
          <p key={index}>{date(r.recordedAt)} · {money(r.amount)} · {r.status === 'CANCELLED' ? 'Đã hủy' : r.status === 'ADJUSTED' ? 'Đã điều chỉnh' : 'Đã ghi nhận'}</p>) : <p>Chưa có thanh toán.</p>}
      </div>
    </WorkspaceDialog>}</>}
  </section>
}
