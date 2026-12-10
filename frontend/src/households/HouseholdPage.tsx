import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { ApiError } from '../api'
import type { Apartment } from '../apartments/apartmentApi'
import {
  householdApi, validateHouseholdDraft, validateResidentDraft,
  type Household, type HouseholdDraft, type HouseholdPage as Page,
  type Resident, type ResidentDraft,
} from './householdApi'
import './households.css'
import ResidentPanel from './ResidentPanel'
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
  const [closeOpen, setCloseOpen] = useState(false)
  const [closeReason, setCloseReason] = useState('')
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
        setApartments(apartmentResult.items.filter(value => value.status === 'ACTIVE'))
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
      const created = await householdApi.create(householdDraft, headDraft)
      setCreateOpen(false); setHouseholdDraft(emptyHousehold); setHeadDraft(emptyResident); setSelectedId(created.id)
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
      setResidentDraft(emptyResident); setSelectedHead(created.id)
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
      setSelectedId(null); setNotice('Đã ngừng sử dụng hộ nháp. Dữ liệu được giữ lại.')
      await load()
    } catch (cause) { setFormError(message(cause)) }
    finally { submitting.current = false; setBusy(false) }
  }
  async function closeHousehold(event: FormEvent) {
    event.preventDefault()
    if (!household || submitting.current) return
    if (!closeReason.trim()) { setFormError('Nhập lý do ngừng hoạt động hộ.'); return }
    if (!window.confirm(`Ngừng hoạt động hộ ${household.code} và toàn bộ nhân khẩu đang cư trú?`)) return
    submitting.current = true; setBusy(true); setFormError('')
    try {
      const effectiveOn = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date())
      const body = { effectiveOn, reason: closeReason.trim(), expectedVersions: expectedVersions([household], members) }
      const signature = JSON.stringify({ id: household.id, body })
      const command = await pendingClose.current.prepare(signature, async () => ({ path: `/api/households/${household.id}/close`, body }))
      await changeApi.execute(command.path, command.body, command.key)
      pendingClose.current.clear(); setCloseOpen(false); setCloseReason('')
      setNotice('Đã ngừng hoạt động hộ và các nhân khẩu đang cư trú.')
      await loadDetail(household.id); await load()
    } catch (cause) { setFormError(message(cause)) }
    finally { submitting.current = false; setBusy(false) }
  }
  function chooseHousehold(id: string) {
    setSelectedId(id); setSelectedHead(''); setCreateOpen(false); setCloseOpen(false); setCloseReason(''); setNotice(''); setFormError(''); setFields({})
  }

  const apartmentCode = (id: string) => apartments.find(value => value.id === id)?.apartmentNumber ?? id

  return <section className="households" aria-labelledby="households-title">
    <div className="household-heading">
      <div><p className="eyebrow">DÂN CƯ · HỘ GIA ĐÌNH</p><h1 id="households-title">Quản lý hộ gia đình</h1>
        <p>Quản lý hộ gia đình, chủ hộ và nhân khẩu theo căn hộ.</p></div>
      <button className="primary" onClick={() => { setCreateOpen(!createOpen); setSelectedId(null); setFormError(''); setFields({}) }}
        disabled={loading || !!error || busy}>{createOpen ? 'Đóng biểu mẫu' : 'Thêm hộ gia đình'}</button>
    </div>
    {notice && <p className="success" role="status">{notice}</p>}
    <button type="button" aria-expanded={searchOpen} aria-controls="household-search" onClick={() => setSearchOpen(!searchOpen)}>{searchOpen ? 'Ẩn tra cứu' : 'Tra cứu hộ gia đình'}</button>
    {searchOpen && <form id="household-search" className="household-card search-filters" onSubmit={event => { event.preventDefault(); setPage(0); setFilters({ ...filterDraft }) }}>
      <h2>Tra cứu hộ gia đình</h2>
      {([['code', 'Mã hộ'], ['headName', 'Tên chủ hộ'], ['apartmentCode', 'Số căn hộ']] as const).map(([key, label]) =>
        <div className="field" key={key}><label htmlFor={`search-${key}`}>{label}</label><input id={`search-${key}`} maxLength={120}
          value={filterDraft[key]} onChange={event => setFilterDraft({ ...filterDraft, [key]: event.target.value })} /></div>)}
      <div className="field"><label htmlFor="search-status">Trạng thái hộ</label><select id="search-status" value={filterDraft.status}
        onChange={event => setFilterDraft({ ...filterDraft, status: event.target.value })}><option value="">Tất cả</option>
        <option value="DRAFT">Bản nháp</option><option value="ACTIVE">Đang hoạt động</option><option value="INACTIVE">Ngừng sử dụng</option></select></div>
      <div className="form-actions"><button className="primary" disabled={busy}>Tìm kiếm</button><button type="button" disabled={busy} onClick={() => {
        const empty = { code: '', headName: '', apartmentCode: '', status: '' }; setFilterDraft(empty); setFilters(empty); setPage(0)
      }}>Xóa bộ lọc</button></div>
    </form>}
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

      {createOpen && <section className="household-card" aria-labelledby="create-household-title">
        <h2 id="create-household-title">Thêm hộ gia đình</h2>
        <form onSubmit={createHousehold} noValidate>
          {formError && <p className="alert" role="alert">{formError}</p>}
          <p className="field-help">Mã hộ sẽ được hệ thống tự tạo.</p>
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
      </section>}

      {selectedId && <section className="household-card household-detail" aria-labelledby="household-detail-title" aria-busy={detailLoading}>
        {detailLoading ? <p role="status">Đang tải thông tin hộ…</p> : detailError ? <div className="alert" role="alert"><p>{detailError}</p>
          <button onClick={() => void loadDetail(selectedId)}>Tải lại</button></div> : household && <>
          <div className="card-heading"><div><h2 id="household-detail-title">{household.code}</h2><p>{apartmentCode(household.apartmentId)} · {household.status}</p></div>
            <button onClick={() => void refresh()} disabled={busy}>Tải lại</button></div>
          {formError && <p className="alert" role="alert">{formError}</p>}
          {household.status === 'DRAFT' && <>
            <form onSubmit={updateHousehold} className="household-edit" noValidate>
              <h3>Thông tin hộ nháp</h3>
              <div className="field"><label htmlFor="edit-apartment">Căn hộ</label><select id="edit-apartment" value={householdDraft.apartmentId || household.apartmentId}
                aria-invalid={!!fields.apartmentId} onChange={event => setHouseholdDraft({ ...householdDraft, apartmentId: event.target.value, note: householdDraft.note || household.note || '' })}>
                {apartments.map(value => <option key={value.id} value={value.id}>{value.apartmentNumber ?? 'Chưa cập nhật'}</option>)}</select></div>
              <div className="field"><label htmlFor="edit-note">Ghi chú</label><textarea id="edit-note" maxLength={500}
                value={householdDraft.note || household.note || ''} onChange={event => setHouseholdDraft({ ...householdDraft, apartmentId: householdDraft.apartmentId || household.apartmentId, note: event.target.value })} /></div>
              <button className="primary" disabled={busy}>Lưu thông tin</button>
            </form>
            <form onSubmit={addResident} className="household-edit" noValidate>
              <h3>Thêm nhân khẩu ban đầu</h3>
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
            </form>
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
            <div className="household-edit">
              <button className="danger-link" disabled={busy || members.length > 0} onClick={() => void deactivate()}>
                Ngừng sử dụng hộ nháp
              </button>
              {members.length > 0 && <p className="field-help">Không thể ngừng hộ khi còn nhân khẩu ACTIVE.</p>}
            </div>
          </>}
          {household.status === 'ACTIVE' && <>
            <button type="button" className="danger-link" disabled={busy} onClick={() => { setCloseOpen(!closeOpen); setFormError('') }}>{closeOpen ? 'Hủy' : 'Ngừng hoạt động hộ'}</button>
            {closeOpen && <form onSubmit={closeHousehold} className="household-edit">
              <p>Toàn bộ nhân khẩu đang cư trú sẽ chuyển sang trạng thái ngừng; lịch sử được giữ lại.</p>
              <div className="field"><label htmlFor="close-reason">Lý do ngừng hoạt động</label><textarea id="close-reason" required maxLength={500} value={closeReason} onChange={event => setCloseReason(event.target.value)} /></div>
              <button type="submit" className="danger-link" disabled={busy}>Xác nhận ngừng hoạt động hộ</button>
            </form>}
          </>}
          <ResidentPanel key={`${household.id}-${members.map(value => value.id + ':' + value.version).join(',')}`} household={household} onChanged={refresh} />
          {household.status === 'INACTIVE' && <p className="field-help">Hộ đã ngừng sử dụng; thông tin được giữ để bảo toàn lịch sử.</p>}
        </>}
      </section>}
    </div>
  </section>
}
