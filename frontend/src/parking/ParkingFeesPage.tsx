import { useEffect, useImperativeHandle, useRef, useState, type FormEvent, type Ref } from 'react'
import { ApiError, request } from '../api'
import WorkspaceDialog from '../components/WorkspaceDialog'
import FeeActionDialog from '../fees/FeeActionDialog'
import { formatVnd } from '../payments/paymentApi'
import type { FeeManagerHandle } from '../fees/FeePage'
import '../fees/fees.css'

type Batch = { month: string; name: string; dueDate: string; description: string | null; feeId: number | null; total: string }
type Draft = { month: string; name: string; dueDate: string; description: string }
type Line = { householdId: string; householdCode: string; bikes: number; cars: number; bikeRate: string; carRate: string; amount: string }
type Detail = { batch: Batch; lines: Line[]; draftVersion: string | null }
const current = () => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit' }).format(new Date())
const blank = (): Draft => ({ month: '', name: '', dueDate: '', description: '' })
const period = (text: string) => text.split('-').reverse().join('/')
const date = (text: string) => text.split('-').reverse().join('/')
export default function ParkingFeesPage({ ref, onUpdated }: { ref?: Ref<FeeManagerHandle>; onUpdated?: () => void | Promise<void> }) {
  const [view, setView] = useState<'list' | 'form' | 'rates' | 'detail' | null>(null)
  const [batches, setBatches] = useState<Batch[]>([])
  const [rates, setRates] = useState<{ type: string; amount: string }[]>([])
  const [draft, setDraft] = useState<Draft>(blank)
  const [original, setOriginal] = useState<string | null>(null)
  const [detail, setDetail] = useState<Detail | null>(null)
  const [confirm, setConfirm] = useState<{ kind: 'delete'; batch: Batch } | { kind: 'issue'; detail: Detail } | null>(null)
  const [year, setYear] = useState(() => current().slice(0, 4))
  const [month, setMonth] = useState(() => current().slice(5, 7))
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [dateError, setDateError] = useState('')
  const submitting = useRef(false)
  async function refresh() { setBatches(await request<Batch[]>('/api/parking/batches')) }
  useEffect(() => { void request<Batch[]>('/api/parking/batches').then(setBatches).catch(e => setError(e.message)) }, [])
  async function run(action: () => Promise<void>) {
    if (submitting.current) return
    submitting.current = true; setBusy(true); setError(''); setNotice('')
    try { await action() } catch (e) { setError(e instanceof Error ? e.message : 'Không thể xử lý khoản thu gửi xe.') }
    finally { submitting.current = false; setBusy(false) }
  }
  function edit(batch: Batch | null) {
    setOriginal(batch?.month ?? null); setDraft(batch ? { month: batch.month, name: batch.name, dueDate: batch.dueDate, description: batch.description ?? '' } : blank()); setError(''); setNotice(''); setDateError(''); setView('form')
  }
  useImperativeHandle(ref, () => ({ openCreate: () => edit(null), openActive: () => { setView('list'); void run(refresh) }, openTypes: () => { setView('rates'); void run(async () => setRates(await request('/api/parking/rates'))) } }))
  function save(e: FormEvent<HTMLFormElement>) {
    e.preventDefault(); setDateError('')
    if (draft.dueDate && draft.month && draft.dueDate < `${draft.month}-01`) { setDateError('Hạn đóng không được trước tháng thu.'); return }
    if (!e.currentTarget.reportValidity()) return
    void run(async () => {
      await request(original ? `/api/parking/batches/${original}` : '/api/parking/batches', original ? 'PUT' : 'POST', draft)
      setYear(draft.month.slice(0, 4)); setMonth(draft.month.slice(5, 7)); setView('list'); await refresh(); setNotice(original ? 'Đã cập nhật bản nháp khoản thu gửi xe.' : 'Đã tạo bản nháp. Chọn Phát hành trong danh sách khi sẵn sàng.')
    })
  }
  function prepare(batch: Batch) {
    void run(async () => {
      const data = await request<Detail>(`/api/parking/batches/${batch.month}`)
      if (data.batch.feeId) { await refresh(); throw new Error('Khoản thu đã phát hành. Danh sách đã được cập nhật.') }
      if (!data.lines.length) throw new Error('Chưa có hộ có xe đăng ký cho tháng thu. Hãy sửa hoặc giữ bản nháp để phát hành sau.')
      setConfirm({ kind: 'issue', detail: data })
    })
  }
  function confirmAction() {
    if (!confirm) return
    void run(async () => {
      if (confirm.kind === 'delete') { await request(`/api/parking/batches/${confirm.batch.month}`, 'DELETE'); setConfirm(null); await refresh(); setNotice('Đã xóa bản nháp khoản thu gửi xe.') }
      else {
        try { await request(`/api/parking/batches/${confirm.detail.batch.month}/issue`, 'POST', { draftVersion: confirm.detail.draftVersion }) }
        catch (e) { if (e instanceof ApiError && e.status === 409) { setConfirm(null); await refresh() }; throw e }
        setConfirm(null); setView('list'); await refresh(); await onUpdated?.(); setNotice('Đã phát hành phí gửi xe và cập nhật công nợ.')
      }
    })
  }
  const visible = batches.filter(b => b.month.slice(0, 4) === year && (!month || b.month.slice(5, 7) === month))
  const years = [...new Set([current().slice(0, 4), year, ...batches.map(b => b.month.slice(0, 4))])].sort().reverse()
  const title = view === 'form' ? original ? 'Sửa bản nháp khoản thu gửi xe' : 'Tạo bản nháp khoản thu gửi xe' : view === 'rates' ? 'Đơn giá gửi xe' : view === 'detail' ? 'Chi tiết khoản thu gửi xe' : 'Danh sách khoản thu gửi xe'
  return <div className="parking-fee-manager">
    {!view && error && <p className="form-error" role="alert">{error}</p>}{!view && notice && <p className="form-notice" role="status">{notice}</p>}
    {view && !confirm && <WorkspaceDialog title={title} step={view === 'form' || view === 'detail' ? view : null} backLabel="Danh sách khoản thu" busy={busy} onBack={() => { setError(''); setView('list') }} onClose={() => setView(null)}>
      {error && <p className="form-error" role="alert">{error}</p>}{notice && <p className="form-notice" role="status">{notice}</p>}
      {view === 'list' && <>
        <p>Tiền được tính từ số xe đăng ký của từng hộ trong tháng thu và đơn giá từng loại xe. Sửa hoặc xóa bản nháp; khoản đã phát hành giữ lịch sử.</p>
        <div className="fee-actions fee-period-filters"><div className="field"><label htmlFor="parking-fee-year">Năm thu</label><select id="parking-fee-year" value={year} onChange={e => setYear(e.target.value)}>{years.map(value => <option key={value}>{value}</option>)}</select></div><div className="field"><label htmlFor="parking-fee-month-filter">Tháng thu</label><select id="parking-fee-month-filter" value={month} onChange={e => setMonth(e.target.value)}><option value="">Tất cả tháng trong năm</option>{Array.from({ length: 12 }, (_, i) => String(i + 1).padStart(2, '0')).map(value => <option key={value} value={value}>Tháng {value}</option>)}</select></div></div>
        {!visible.length ? <p>Không có khoản thu gửi xe phù hợp.</p> : <ul className="fee-current-list">{visible.map(b => <li key={b.month}><div><strong>{b.name}</strong><p>{b.feeId ? 'Đã phát hành' : 'Bản nháp'} · Tháng {period(b.month)}</p><p>{b.feeId ? 'Tổng phải thu' : 'Tạm tính theo dữ liệu xe hiện tại'}: {formatVnd(b.total)}</p></div><div className="fee-current-deadline"><span>Hạn đóng</span><strong>{date(b.dueDate)}</strong></div><div className="fee-actions">{!b.feeId ? <><button type="button" className="secondary-button" disabled={busy} onClick={() => edit(b)}>Sửa bản nháp</button><button type="button" className="secondary-button" disabled={busy} onClick={() => { setError(''); setConfirm({ kind: 'delete', batch: b }) }}>Xóa bản nháp</button><button type="button" className="primary-button" disabled={busy} onClick={() => prepare(b)}>Phát hành</button></> : <button type="button" className="secondary-button" disabled={busy} onClick={() => void run(async () => { setDetail(await request(`/api/parking/batches/${b.month}`)); setView('detail') })}>Xem khoản thu</button>}</div></li>)}</ul>}
      </>}
      {view === 'form' && <form className="form-stack" noValidate onSubmit={save}>
        <div className="field"><label htmlFor="parking-fee-name">Tên khoản thu</label><input id="parking-fee-name" required maxLength={160} disabled={busy} value={draft.name} onChange={e => setDraft({ ...draft, name: e.target.value })} /></div>
        <div className="field"><label htmlFor="parking-fee-month">Tháng thu</label><input id="parking-fee-month" type="month" required disabled={busy} value={draft.month} onChange={e => { setDraft({ ...draft, month: e.target.value }); setDateError('') }} /></div>
        <div className="field"><label htmlFor="parking-fee-due">Hạn đóng</label><input id="parking-fee-due" type="date" required disabled={busy} value={draft.dueDate} aria-invalid={!!dateError} aria-describedby={dateError ? 'parking-fee-date-error' : undefined} onChange={e => { setDraft({ ...draft, dueDate: e.target.value }); setDateError('') }} />{dateError && <p id="parking-fee-date-error" className="form-error" role="alert">{dateError}</p>}</div>
        <div className="field"><label htmlFor="parking-fee-description">Mô tả</label><input id="parking-fee-description" maxLength={500} disabled={busy} value={draft.description} onChange={e => setDraft({ ...draft, description: e.target.value })} /></div>
        <p>Số tiền tự tính theo xe máy/ô tô đã đăng ký; không nhập tiền thủ công hoặc tính theo diện tích.</p>
        <button className="primary-button" disabled={busy}>{original ? 'Lưu thay đổi' : 'Tạo bản nháp khoản thu'}</button>
      </form>}
      {view === 'rates' && <ul className="fee-list">{rates.map(r => <li key={r.type}><strong>{r.type === 'CAR' ? 'Ô tô' : 'Xe máy'}</strong><span>{formatVnd(r.amount)} / xe / tháng</span></li>)}</ul>}
      {view === 'detail' && detail && <><p>{detail.batch.name} · Tháng {period(detail.batch.month)} · Hạn {date(detail.batch.dueDate)}</p><div className="payment-table-scroll"><table className="payment-table"><thead><tr><th>Hộ</th><th>Xe máy · đơn giá</th><th>Ô tô · đơn giá</th><th>Phải thu</th></tr></thead><tbody>{detail.lines.map(l => <tr key={l.householdId}><th scope="row">{l.householdCode}</th><td>{l.bikes} × {formatVnd(l.bikeRate)}</td><td>{l.cars} × {formatVnd(l.carRate)}</td><td>{formatVnd(l.amount)}</td></tr>)}</tbody></table></div></>}
    </WorkspaceDialog>}
    {confirm && <FeeActionDialog title={confirm.kind === 'delete' ? 'Xóa bản nháp khoản thu gửi xe?' : 'Phát hành phí gửi xe?'} busy={busy} onClose={() => { setConfirm(null); setError('') }}>{error && <p className="form-error" role="alert">{error}</p>}<p>{confirm.kind === 'delete' ? `${confirm.batch.name} · Tháng ${period(confirm.batch.month)}. Bản nháp này sẽ được xóa.` : `${confirm.detail.batch.name} · ${period(confirm.detail.batch.month)} · ${confirm.detail.lines.length} hộ · ${formatVnd(confirm.detail.batch.total)}. Sau phát hành không thể sửa hoặc xóa khoản thu.`}</p><div className="fee-dialog-actions"><button type="button" data-cancel className="secondary-button" disabled={busy} onClick={() => setConfirm(null)}>Hủy</button><button type="button" className="primary-button" disabled={busy} onClick={confirmAction}>{confirm.kind === 'delete' ? 'Xóa bản nháp' : 'Phát hành khoản thu'}</button></div></FeeActionDialog>}
  </div>
}
