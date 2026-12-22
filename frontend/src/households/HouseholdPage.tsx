import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { ApiError } from '../api'
import type { Apartment } from '../apartments/apartmentApi'
import {
  householdApi, validateHouseholdDraft, validateResidentDraft,
  type Household, type HouseholdDraft, type HouseholdPage as Page,
  type Resident, type ResidentDraft,
} from './householdApi'
import './households.css'
import ResidentPanel, { type ResidentStep } from './ResidentPanel'
import HouseholdWorkspace from './HouseholdWorkspace'
import ActionDialog from '../fees/FeeActionDialog'
import { memberRelationships, relationshipLabels } from './relationshipLabels'
import { changeApi, expectedVersions, PendingChange } from '../changes/changeApi'

const emptyHousehold: HouseholdDraft = { apartmentId: '', note: '' }
const emptyResident: ResidentDraft = {
  fullName: '', dateOfBirth: '', gender: 'UNSPECIFIED', identityNumber: '', relationship: 'OTHER',
}
function message(error: unknown) {
  return error instanceof Error ? error.message : 'Không thể thực hiện yêu cầu.'
}
function apiFields(error: unknown) {
  return error instanceof ApiError ? Object.fromEntries(error.fields.map(field => [field.field, field.message])) : {}
}
function today() {
  const date = new Date()
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

export default function HouseholdPage() {
  const [data, setData] = useState<Page | null>(null)
  const [apartments, setApartments] = useState<Apartment[]>([])
  const [page, setPage] = useState(0)
  const [filters, setFilters] = useState({ code: '', headName: '', apartmentCode: '', status: '' })
  const [filterDraft, setFilterDraft] = useState(filters)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [household, setHousehold] = useState<Household | null>(null)
  const [members, setMembers] = useState<Resident[]>([])
  const [detailLoading, setDetailLoading] = useState(false)
  const [detailError, setDetailError] = useState('')
  const [createOpen, setCreateOpen] = useState(false)
  const [searchOpen, setSearchOpen] = useState(false)
  const [memberStep, setMemberStep] = useState<ResidentStep>(null)
  const [memberBusy, setMemberBusy] = useState(false)
  const [residentOpen, setResidentOpen] = useState(false)
  const [closeOpen, setCloseOpen] = useState(false)
  const [headChangeOpen, setHeadChangeOpen] = useState(false)
  const [newHead, setNewHead] = useState('')
  const [headReason, setHeadReason] = useState('')
  const [headIdentity, setHeadIdentity] = useState('')
  const [headRelations, setHeadRelations] = useState<Record<string, string>>({})
  const pendingHead = useRef(new PendingChange())
  const [closeReason, setCloseReason] = useState('')
  const [startMonth, setStartMonth] = useState(today().slice(0, 7))
  const [endMonth, setEndMonth] = useState(today().slice(0, 7))
  const pendingClose = useRef(new PendingChange())
  const [householdDraft, setHouseholdDraft] = useState<HouseholdDraft>(emptyHousehold)
  const [residentDraft, setResidentDraft] = useState<ResidentDraft>(emptyResident)
  const [headDraft, setHeadDraft] = useState<ResidentDraft>(emptyResident)
  const [selectedHead, setSelectedHead] = useState('')
  const [startedOn, setStartedOn] = useState(today())
  const [fields, setFields] = useState<Record<string, string>>({})
  const [formError, setFormError] = useState('')
  const [busy, setBusy] = useState(false)
  const loadSequence = useRef(0)
  const detailSequence = useRef(0)
  const submitting = useRef(false)

  const load = useCallback(async (signal?: AbortSignal) => {
    if (signal?.aborted) return
    const sequence = ++loadSequence.current
    setLoading(true); setError('')
    try {
      const [result, apartmentResult] = await Promise.all([
        householdApi.list(page, signal, filters), householdApi.apartments(signal),
      ])
      if (sequence === loadSequence.current && !signal?.aborted) {
        setData(result)
        setApartments(apartmentResult.items.filter(value => value.status !== 'MAINTENANCE'))
      }
    } catch (cause) {
      if (sequence === loadSequence.current && !signal?.aborted) setError(message(cause))
    } finally {
      if (sequence === loadSequence.current && !signal?.aborted) setLoading(false)
    }
  }, [page, filters])

  const loadDetail = useCallback(async (id: string, signal?: AbortSignal) => {
    const sequence = ++detailSequence.current
    setDetailLoading(true); setDetailError('')
    try {
      const [result, residents] = await Promise.all([
        householdApi.get(id, signal), householdApi.residents(id, signal),
      ])
      if (sequence === detailSequence.current && !signal?.aborted) {
        setHousehold(result)
        setMembers(residents.items)
        setHouseholdDraft({ apartmentId: result.apartmentId, note: result.note ?? '' })
        if (result.headResidentId) setSelectedHead(result.headResidentId)
      }
    } catch (cause) {
      if (sequence === detailSequence.current && !signal?.aborted) setDetailError(message(cause))
    } finally {
      if (sequence === detailSequence.current && !signal?.aborted) setDetailLoading(false)
    }
  }, [])

  useEffect(() => {
    const controller = new AbortController()
    void Promise.resolve().then(() => load(controller.signal))
    return () => controller.abort()
  }, [load])
  useEffect(() => {
    if (!selectedId) return
    const controller = new AbortController()
    void Promise.resolve().then(() => loadDetail(selectedId, controller.signal))
    return () => controller.abort()
  }, [loadDetail, selectedId])

  async function refresh() {
    await load()
    if (selectedId) await loadDetail(selectedId)
  }
  async function createHousehold(event: FormEvent) {
    event.preventDefault()
    if (submitting.current) return
    const nextFields = { ...validateHouseholdDraft(householdDraft), ...validateResidentDraft(headDraft) }
    if (!headDraft.identityNumber.trim()) nextFields.identityNumber = 'CCCD của chủ hộ là bắt buộc và gồm 12 chữ số.'
    setFields(nextFields); setFormError('')
    if (Object.keys(nextFields).length) return
    submitting.current = true; setBusy(true)
    try {
      const created = await householdApi.create(householdDraft, headDraft, startMonth)
      setCreateOpen(false); setHouseholdDraft(emptyHousehold); setHeadDraft(emptyResident); setHousehold(null); setSelectedId(created.id)
      setPage(0); setNotice('Đã thêm hộ gia đình và chủ hộ.')
      await load()
    } catch (cause) {
      const details = cause instanceof ApiError ? cause.fields.map(field => field.message).filter(Boolean) : []
      setFormError(details.length ? [...new Set(details)].join(' ') : message(cause))
      setFields(apiFields(cause))
    }
    finally { submitting.current = false; setBusy(false) }
  }
  async function updateHousehold(event: FormEvent) {
    event.preventDefault()
    if (!household || submitting.current) return
    if (!householdDraft.apartmentId) { setFields({ apartmentId: 'Chọn căn hộ đang sử dụng.' }); return }
    submitting.current = true; setBusy(true); setFormError('')
    setFields({})
    try {
      const updated = await householdApi.update(household, householdDraft.apartmentId, householdDraft.note)
      setHousehold(updated); setNotice('Đã cập nhật hộ nháp.')
      await load()
    } catch (cause) {
      setFormError(message(cause)); setFields(apiFields(cause))
      if (cause instanceof ApiError && cause.status === 409) setDetailError('Dữ liệu đã đổi. Tải lại hộ trước khi tiếp tục.')
    } finally { submitting.current = false; setBusy(false) }
  }
  async function addResident(event: FormEvent) {
    event.preventDefault()
    if (!household || submitting.current) return
    const nextFields = validateResidentDraft(residentDraft)
    setFields(nextFields); setFormError('')
    if (Object.keys(nextFields).length) return
    submitting.current = true; setBusy(true)
    try {
      const created = await householdApi.createResident(household.id, residentDraft)
      setResidentDraft(emptyResident); setResidentOpen(false); setSelectedHead(created.id)
      setNotice('Đã thêm nhân khẩu ban đầu.')
      await loadDetail(household.id)
    } catch (cause) { setFormError(message(cause)); setFields(apiFields(cause)) }
    finally { submitting.current = false; setBusy(false) }
  }
  async function activate() {
    if (!household || submitting.current) return
    if (!selectedHead) { setFormError('Chọn một nhân khẩu ACTIVE trong chính hộ này làm chủ hộ.'); return }
    if (!startedOn) { setFields({ startedOn: 'Nhập ngày bắt đầu.' }); return }
    submitting.current = true; setBusy(true); setFormError('')
    setFields({})
    try {
      const activated = await householdApi.activate(household, selectedHead, startedOn)
      setHousehold(activated); setNotice('Đã kích hoạt hộ và gán chủ hộ.')
      await loadDetail(activated.id); await load()
    } catch (cause) {
      setFormError(message(cause)); setFields(apiFields(cause))
      if (cause instanceof ApiError && cause.status === 409) setDetailError('Trạng thái đã thay đổi. Tải lại hộ trước khi tiếp tục.')
    } finally { submitting.current = false; setBusy(false) }
  }
  async function deactivate() {
    if (!household || submitting.current) return
    submitting.current = true; setBusy(true); setFormError('')
    setFields({})
    try {
      await householdApi.deactivate(household)
      setCloseOpen(false); setSelectedId(null); setNotice('Ngưng hoạt động hộ thành công. Dữ liệu được giữ lại.')
      await load()
    } catch (cause) { setFormError(message(cause)) }
    finally { submitting.current = false; setBusy(false) }
  }
  async function closeHousehold(event: FormEvent) {
    event.preventDefault()
    if (!household || submitting.current) return
    if (!closeReason.trim()) { setFormError('Nhập lý do ngừng hoạt động hộ.'); return }
    submitting.current = true; setBusy(true); setFormError('')
    try {
      const effectiveOn = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date())
      const body = { effectiveOn, endMonth, reason: closeReason.trim(), expectedVersions: expectedVersions([household], members) }
      const signature = JSON.stringify({ id: household.id, body })
      const command = await pendingClose.current.prepare(signature, async () => ({ path: `/api/households/${household.id}/close`, body }))
      await changeApi.execute(command.path, command.body, command.key)
      pendingClose.current.clear(); setCloseOpen(false); setCloseReason('')
      setNotice('Ngưng hoạt động hộ thành công. Dữ liệu và lịch sử được giữ lại.')
      await loadDetail(household.id); await load()
    } catch (cause) { setFormError(message(cause)) }
    finally { submitting.current = false; setBusy(false) }
  }
  async function changeHead(event: FormEvent) {
    event.preventDefault()
    if (!household || submitting.current) return
    const needsIdentity = !members.find(member => member.id === newHead)?.hasIdentityNumber
    if (needsIdentity && !/^[0-9]{12}$/.test(headIdentity.trim())) {
      setFields({ identityNumber: 'CCCD của chủ hộ mới phải gồm đúng 12 chữ số.' }); return
    }
    if (!newHead || !headReason.trim() || members.some(member => member.id !== newHead && !headRelations[member.id])) {
      setFormError('Chọn chủ hộ mới, nhập lý do và chọn quan hệ của từng thành viên với chủ hộ mới.'); return
    }
    submitting.current = true; setBusy(true); setFormError('')
    const body = { newHeadResidentId: newHead, ...(needsIdentity ? { identityNumber: headIdentity.trim() } : {}), relationships: Object.fromEntries(members.filter(member => member.id !== newHead).map(member => [member.id, headRelations[member.id]])), effectiveOn: today(), reason: headReason.trim(), expectedVersions: expectedVersions([household], members) }
    try {
      const command = await pendingHead.current.prepare(JSON.stringify(body), async () => ({ path: `/api/households/${household.id}/change-head`, body }))
      await changeApi.execute(command.path, command.body, command.key)
      pendingHead.current.clear(); setHeadIdentity(''); setHeadChangeOpen(false); setNotice('Đã đổi chủ hộ.'); await refresh()
    } catch (cause) { setFormError(message(cause)); setFields(apiFields(cause)); if (cause instanceof ApiError && (cause.status === 400 || cause.status === 409)) pendingHead.current.clear() }
    finally { submitting.current = false; setBusy(false) }
  }
  function chooseHousehold(id: string) {
    setMemberStep(null); setHousehold(null); setDetailError(''); setResidentOpen(false); setSelectedId(id); setSelectedHead(''); setCreateOpen(false); setCloseOpen(false); setCloseReason(''); setNotice(''); setFormError(''); setFields({})
  }

  const stepTitle = headChangeOpen ? 'Đổi chủ hộ' : closeOpen ? 'Ngưng hoạt động hộ' : residentOpen ? 'Thêm nhân khẩu ban đầu' : memberStep?.title ?? null
  function backToHousehold() {
    if (memberStep) memberStep.back()
    else { setHeadChangeOpen(false); setCloseOpen(false); setResidentOpen(false); setFormError(''); setFields({}) }
  }
  function closeWorkspace() { if (!busy && !memberBusy) { setSelectedId(null); setHousehold(null); setMemberStep(null); setHeadChangeOpen(false); setCloseOpen(false); setResidentOpen(false) } }

  const apartmentCode = (id: string) => apartments.find(value => value.id === id)?.apartmentNumber ?? id

  return <section className="households" aria-labelledby="households-title">
    <div className="household-heading">
      <div><p className="eyebrow">DÂN CƯ · HỘ GIA ĐÌNH</p><h1 id="households-title">Quản lý hộ gia đình</h1>
        <p>Quản lý hộ gia đình, chủ hộ và nhân khẩu theo căn hộ.</p></div>
      <div className="household-heading-actions">
        <button type="button" className="household-search-button" aria-expanded={searchOpen} aria-haspopup="dialog" onClick={() => { setFilterDraft({ ...filters }); setSearchOpen(true) }}>
          <svg aria-hidden="true" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round"><circle cx="10.5" cy="10.5" r="6.5"/><path d="m16 16 4 4"/></svg>
          Tra cứu hộ gia đình
        </button>
      <button className="primary" onClick={() => { setCreateOpen(true); setSearchOpen(false); setSelectedId(null); setFormError(''); setFields({}) }}
        disabled={loading || !!error || busy}>Thêm hộ gia đình</button>
      </div>
    </div>
    {notice && !selectedId && <div className="success household-toast" role="status"><span>{notice}</span><button type="button" aria-label="Ẩn thông báo" onClick={() => setNotice('')}>×</button></div>}
    {searchOpen && <ActionDialog title="Tra cứu hộ gia đình" busy={busy} onClose={() => setSearchOpen(false)}>
    <form id="household-search" onSubmit={event => { event.preventDefault(); setPage(0); setFilters({ ...filterDraft }); setSearchOpen(false) }}>
      {([['code', 'Mã hộ'], ['headName', 'Tên chủ hộ'], ['apartmentCode', 'Số căn hộ']] as const).map(([key, label]) =>
        <div className="field" key={key}><label htmlFor={`search-${key}`}>{label}</label><input id={`search-${key}`} maxLength={120}
          value={filterDraft[key]} onChange={event => setFilterDraft({ ...filterDraft, [key]: event.target.value })} /></div>)}
      <div className="field"><label htmlFor="search-status">Trạng thái hộ</label><select id="search-status" value={filterDraft.status}
        onChange={event => setFilterDraft({ ...filterDraft, status: event.target.value })}><option value="">Tất cả</option>
        <option value="DRAFT">Bản nháp</option><option value="ACTIVE">Đang hoạt động</option><option value="INACTIVE">Ngừng sử dụng</option></select></div>
      <div className="form-actions"><button className="primary" disabled={busy}>Tìm kiếm</button><button type="button" disabled={busy} onClick={() => {
        const empty = { code: '', headName: '', apartmentCode: '', status: '' }; setFilterDraft(empty); setFilters(empty); setPage(0)
      }}>Xóa bộ lọc</button></div>
    </form></ActionDialog>}
    {error && <div className="alert" role="alert"><p>{error}</p><button onClick={() => void load()}>Thử lại</button></div>}
    <div className="household-grid">
      <section className="household-card" aria-label="Danh sách hộ gia đình" aria-busy={loading}>
        <div className="card-heading"><h2>Danh sách hộ</h2><span>{data?.totalElements ?? 0} hộ</span></div>
        {loading ? <p role="status">Đang tải danh sách…</p> : !error && data?.items.length === 0 ? <p className="empty">Chưa có hộ gia đình.</p> : !error && <>
          <div className="table-scroll"><table><thead><tr><th scope="col">Mã hộ</th><th scope="col">Căn hộ</th><th scope="col">Trạng thái</th><th scope="col">Chủ hộ</th><th scope="col">Thao tác</th></tr></thead>
            <tbody>{data?.items.map(value => <tr key={value.id}>
              <th scope="row">{value.code}</th><td>{value.apartmentCode ?? apartmentCode(value.apartmentId)}</td>
              <td><span className={`badge ${value.status.toLowerCase()}`}>{value.status === 'ACTIVE' ? 'Đang hoạt động' : value.status === 'DRAFT' ? 'Bản nháp' : 'Ngừng sử dụng'}</span></td>
              <td>{value.headName ?? (value.headResidentId ? 'Đã gán' : 'Chưa gán')}</td>
              <td><button onClick={() => chooseHousehold(value.id)} disabled={busy}>Quản lý</button></td>
            </tr>)}</tbody></table></div>
          <nav className="pagination" aria-label="Phân trang hộ"><button onClick={() => setPage(page - 1)} disabled={page === 0 || busy}>Trang trước</button>
            <span>Trang {page + 1} / {Math.max(1, data?.totalPages ?? 1)}</span>
            <button onClick={() => setPage(page + 1)} disabled={!data || page + 1 >= data.totalPages || busy}>Trang sau</button></nav>
        </>}
      </section>

      {createOpen && <ActionDialog title="Thêm hộ gia đình" busy={busy} onClose={() => setCreateOpen(false)}>
        <form onSubmit={createHousehold} noValidate>
          {formError && <p className="alert" role="alert">{formError}</p>}
          <div className="field"><label htmlFor="start-month">Tháng chuyển đến</label><input id="start-month" type="month" required value={startMonth} max={today().slice(0, 7)} onChange={event => setStartMonth(event.target.value)} /></div>
          <div className="field"><label htmlFor="household-apartment">Căn hộ đang sử dụng</label><select id="household-apartment" value={householdDraft.apartmentId}
            aria-invalid={!!fields.apartmentId} aria-describedby={fields.apartmentId ? 'household-apartment-error' : undefined}
            onChange={event => setHouseholdDraft({ ...householdDraft, apartmentId: event.target.value })}>
            <option value="">Chọn căn hộ</option>{apartments.map(value => <option key={value.id} value={value.id}>{value.apartmentNumber ?? 'Chưa cập nhật'}</option>)}</select>
            {fields.apartmentId && <p className="field-error" id="household-apartment-error">{fields.apartmentId}</p>}</div>
          <div className="field"><label htmlFor="household-note">Ghi chú (không bắt buộc)</label><textarea id="household-note" maxLength={500}
            value={householdDraft.note} aria-invalid={!!fields.note}
            onChange={event => setHouseholdDraft({ ...householdDraft, note: event.target.value })} />
            {fields.note && <p className="field-error">{fields.note}</p>}</div>
          <h3>Thông tin chủ hộ (bắt buộc)</h3>
          <div className="field"><label htmlFor="head-name">Họ và tên</label><input id="head-name" value={headDraft.fullName} aria-invalid={!!fields.fullName} onChange={event => setHeadDraft({ ...headDraft, fullName: event.target.value })} />{fields.fullName && <p className="field-error">{fields.fullName}</p>}</div>
          <div className="field"><label htmlFor="head-dob">Ngày sinh</label><input id="head-dob" type="date" max={today()} value={headDraft.dateOfBirth} aria-invalid={!!fields.dateOfBirth} onChange={event => setHeadDraft({ ...headDraft, dateOfBirth: event.target.value })} />{fields.dateOfBirth && <p className="field-error">{fields.dateOfBirth}</p>}</div>
          <div className="field"><label htmlFor="head-gender">Giới tính</label><select id="head-gender" value={headDraft.gender} onChange={event => setHeadDraft({ ...headDraft, gender: event.target.value as ResidentDraft['gender'] })}><option value="UNSPECIFIED">Chưa xác định</option><option value="FEMALE">Nữ</option><option value="MALE">Nam</option><option value="OTHER">Khác</option></select></div>
          <div className="field"><label htmlFor="head-identity">CCCD chủ hộ (bắt buộc)</label><input id="head-identity" inputMode="numeric" maxLength={12} required value={headDraft.identityNumber} aria-invalid={!!fields.identityNumber} onChange={event => setHeadDraft({ ...headDraft, identityNumber: event.target.value })} />{fields.identityNumber && <p className="field-error">{fields.identityNumber}</p>}</div>
          <p className="field-help">Các nhân khẩu khác có thể thêm sau tại mục Quản lý.</p>
          <div className="form-actions"><button className="primary" disabled={busy}>{busy ? 'Đang lưu…' : 'Thêm hộ'}</button></div>
        </form>
      </ActionDialog>}

      {selectedId && <HouseholdWorkspace title={household ? `Hộ ${household.code} · Căn ${apartmentCode(household.apartmentId)}` : 'Thông tin hộ gia đình'} step={stepTitle} busy={busy || memberBusy} onBack={backToHousehold} onClose={closeWorkspace}>
        {notice && !stepTitle && <p className="success" role="status">{notice}</p>}
        {detailError && household && <p className="alert" role="alert">{detailError}</p>}
        {detailLoading && !household ? <p role="status">Đang tải thông tin hộ…</p> : detailError && !household ? <div className="alert" role="alert"><p>{detailError}</p>
          <button onClick={() => void loadDetail(selectedId)}>Tải lại</button></div> : household && <>
          {headChangeOpen && <section data-workspace-step><form onSubmit={changeHead}>
            <div className="field"><label htmlFor="new-head">Chủ hộ mới</label><select id="new-head" value={newHead} required disabled={busy} onChange={event => { setNewHead(event.target.value); setHeadIdentity(''); setFields({}); setHeadRelations({}) }}><option value="">Chọn thành viên</option>{members.filter(member => member.id !== household.headResidentId).map(member => <option key={member.id} value={member.id}>{member.fullName}</option>)}</select></div>
            {newHead && (members.find(member => member.id === newHead)?.hasIdentityNumber ? <p className="field-help">Thành viên đã khai báo CCCD. Hệ thống sử dụng thông tin đã lưu.</p> : <div className="field"><label htmlFor="new-head-identity">CCCD của chủ hộ mới (bắt buộc)</label><input id="new-head-identity" value={headIdentity} required inputMode="numeric" pattern="[0-9]{12}" maxLength={12} disabled={busy} aria-invalid={!!fields.identityNumber} aria-describedby="new-head-identity-help" onChange={event => { setHeadIdentity(event.target.value); setFields({}) }} /><p id="new-head-identity-help" className={fields.identityNumber ? 'field-error' : 'field-help'}>{fields.identityNumber ?? 'Nhập đúng 12 chữ số. CCCD được lưu cùng thao tác đổi chủ hộ.'}</p></div>)}
            {newHead && members.filter(member => member.id !== newHead).map(member => <div className="field" key={member.id}><label htmlFor={`head-relation-${member.id}`}>Quan hệ của {member.fullName} với chủ hộ mới</label><select id={`head-relation-${member.id}`} required value={headRelations[member.id] ?? ''} onChange={event => setHeadRelations({ ...headRelations, [member.id]: event.target.value })}><option value="">Chọn quan hệ</option>{memberRelationships.map(relation => <option key={relation} value={relation}>{relationshipLabels[relation]}</option>)}</select></div>)}
            <div className="field"><label htmlFor="head-reason">Lý do đổi chủ hộ</label><textarea id="head-reason" required maxLength={500} value={headReason} onChange={event => setHeadReason(event.target.value)} /></div>
            {formError && <p className="alert" role="alert">{formError}</p>}
            <div className="form-actions"><button type="button" data-cancel disabled={busy} onClick={backToHousehold}>Hủy</button><button className="primary" disabled={busy}>{busy ? 'Đang lưu…' : 'Xác nhận đổi chủ hộ'}</button></div>
          </form></section>}
          {closeOpen && <section data-workspace-step>
            <form onSubmit={household.status === 'DRAFT' ? event => { event.preventDefault(); void deactivate() } : closeHousehold}>
              {household.status === 'ACTIVE' && <div className="field"><label htmlFor="end-month">Tháng chuyển đi</label><input id="end-month" type="month" required value={endMonth} max={today().slice(0, 7)} onChange={event => setEndMonth(event.target.value)} /><p className="field-help">Hộ không được tính là cư trú từ tháng này.</p></div>}
              <p className="household-confirm-warning">{household.status === 'ACTIVE' ? 'Toàn bộ nhân khẩu đang cư trú trong hộ sẽ chuyển sang trạng thái ngừng hoạt động.' : 'Hộ nháp này sẽ ngừng sử dụng.'} Dữ liệu và lịch sử được giữ lại.</p>
              {household.status === 'ACTIVE' && <div className="field"><label htmlFor="close-reason">Lý do ngưng hoạt động</label><textarea id="close-reason" required maxLength={500} value={closeReason} disabled={busy} onChange={event => setCloseReason(event.target.value)} /></div>}
              {formError && <p className="alert" role="alert">{formError}</p>}
              <div className="form-actions"><button type="button" data-cancel disabled={busy} onClick={() => { setCloseOpen(false); setFormError('') }}>Hủy</button><button type="submit" className="household-danger-button" disabled={busy}>{busy ? 'Đang xử lý…' : 'Xác nhận'}</button></div>
            </form>
          </section>}
          {formError && !headChangeOpen && !closeOpen && !residentOpen && !memberStep && <p className="alert" role="alert">{formError}</p>}
          {household.status === 'DRAFT' && residentOpen && <section data-workspace-step><form onSubmit={addResident} noValidate>
              {formError && <p className="alert" role="alert">{formError}</p>}

              <div className="field"><label htmlFor="resident-name">Họ tên</label><input id="resident-name" value={residentDraft.fullName}
                aria-invalid={!!fields.fullName} onChange={event => setResidentDraft({ ...residentDraft, fullName: event.target.value })} />
                {fields.fullName && <p className="field-error">{fields.fullName}</p>}</div>
              <div className="field"><label htmlFor="resident-dob">Ngày sinh</label><input id="resident-dob" type="date" max={today()} value={residentDraft.dateOfBirth}
                aria-invalid={!!fields.dateOfBirth} onChange={event => setResidentDraft({ ...residentDraft, dateOfBirth: event.target.value })} />
                {fields.dateOfBirth && <p className="field-error">{fields.dateOfBirth}</p>}</div>
              <div className="field"><label htmlFor="resident-gender">Giới tính</label><select id="resident-gender" value={residentDraft.gender}
                onChange={event => setResidentDraft({ ...residentDraft, gender: event.target.value as ResidentDraft['gender'] })}>
                <option value="UNSPECIFIED">Chưa xác định</option><option value="FEMALE">Nữ</option><option value="MALE">Nam</option><option value="OTHER">Khác</option></select></div>
              <div className="field"><label htmlFor="resident-relationship">Quan hệ</label><select id="resident-relationship" value={residentDraft.relationship}
                onChange={event => setResidentDraft({ ...residentDraft, relationship: event.target.value as ResidentDraft['relationship'] })}>
                {memberRelationships.map(value => <option key={value} value={value}>{relationshipLabels[value]}</option>)}</select></div>
              <div className="field"><label htmlFor="resident-identity">CCCD (không bắt buộc)</label><input id="resident-identity" inputMode="numeric" maxLength={12}
                value={residentDraft.identityNumber} aria-invalid={!!fields.identityNumber}
                onChange={event => setResidentDraft({ ...residentDraft, identityNumber: event.target.value })} />
                {fields.identityNumber && <p className="field-error">{fields.identityNumber}</p>}</div>
              <button className="primary" disabled={busy}>{busy ? 'Đang lưu…' : 'Thêm nhân khẩu'}</button>
            </form></section>}
          {household.status === 'DRAFT' && <div hidden={!!stepTitle}>
            <form onSubmit={updateHousehold} className="household-edit" noValidate>
              <h3>Thông tin hộ nháp</h3>
              <div className="field"><label htmlFor="edit-apartment">Căn hộ</label><select id="edit-apartment" value={householdDraft.apartmentId || household.apartmentId}
                aria-invalid={!!fields.apartmentId} onChange={event => setHouseholdDraft({ ...householdDraft, apartmentId: event.target.value, note: householdDraft.note || household.note || '' })}>
                {apartments.map(value => <option key={value.id} value={value.id}>{value.apartmentNumber ?? 'Chưa cập nhật'}</option>)}</select></div>
              <div className="field"><label htmlFor="edit-note">Ghi chú</label><textarea id="edit-note" maxLength={500}
                value={householdDraft.note || household.note || ''} onChange={event => setHouseholdDraft({ ...householdDraft, apartmentId: householdDraft.apartmentId || household.apartmentId, note: event.target.value })} /></div>
              <button className="primary" disabled={busy}>Lưu thông tin</button>
            </form>
            <button type="button" className="primary member-add-button" disabled={busy} onClick={() => { setFormError(''); setFields({}); setResidentOpen(true) }}>+ Thêm nhân khẩu</button>

            <div className="household-edit">
              <h3>Kích hoạt hộ và gán chủ hộ</h3>
              {members.length === 0 ? <p className="field-help">Thêm ít nhất một nhân khẩu ACTIVE trước khi kích hoạt.</p> : <>
                <div className="field"><label htmlFor="household-head">Chủ hộ (chọn trong hộ này)</label><select id="household-head" value={selectedHead}
                  aria-invalid={!!fields.headResidentId} onChange={event => setSelectedHead(event.target.value)}>
                  <option value="">Chọn nhân khẩu</option>{members.map(value => <option key={value.id} value={value.id}>{value.fullName}</option>)}</select></div>
                <div className="field"><label htmlFor="household-started">Ngày bắt đầu</label><input id="household-started" type="date" value={startedOn}
                  aria-invalid={!!fields.startedOn} onChange={event => setStartedOn(event.target.value)} />
                  {fields.startedOn && <p className="field-error">{fields.startedOn}</p>}</div>
                <button className="primary" disabled={busy} onClick={() => void activate()}>Kích hoạt hộ</button>
              </>}
            </div>

          </div>}
          <ResidentPanel key={household.id} household={household} overviewHidden={headChangeOpen || closeOpen || residentOpen} onScreenChange={setMemberStep} onBusyChange={setMemberBusy} onChanged={async message => { await refresh(); if (message) setNotice(message) }} />
          {household.status !== 'INACTIVE' && !stepTitle && <div className="household-footer-actions">
            {household.status === 'ACTIVE' && <button type="button" disabled={busy || memberBusy || members.length < 2} title={members.length < 2 ? 'Cần có thành viên khác đang cư trú.' : undefined} onClick={() => { setNewHead(''); setHeadIdentity(''); setFields({}); setHeadRelations({}); setHeadReason(''); setFormError(''); setHeadChangeOpen(true) }}>Đổi chủ hộ</button>}
            <button type="button" className="household-danger-button" disabled={busy || (household.status === 'DRAFT' && members.length > 0)} title={household.status === 'DRAFT' && members.length > 0 ? 'Hộ nháp còn nhân khẩu đang hoạt động nên chưa thể ngưng.' : undefined} onClick={() => { setCloseReason(''); setFormError(''); setCloseOpen(true) }}>Ngưng hoạt động hộ</button>
          </div>}
          {household.status === 'INACTIVE' && !stepTitle && <p className="field-help">Hộ đã ngừng sử dụng; thông tin được giữ để bảo toàn lịch sử.</p>}
        </>}
      </HouseholdWorkspace>}
    </div>
  </section>
}
