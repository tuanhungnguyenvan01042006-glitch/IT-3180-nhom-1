import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { ApiError } from '../api'
import ResidentSelector from '../households/ResidentSelector'
import ActionDialog from '../fees/FeeActionDialog'
import { businessToday, residenceApi, validDate, validateResidence, type Residence, type ResidenceDraft, type ResidencePage as Page } from './residenceApi'
import '../households/households.css'

const statuses = { SCHEDULED: 'Sắp diễn ra', ACTIVE: 'Đang hiệu lực', ENDED: 'Đã kết thúc', CANCELLED: 'Đã hủy' }
const types = { TEMPORARY_STAY: 'Tạm trú', TEMPORARY_ABSENCE: 'Tạm vắng' }
export default function ResidencePage() {
  const [householdId, setHouseholdId] = useState('')
  const [householdLabel, setHouseholdLabel] = useState('')
  const [residentId, setResidentId] = useState('')
  const [residentName, setResidentName] = useState('')
  const [registrationHouseholdId, setRegistrationHouseholdId] = useState('')
  const [registrationResidentId, setRegistrationResidentId] = useState('')
  const [guest, setGuest] = useState({ fullName: '', dateOfBirth: '', identityNumber: '' })
  const [type, setType] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState<Page | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
  const [filterOpen, setFilterOpen] = useState(false)
  const [registrationOpen, setRegistrationOpen] = useState(false)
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
    try {
      const result = await residenceApi.list(page, { householdId, residentId, type, status }, signal)
      if (!signal?.aborted && current === sequence.current) {
        if (page > 0 && result.items.length === 0) setPage(Math.max(0, result.totalPages - 1))
        else setData(result)
      }
    }
    catch (cause) { if (!signal?.aborted && current === sequence.current) setError(cause instanceof Error ? cause.message : 'Không tải được hồ sơ.') }
    finally { if (!signal?.aborted && current === sequence.current) setLoading(false) }
  }, [page, householdId, residentId, type, status])
  useEffect(() => { const controller = new AbortController(); void Promise.resolve().then(() => load(controller.signal)); return () => controller.abort() }, [load])
  async function submit(event: FormEvent, operation: () => Promise<unknown>, success: string) {
    event.preventDefault()
    if (submitting.current) return
    submitting.current = true; setBusy(true); setError(''); setNotice('')
    try { await operation(); setNotice(success); setAction(null); setRegistrationOpen(false); await load() }
    catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Không lưu được hồ sơ.')
      if (cause instanceof ApiError) setFields(Object.fromEntries(cause.fields.map(field => [field.field, field.message])))
    } finally { submitting.current = false; setBusy(false) }
  }
  function register(event: FormEvent) {
    event.preventDefault()
    const input = { ...draft, residentId: registrationResidentId }
    const errors = validateResidence(input)
    if (draft.type === 'TEMPORARY_STAY') {
      delete errors.residentId
      if (!registrationHouseholdId) errors.householdId = 'Chọn hộ tiếp nhận.'
      if (!guest.fullName.trim() || guest.fullName.trim().length > 120) errors.fullName = 'Nhập họ tên, tối đa 120 ký tự.'
      if (!validDate(guest.dateOfBirth) || guest.dateOfBirth > businessToday()) errors.dateOfBirth = 'Ngày sinh không hợp lệ.'
      if (!/^\d{12}$/.test(guest.identityNumber.trim())) errors.identityNumber = 'CCCD phải gồm 12 chữ số.'
      if (!draft.endDate) errors.endDate = 'Chọn ngày kết thúc tạm trú.'
    }
    setFields(errors)
    if (!Object.keys(errors).length) {
      if (draft.type === 'TEMPORARY_STAY') void submit(event, async () => {
        await residenceApi.createGuest({ householdId: registrationHouseholdId, ...guest, startDate: draft.startDate, endDate: draft.endDate, note: draft.note })
        setGuest({ fullName: '', dateOfBirth: '', identityNumber: '' })
        setDraft({ residentId: '', type: 'TEMPORARY_STAY', startDate: businessToday(), endDate: '', note: '' })
      }, 'Đã đăng ký hồ sơ tạm trú.')
      else void submit(event, () => residenceApi.create(input), 'Đã đăng ký hồ sơ cư trú.')
    }
  }
  return <section className="households" aria-labelledby="residence-title">
    <h1 id="residence-title">Tạm trú, tạm vắng</h1>
    {notice && <p className="success" role="status">{notice}</p>}
    {error && !registrationOpen && !action && <div className="alert" role="alert">{error} <button onClick={() => void load()} disabled={busy}>Tải lại hồ sơ</button></div>}
    <div className="residence-toolbar">
    <button type="button" className="household-search-button residence-filter-button" aria-haspopup="dialog" aria-expanded={filterOpen} onClick={() => setFilterOpen(true)}>
      <svg aria-hidden="true" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round"><circle cx="10.5" cy="10.5" r="6.5"/><path d="m16 16 4 4"/></svg>
      Bộ lọc cư trú
    </button>
    <button type="button" className="primary" aria-haspopup="dialog" aria-expanded={registrationOpen} onClick={() => { setError(''); setFields({}); setRegistrationOpen(true) }}>Đăng ký cư trú</button>
    </div>
    {(householdId || residentId || type || status) && <div className="residence-active-filters" aria-label="Bộ lọc đang áp dụng"><span>Đang lọc:</span>
      {householdId && <button type="button" aria-label={`Bỏ lọc ${householdLabel || `hộ ${householdId}`}`} onClick={() => { setHouseholdId(''); setHouseholdLabel(''); setResidentId(''); setResidentName(''); setPage(0); setAction(null) }}>{householdLabel || `Hộ #${householdId}`} <span aria-hidden="true">×</span></button>}
      {residentId && <button type="button" aria-label="Bỏ lọc nhân khẩu" onClick={() => { setResidentId(''); setResidentName(''); setPage(0); setAction(null) }}>{residentName || `Nhân khẩu #${residentId}`} <span aria-hidden="true">×</span></button>}
      {type && <button type="button" aria-label={`Bỏ lọc loại ${types[type as keyof typeof types]}`} onClick={() => { setType(''); setPage(0) }}>{types[type as keyof typeof types]} <span aria-hidden="true">×</span></button>}
      {status && <button type="button" aria-label={`Bỏ lọc trạng thái ${statuses[status as keyof typeof statuses]}`} onClick={() => { setStatus(''); setPage(0) }}>{statuses[status as keyof typeof statuses]} <span aria-hidden="true">×</span></button>}
    </div>}
    {filterOpen && <ActionDialog title="Bộ lọc cư trú" busy={busy} onClose={() => setFilterOpen(false)}><ResidentSelector showResident={false} householdId={householdId} residentId={residentId} disabled={busy} onHousehold={(id, household) => { setHouseholdId(id); setHouseholdLabel(household ? `Căn ${household.apartmentCode ?? household.apartmentId} · ${household.code}` : ''); setResidentId(''); setResidentName(''); setPage(0); setAction(null) }} onResident={(id, resident) => { setResidentId(id); setResidentName(resident?.fullName ?? ''); setPage(0); setAction(null) }} />
      <div className="field"><label htmlFor="residence-type-filter">Lọc loại hồ sơ</label><select id="residence-type-filter" value={type} disabled={busy} onChange={event => { setType(event.target.value); setPage(0) }}><option value="">Tất cả</option>{Object.entries(types).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</select></div>
      <div className="field"><label htmlFor="residence-status-filter">Lọc trạng thái</label><select id="residence-status-filter" value={status} disabled={busy} onChange={event => { setStatus(event.target.value); setPage(0) }}><option value="">Tất cả</option>{Object.entries(statuses).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</select></div>
      <button disabled={busy} onClick={() => { setHouseholdId(''); setHouseholdLabel(''); setResidentId(''); setResidentName(''); setType(''); setStatus(''); setPage(0); setAction(null) }}>Xóa bộ lọc cư trú</button>
      <button type="button" className="primary" onClick={() => setFilterOpen(false)}>Xong</button>
    </ActionDialog>}
    <section className="household-card residence-list" aria-label="Danh sách cư trú" aria-busy={loading}>
      <h2>Hồ sơ tạm trú, tạm vắng · {data?.totalElements ?? 0}</h2>
      {loading ? <p role="status">Đang tải hồ sơ…</p> : <>{data?.items.length === 0 ? <p className="empty">Không có hồ sơ phù hợp.</p> : <ul className="member-list">{data?.items.map(record => <li key={record.id}>
        <div><strong>{types[record.type]} · {record.residentName || `Nhân khẩu ${record.residentId}`}</strong><p>{record.apartmentNumber ? `Căn ${record.apartmentNumber}` : 'Chưa có thông tin căn hộ'} · {record.householdCode || `Hộ #${record.householdId}`}</p><p>{record.startDate} → {record.endDate ?? 'Chưa xác định'} · {statuses[record.status]}</p>
          {record.note && <p>{record.note}</p>}{record.cancelReason && <p>Lý do hủy: {record.cancelReason}</p>}</div>
        {['ACTIVE', 'SCHEDULED'].includes(record.status) && <div className="residence-record-actions">
          {record.status === 'ACTIVE' && <button type="button" disabled={busy} onClick={() => { setError(''); setAction({ record, type: 'end' }); setEndDate(businessToday()); setFields({}) }}>Kết thúc #{record.id}</button>}
          <button type="button" disabled={busy} onClick={() => { setError(''); setAction({ record, type: 'cancel' }); setReason(''); setFields({}) }}>Hủy #{record.id}</button>
        </div>}
      </li>)}</ul>}
      <nav className="pagination" aria-label="Phân trang cư trú"><button disabled={busy || page === 0} onClick={() => setPage(page - 1)}>Trang trước</button><span>{page + 1} / {Math.max(1, data?.totalPages ?? 1)}</span><button disabled={busy || !data || page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>Trang sau</button></nav></>}
    </section>
    {action && <ActionDialog title={`${action.type === 'end' ? 'Kết thúc hồ sơ' : 'Hủy hồ sơ'} #${action.record.id}`} busy={busy} onClose={() => { setAction(null); setError(''); setFields({}) }}>
      <form onSubmit={event => {
        if (action.type === 'cancel' && !reason.trim()) { event.preventDefault(); setFields({ reason: 'Vui lòng nhập lý do hủy.' }); return }
        void submit(event, () => action.type === 'end' ? residenceApi.end(action.record, endDate) : residenceApi.cancel(action.record, reason), 'Đã cập nhật hồ sơ cư trú.')
      }}>
        <p><strong>{types[action.record.type]} · {action.record.residentName || `Nhân khẩu ${action.record.residentId}`}</strong></p>
        {error && <p className="alert" role="alert">{error}</p>}
        {action.type === 'end' ? <div className="field"><label htmlFor="residence-end">Ngày kết thúc</label><input id="residence-end" required type="date" min={action.record.startDate} max={action.record.endDate ?? undefined} value={endDate} disabled={busy} onChange={event => setEndDate(event.target.value)} /><p className="field-help">Hồ sơ còn hiệu lực hết ngày kết thúc{action.record.endDate ? ' và không thể kéo dài quá thời hạn đã đăng ký' : ''}.</p>{fields.endDate && <p className="field-error" role="alert">{fields.endDate}</p>}</div> : <div className="field"><label htmlFor="residence-reason">Lý do hủy</label><textarea id="residence-reason" required maxLength={500} value={reason} disabled={busy} aria-invalid={!!fields.reason} onChange={event => { setReason(event.target.value); setFields({}) }} />{fields.reason && <p className="field-error" role="alert">{fields.reason}</p>}</div>}
        <div className="form-actions"><button type="button" data-cancel disabled={busy} onClick={() => { setAction(null); setError(''); setFields({}) }}>Đóng</button><button className="primary" disabled={busy}>{busy ? 'Đang xử lý…' : 'Xác nhận hồ sơ'}</button></div>
      </form>
    </ActionDialog>}
    {registrationOpen && <ActionDialog title="Đăng ký cư trú" busy={busy} onClose={() => { setRegistrationOpen(false); setError('') }}><form className="residence-form" onSubmit={register} noValidate>
      {error && <p className="alert residence-form-wide" role="alert">{error}</p>}
      <div className="field"><label htmlFor="residence-type">Loại đăng ký</label><select id="residence-type" value={draft.type} disabled={busy} onChange={event => { setDraft({ ...draft, type: event.target.value as Residence['type'] }); setFields({}) }}>{Object.entries(types).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</select></div>
      <ResidentSelector idPrefix="registration" activeHouseholdsOnly showResident={draft.type === 'TEMPORARY_ABSENCE'} householdId={registrationHouseholdId} residentId={registrationResidentId} disabled={busy} onHousehold={id => { setRegistrationHouseholdId(id); setRegistrationResidentId('') }} onResident={id => setRegistrationResidentId(id)} />
      {draft.type === 'TEMPORARY_STAY' && <>
        {([['fullName', 'Họ và tên', 'text'], ['dateOfBirth', 'Ngày sinh', 'date'], ['identityNumber', 'CCCD', 'text']] as const).map(([key, label, inputType]) => <div className="field" key={key}><label htmlFor={`guest-${key}`}>{label}</label><input id={`guest-${key}`} type={inputType} value={guest[key]} maxLength={key === 'identityNumber' ? 12 : undefined} disabled={busy} aria-invalid={!!fields[key]} aria-describedby={`guest-${key}-error`} onChange={event => setGuest({ ...guest, [key]: event.target.value })} /><p className="field-error" id={`guest-${key}-error`}>{fields[key]}</p></div>)}
      </>}
      {([['startDate', 'Ngày bắt đầu'], ['endDate', draft.type === 'TEMPORARY_STAY' ? 'Ngày kết thúc' : 'Ngày kết thúc (không bắt buộc)']] as const).map(([key, label]) => <div className="field" key={key}><label htmlFor={`residence-${key}`}>{label}</label><input id={`residence-${key}`} type="date" value={draft[key]} aria-invalid={!!fields[key]} aria-describedby={`residence-${key}-error`} onChange={event => setDraft({ ...draft, [key]: event.target.value })} /><p className="field-error" id={`residence-${key}-error`}>{fields[key]}</p></div>)}
      <div className="field"><label htmlFor="residence-note">Ghi chú</label><textarea id="residence-note" maxLength={500} value={draft.note} onChange={event => setDraft({ ...draft, note: event.target.value })} /></div>
      {Object.entries(fields).filter(([key]) => !['startDate', 'endDate', 'fullName', 'dateOfBirth', 'identityNumber'].includes(key)).map(([key, value]) => <p className="field-error" role="alert" key={key}>{value}</p>)}
      <div className="form-actions residence-form-wide"><button type="button" disabled={busy} onClick={() => { setRegistrationOpen(false); setError('') }}>Đóng</button><button className="primary" disabled={busy || !registrationHouseholdId || (draft.type === 'TEMPORARY_ABSENCE' && !registrationResidentId)}>Đăng ký cư trú</button></div>
    </form></ActionDialog>}
  </section>
}
