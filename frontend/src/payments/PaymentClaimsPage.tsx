import { useEffect, useState } from 'react'
import { request } from '../api'
import WorkspaceDialog from '../components/WorkspaceDialog'
import '../components/service-workspace.css'

type Claim = { id: number; amount: number; status: string; household_code: string; fee_name: string; source_type: string; submitted_at: string; review_note: string | null }
type Row = { id: number; householdId: number; householdCode: string; feeId: number; name: string; dueDate: string | null; amount: number; paid: number; status: string }
const labels: Record<string,string> = { PAID_ON_TIME: 'Đóng đúng hạn', PAID_LATE: 'Đóng quá hạn', OVERDUE: 'Quá hạn chưa đủ', PARTIAL: 'Đóng một phần', UNPAID: 'Chưa đóng', PENDING: 'Chờ duyệt', APPROVED: 'Đã duyệt', REJECTED: 'Đã từ chối' }
const tones: Record<string,string> = { PAID_ON_TIME: 'green', APPROVED: 'green', PAID_LATE: 'red', OVERDUE: 'red', REJECTED: 'red', PARTIAL: 'blue', PENDING: 'amber', UNPAID: 'amber' }
function StatusBadge({ status }: { status: string }) {
  return <span className={`claim-status claim-status-${tones[status] ?? 'blue'}`}>{labels[status] ?? status}</span>
}
const money = (value: number) => Number(value).toLocaleString('vi-VN') + ' đ'
const currentMonth = () => new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date()).slice(0, 7)

export default function PaymentClaimsPage() {
  const [claims, setClaims] = useState<Claim[]>([])
  const [rows, setRows] = useState<Row[]>([])
  const [month, setMonth] = useState(currentMonth)
  const [selected, setSelected] = useState<Claim | null>(null)
  const [note, setNote] = useState('')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
  const [fee, setFee] = useState('')
  const refresh = async () => {
    const [c, r] = await Promise.all([request<Claim[]>('/api/payments/claims'), request<Row[]>('/api/payments/claims/status?month=' + month)])
    setClaims(c); setRows(r)
  }
  useEffect(() => {
    const controller = new AbortController()
    Promise.all([request<Claim[]>('/api/payments/claims', 'GET', undefined, controller.signal),
      request<Row[]>('/api/payments/claims/status?month=' + month, 'GET', undefined, controller.signal)])
      .then(([c,r]) => { if (!controller.signal.aborted) { setClaims(c); setRows(r) } })
      .catch(e => { if (!controller.signal.aborted) setError(e instanceof Error ? e.message : 'Không tải được dữ liệu.') })
    return () => controller.abort()
  }, [month])
  const fees = [...new Map(rows.map(r => [r.feeId, r.name])).entries()]
  const visible = rows.filter(r => !fee || String(r.feeId) === fee)
  const byHousehold = new Map<number, Row[]>()
  for (const row of visible) byHousehold.set(row.householdId, [...(byHousehold.get(row.householdId) ?? []), row])
  const households = [...byHousehold.values()].map(items => ({
    full: items.every(r => r.status.startsWith('PAID_')), paid: items.some(r => r.paid > 0), overdue: items.some(r => r.status === 'OVERDUE'),
    late: items.some(r => r.status === 'PAID_LATE'),
  }))
  async function review(approve: boolean) {
    if (!selected || busy) return
    if (!approve && !note.trim()) { setError('Nhập lý do từ chối.'); return }
    setBusy(true); setError(''); setNotice('')
    try {
      await request(`/api/payments/claims/${selected.id}/${approve ? 'approve' : 'reject'}`, 'POST', approve ? {} : { note })
      setSelected(null); setNote(''); setNotice(approve ? 'Đã duyệt và ghi nhận thanh toán.' : 'Đã từ chối minh chứng.'); await refresh()
    } catch (e) { setError(e instanceof Error ? e.message : 'Không thể xử lý minh chứng.') }
    finally { setBusy(false) }
  }
  return <section className="service-workspace">
    <header className="page-heading"><div><p className="eyebrow">QUẢN LÝ KHOẢN THU</p><h1>Xác nhận thanh toán</h1><p>Duyệt minh chứng và theo dõi tình trạng đóng phí của từng hộ.</p></div></header>
    {error && <p className="form-error" role="alert">{error}</p>}{notice && <p className="form-notice" role="status">{notice}</p>}
    <section className="form-card service-panel"><div className="service-panel-head"><h2>Tình trạng thu phí</h2><p>Đóng đúng hạn và quá hạn dựa trên ngày ghi nhận thanh toán cuối cùng.</p>
      <div className="service-toolbar"><label className="field">Kỳ thu<input type="month" value={month} onChange={e => { if (e.target.value) { setMonth(e.target.value); setFee('') } }} /></label>
        <label className="field">Khoản thu<select value={fee} onChange={e => setFee(e.target.value)}><option value="">Tất cả</option>{fees.map(([id,name]) => <option key={id} value={id}>{name}</option>)}</select></label></div></div>
      <dl className="unified-metrics claim-metrics"><div><dt>Hộ đóng đủ</dt><dd>{households.filter(h => h.full).length}</dd></div>
        <div><dt>Hộ chưa đóng</dt><dd>{households.filter(h => !h.paid && !h.full).length}</dd></div>
        <div><dt>Hộ đóng một phần</dt><dd>{households.filter(h => h.paid && !h.full).length}</dd></div>
        <div><dt>Hộ đóng đủ đúng hạn</dt><dd>{households.filter(h => h.full && !h.late).length}</dd></div>
        <div><dt>Hộ đóng đủ quá hạn</dt><dd>{households.filter(h => h.full && h.late).length}</dd></div>
        <div><dt>Hộ quá hạn còn thiếu</dt><dd>{households.filter(h => h.overdue).length}</dd></div></dl>
      <p className="field-hint claim-hint">Mỗi hộ được đếm một lần trong kỳ. Hộ quá hạn có thể nằm trong nhóm chưa đóng hoặc đóng một phần.</p>
      {visible.length ? <div className="table-wrap"><table><thead><tr><th>Hộ</th><th>Khoản thu</th><th>Hạn đóng</th><th>Phải đóng</th><th>Đã đóng</th><th>Trạng thái</th></tr></thead><tbody>
        {visible.map(r => <tr key={r.id}><td>{r.householdCode}</td><td>{r.name}</td><td>{r.dueDate?.split('-').reverse().join('/') ?? 'Chưa có'}</td><td>{money(r.amount)}</td><td>{money(r.paid)}</td><td><StatusBadge status={r.status} /></td></tr>)}
      </tbody></table></div> : <div className="empty-state">Chưa có khoản thu trong kỳ.</div>}
    </section>
    <section className="form-card service-panel"><div className="service-panel-head"><h2>Minh chứng thanh toán</h2><p>Đối chiếu ảnh với khoản tiền thực nhận trước khi duyệt.</p></div>
      {claims.length ? <div className="table-wrap"><table><thead><tr><th>Hộ</th><th>Khoản thu</th><th>Số tiền</th><th>Trạng thái</th><th>Thao tác</th></tr></thead><tbody>
        {claims.map(c => <tr key={c.id}><td>{c.household_code}</td><td>{c.fee_name}{c.source_type === 'VOLUNTARY' && <small> · Tự nguyện</small>}</td><td>{money(c.amount)}</td><td><StatusBadge status={c.status} /></td><td><button className="secondary-button" onClick={() => { setSelected(c); setNote(''); setError('') }}>Xem ảnh</button></td></tr>)}
      </tbody></table></div> : <div className="empty-state">Chưa có minh chứng được gửi.</div>}
    </section>
    {selected && <WorkspaceDialog title={`Minh chứng · ${selected.household_code}`} busy={busy} onClose={() => setSelected(null)}>
      <div className="form-stack"><p>{selected.fee_name} · {money(selected.amount)} · {labels[selected.status]}</p>
        <img className="claim-image" src={`/api/payments/claims/${selected.id}/image`} alt="Ảnh minh chứng thanh toán" />
        {error && <p className="form-error" role="alert">{error}</p>}
        {selected.status === 'PENDING' && <><button className="primary-button" disabled={busy} onClick={() => void review(true)}>Duyệt và ghi nhận thanh toán</button>
          <label className="field">Lý do từ chối<input maxLength={500} value={note} onChange={e => setNote(e.target.value)} /></label>
          <button className="secondary-button" disabled={busy} onClick={() => void review(false)}>Từ chối</button></>}
        {selected.review_note && <p>Ghi chú · {selected.review_note}</p>}
      </div>
    </WorkspaceDialog>}
  </section>
}
