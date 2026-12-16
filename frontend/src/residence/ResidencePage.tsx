import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { ApiError } from '../api'
import ResidentSelector from '../households/ResidentSelector'
import ActionDialog from '../fees/FeeActionDialog'
import { businessToday, residenceApi, validateResidence, type Residence, type ResidenceDraft, type ResidencePage as Page } from './residenceApi'
import '../households/households.css'

const statuses = { SCHEDULED: 'Sắp diễn ra', ACTIVE: 'Đang hiệu lực', ENDED: 'Đã kết thúc', CANCELLED: 'Đã hủy' }
const types = { TEMPORARY_STAY: 'Tạm trú', TEMPORARY_ABSENCE: 'Tạm vắng' }
export default function ResidencePage() {
  const [householdId, setHouseholdId] = useState('')
  const [residentId, setResidentId] = useState('')
  const [residentName, setResidentName] = useState('')
  const [type, setType] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState<Page | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
  const [filterOpen, setFilterOpen] = useState(false)
  const [draft, setDraft] = useState<ResidenceDraft>({ residentId: '', type: 'TEMPORARY_STAY', startDate: businessToday(), endDate: '', note: '' })
  const [fields, setFields] = useState<Record<string, string>>({})
  const [action, setAction] = useState<{ record: Residence; type: 'end' | 'cancel' } | null>(null)
  const [endDate, setEndDate] = useState(businessToday())
  const [reason, setReason] = useState('')
  const sequence = useRef(0)
  const submitting = useRef(false)
  const load = useCallback(async (signal?: AbortSignal) => {
    const current = ++sequence.current
    setLoading(true); setError('')
    try { const result = await residenceApi.list(page, { householdId, residentId, type, status }, signal); if (!signal?.aborted && current === sequence.current) setData(result) }
    catch (cause) { if (!signal?.aborted && current === sequence.current) setError(cause instanceof Error ? cause.message : 'Không tải được hồ sơ.') }
    finally { if (!signal?.aborted && current === sequence.current) setLoading(false) }
  }, [page, householdId, residentId, type, status])
  useEffect(() => { const controller = new AbortController(); void Promise.resolve().then(() => load(controller.signal)); return () => controller.abort() }, [load])
  async function submit(event: FormEvent, operation: () => Promise<unknown>, success: string) {
    event.preventDefault()
    if (submitting.current) return
    submitting.current = true; setBusy(true); setError(''); setNotice('')
    try { await operation(); setNotice(success); setAction(null); await load() }
    catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Không lưu được hồ sơ.')
      if (cause instanceof ApiError) setFields(Object.fromEntries(cause.fields.map(field => [field.field, field.message])))
    } finally { submitting.current = false; setBusy(false) }
  }
  function register(event: FormEvent) {
    event.preventDefault()
    const input = { ...draft, residentId }
    const errors = validateResidence(input); setFields(errors)
    if (!Object.keys(errors).length) void submit(event, () => residenceApi.create(input), 'Đã đăng ký hồ sơ cư trú.')
  }
  return <section className="households" aria-labelledby="residence-title">
    <h1 id="residence-title">Tạm trú, tạm vắng</h1><p>Chọn nhân khẩu đã có trong hộ đang hoạt động. Khoảng ngày tính cả hai ngày biên; để trống ngày kết thúc nếu chưa xác định.</p>
    {notice && <p className="success" role="status">{notice}</p>}
    {error && <div className="alert" role="alert">{error} <button onClick={() => void load()} disabled={busy}>Tải lại hồ sơ</button></div>}
    <button type="button" className="household-search-button residence-filter-button" aria-haspopup="dialog" aria-expanded={filterOpen} onClick={() => setFilterOpen(true)}>
      <svg aria-hidden="true" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round"><circle cx="10.5" cy="10.5" r="6.5"/><path d="m16 16 4 4"/></svg>
      Bộ lọc cư trú
    </button>
    {(householdId || residentId || type || status) && <p role="status">Đang áp dụng bộ lọc{residentId && ` · ${residentName || `Nhân khẩu #${residentId}`}`}</p>}
    {filterOpen && <ActionDialog title="Bộ lọc cư trú" busy={busy} onClose={() => setFilterOpen(false)}><ResidentSelector householdId={householdId} residentId={residentId} disabled={busy} onHousehold={id => { setHouseholdId(id); setResidentId(''); setResidentName(''); setPage(0); setAction(null) }} onResident={(id, resident) => { setResidentId(id); setResidentName(resident?.fullName ?? ''); setPage(0); setAction(null) }} />
      <div className="field"><label htmlFor="residence-type-filter">Lọc loại hồ sơ</label><select id="residence-type-filter" value={type} disabled={busy} onChange={event => { setType(event.target.value); setPage(0) }}><option value="">Tất cả</option>{Object.entries(types).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</select></div>
      <div className="field"><label htmlFor="residence-status-filter">Lọc trạng thái</label><select id="residence-status-filter" value={status} disabled={busy} onChange={event => { setStatus(event.target.value); setPage(0) }}><option value="">Tất cả</option>{Object.entries(statuses).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</select></div>
      <button disabled={busy} onClick={() => { setHouseholdId(''); setResidentId(''); setResidentName(''); setType(''); setStatus(''); setPage(0); setAction(null) }}>Xóa bộ lọc cư trú</button>
      <button type="button" className="primary" onClick={() => setFilterOpen(false)}>Xong</button>
    </ActionDialog>}
    <div className="household-grid residence-grid"><section className="household-card residence-list" aria-label="Danh sách cư trú" aria-busy={loading}>
      <h2>Hồ sơ cư trú · {data?.totalElements ?? 0}</h2>
      {loading ? <p role="status">Đang tải hồ sơ…</p> : <>{data?.items.length === 0 ? <p className="empty">Không có hồ sơ phù hợp.</p> : <ul className="member-list">{data?.items.map(record => <li key={record.id}>
        <div><strong>{types[record.type]} · {record.residentName || `Nhân khẩu ${record.residentId}`}</strong><p>{record.startDate} → {record.endDate ?? 'Chưa xác định'} · {statuses[record.status]}</p>
          {record.note && <p>{record.note}</p>}{record.cancelReason && <p>Lý do hủy: {record.cancelReason}</p>}</div>
        {record.status === 'ACTIVE' && <button disabled={busy} onClick={() => { setAction({ record, type: 'end' }); setEndDate(businessToday()); setFields({}) }}>Kết thúc #{record.id}</button>}
        {['ACTIVE', 'SCHEDULED'].includes(record.status) && <button disabled={busy} onClick={() => { setAction({ record, type: 'cancel' }); setReason(''); setFields({}) }}>Hủy #{record.id}</button>}
      </li>)}</ul>}
      <nav className="pagination" aria-label="Phân trang cư trú"><button disabled={busy || page === 0} onClick={() => setPage(page - 1)}>Trang trước</button><span>{page + 1} / {Math.max(1, data?.totalPages ?? 1)}</span><button disabled={busy || !data || page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>Trang sau</button></nav></>}
      {action && <form className="household-edit" onSubmit={event => {
        if (!window.confirm(`${action.type === 'end' ? 'Kết thúc' : 'Hủy'} hồ sơ #${action.record.id}?`)) { event.preventDefault(); return }
        void submit(event, () => action.type === 'end' ? residenceApi.end(action.record, endDate) : residenceApi.cancel(action.record, reason), 'Đã cập nhật hồ sơ cư trú.')
      }}><h3>{action.type === 'end' ? 'Kết thúc hồ sơ' : 'Hủy hồ sơ'} #{action.record.id}</h3>
        {action.type === 'end' ? <div className="field"><label htmlFor="residence-end">Ngày kết thúc</label><input id="residence-end" required type="date" min={action.record.startDate} max={businessToday()} value={endDate} onChange={event => setEndDate(event.target.value)} /><p className="field-help">Kết thúc hôm nay vẫn hiệu lực hết ngày hôm nay.</p></div> : <div className="field"><label htmlFor="residence-reason">Lý do hủy</label><textarea id="residence-reason" required maxLength={500} value={reason} onChange={event => setReason(event.target.value)} /></div>}
        <button className="primary" disabled={busy}>Xác nhận hồ sơ</button><button type="button" disabled={busy} onClick={() => setAction(null)}>Đóng</button>
      </form>}
    </section><section className="household-card"><h2>Đăng ký cư trú</h2><form onSubmit={register} noValidate>
      <p>{residentId ? `Nhân khẩu được chọn: ${residentName || `#${residentId}`}` : 'Chọn hộ và nhân khẩu trong bộ lọc để đăng ký.'}</p><div className="field"><label htmlFor="residence-type">Loại đăng ký</label><select id="residence-type" value={draft.type} onChange={event => setDraft({ ...draft, type: event.target.value as Residence['type'] })}>{Object.entries(types).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</select></div>
      {([['startDate', 'Ngày bắt đầu'], ['endDate', 'Ngày kết thúc (không bắt buộc)']] as const).map(([key, label]) => <div className="field" key={key}><label htmlFor={`residence-${key}`}>{label}</label><input id={`residence-${key}`} type="date" value={draft[key]} aria-invalid={!!fields[key]} aria-describedby={`residence-${key}-error`} onChange={event => setDraft({ ...draft, [key]: event.target.value })} /><p className="field-error" id={`residence-${key}-error`}>{fields[key]}</p></div>)}
      <div className="field"><label htmlFor="residence-note">Ghi chú</label><textarea id="residence-note" maxLength={500} value={draft.note} onChange={event => setDraft({ ...draft, note: event.target.value })} /></div>
      {Object.entries(fields).filter(([key]) => !['startDate', 'endDate'].includes(key)).map(([key, value]) => <p className="field-error" role="alert" key={key}>{value}</p>)}
      <button className="primary" disabled={busy || !residentId}>Đăng ký cư trú</button>
    </form></section></div>
  </section>
}
