import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { ApiError } from '../api'
import { householdApi, type Household, type Resident } from '../households/householdApi'
import { relationshipLabels } from '../households/relationshipLabels'
import { apartmentApi, emptyFilters, validateDraft, type Apartment, type ApartmentDraft, type ApartmentPage as Page } from './apartmentApi'
import './apartments.css'

const emptyDraft = { apartmentNumber: '', floor: '', area: '' }
function message(error: unknown) { return error instanceof Error ? error.message : 'Không thể thực hiện yêu cầu.' }

export default function ApartmentPage({ embedded = false }: { embedded?: boolean }) {
  const [data, setData] = useState<Page | null>(null)
  const [page, setPage] = useState(0)
  const [filterDraft, setFilterDraft] = useState(emptyFilters)
  const [filters, setFilters] = useState(emptyFilters)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [draft, setDraft] = useState<ApartmentDraft>(emptyDraft)
  const [summary, setSummary] = useState<{total: number; available: number; occupied: number; maintenance: number} | null>(null)
  const [searchOpen, setSearchOpen] = useState(false)
  const [formOpen, setFormOpen] = useState(false)
  const [editing, setEditing] = useState<Apartment | null>(null)
  const [householdOpen, setHouseholdOpen] = useState(false)
  const [householdInfo, setHouseholdInfo] = useState<{ household: Household; residents: Resident[] } | null>(null)
  const [householdError, setHouseholdError] = useState('')
  const [householdLoading, setHouseholdLoading] = useState(false)
  const formDialog = useRef<HTMLDialogElement>(null)
  const householdDialog = useRef<HTMLDialogElement>(null)
  const [fields, setFields] = useState<Record<string, string>>({})
  const [formError, setFormError] = useState('')
  const [busy, setBusy] = useState(false)
  const [changing, setChanging] = useState<Apartment | null>(null)
  const [deleteError, setDeleteError] = useState('')
  const dialog = useRef<HTMLDialogElement>(null)
  const searchDialog = useRef<HTMLDialogElement>(null)
  const firstInput = useRef<HTMLInputElement>(null)
  const loadSequence = useRef(0)
  const submitting = useRef(false)

  const load = useCallback(async (signal?: AbortSignal) => {
    if (signal?.aborted) return
    const sequence = ++loadSequence.current
    setLoading(true); setError('')
    try {
      const result = await apartmentApi.list(page, signal, filters)
      if (sequence === loadSequence.current && !signal?.aborted) { setData(result); setSummary(await apartmentApi.summary()) }
    } catch (cause) { if (sequence === loadSequence.current && !signal?.aborted) setError(message(cause)) }
    finally { if (sequence === loadSequence.current && !signal?.aborted) setLoading(false) }
  }, [page, filters])
  useEffect(() => {
    const controller = new AbortController()
    void Promise.resolve().then(() => load(controller.signal))
    return () => controller.abort()
  }, [load])
  useEffect(() => { if (formOpen) firstInput.current?.focus() }, [formOpen])
  useEffect(() => { if (changing) dialog.current?.showModal(); else dialog.current?.close() }, [changing])
  useEffect(() => { if (searchOpen) searchDialog.current?.showModal(); else searchDialog.current?.close() }, [searchOpen])
  useEffect(() => { if (formOpen) formDialog.current?.showModal(); else formDialog.current?.close() }, [formOpen])
  useEffect(() => { if (householdOpen) householdDialog.current?.showModal(); else householdDialog.current?.close() }, [householdOpen])

  function openForm() {
    setEditing(null); setDraft(emptyDraft); setFields({}); setFormError(''); setNotice(''); setFormOpen(true)
  }
  function edit(value: Apartment) {
    setEditing(value); setDraft({ apartmentNumber: value.apartmentNumber ?? '', floor: String(value.floor), area: value.area }); setFields({}); setFormError(''); setFormOpen(true)
  }
  async function showHousehold(value: Apartment) {
    setHouseholdInfo(null); setHouseholdError(''); setHouseholdLoading(true); setHouseholdOpen(true)
    try {
      const filters = { code: '', headName: '', apartmentCode: value.apartmentNumber ?? '', status: 'ACTIVE' }
      const first = await householdApi.list(0, undefined, filters)
      const items = [...first.items]
      for (let page = 1; page < first.totalPages; page++) items.push(...(await householdApi.list(page, undefined, filters)).items)
      const household = items.find(item => item.apartmentId === value.id)
      if (!household) throw new Error('Không tìm thấy hộ gia đình đang hoạt động. Vui lòng tải lại danh sách.')
      const residents = await householdApi.residents(household.id)
      setHouseholdInfo({ household, residents: residents.items })
    } catch (cause) { setHouseholdError(message(cause)) } finally { setHouseholdLoading(false) }
  }
  async function save(event: FormEvent) {
    event.preventDefault()
    if (submitting.current) return
    const nextFields = validateDraft(draft)
    setFields(nextFields); setFormError('')
    if (Object.keys(nextFields).length) return
    submitting.current = true; setBusy(true)
    try {
      if (editing) await apartmentApi.update(editing, draft); else await apartmentApi.create(draft)
      setFormOpen(false); setNotice(editing ? 'Đã cập nhật căn hộ.' : 'Đã thêm căn hộ.'); await load()
    } catch (cause) {
      setFormError(message(cause))
      if (cause instanceof ApiError) setFields(Object.fromEntries(cause.fields.map(field => [field.field, field.message])))
    } finally { submitting.current = false; setBusy(false) }
  }
  async function changeMaintenance() {
    if (!changing || submitting.current) return
    submitting.current = true; setBusy(true); setDeleteError('')
    try {
      if (changing.status === 'MAINTENANCE') await apartmentApi.reopen(changing)
      else await apartmentApi.maintenance(changing)
      setChanging(null); setNotice('Đã cập nhật trạng thái căn hộ.'); await load()
    } catch (cause) { setDeleteError(message(cause)) }
    finally { submitting.current = false; setBusy(false) }
  }

  return <section className={embedded ? 'apartment-subpage' : 'apartments'} aria-labelledby="apartments-title">
    <div className="apartment-heading"><div>{embedded ? <h2 id="apartments-title">Danh sách căn hộ</h2> : <><p className="eyebrow">DÂN CƯ · CĂN HỘ</p><h1 id="apartments-title">Quản lý căn hộ</h1><p>Thông tin căn hộ và diện tích phục vụ quản lý chung cư.</p></>}</div>
      <button className="primary" onClick={() => openForm()} disabled={loading || !!error || busy}>Thêm căn hộ</button></div>
    {notice && <p className="success" role="status">{notice}</p>}
    {error && <div className="alert" role="alert"><p>{error}</p><button onClick={() => void load()}>Thử lại</button></div>}
    <div className="apartment-card apartment-summary">
      <div className="card-heading"><h2>Thống kê căn hộ</h2><button className="primary" type="button" onClick={() => { setFilterDraft({ ...filters }); setSearchOpen(true) }}>Tìm kiếm</button></div>
      <div className="apartment-summary-grid">
        <div><strong>{summary?.total ?? '—'}</strong><span>Tổng số căn</span></div>
        <div><strong>{summary?.available ?? '—'}</strong><span>Còn trống</span></div>
        <div><strong>{summary?.occupied ?? '—'}</strong><span>Đang được sử dụng</span></div>
        <div><strong>{summary?.maintenance ?? '—'}</strong><span>Bảo trì</span></div>
      </div>
    </div>
    <dialog ref={searchDialog} className="apartment-search-dialog" onClose={() => setSearchOpen(false)} aria-labelledby="apartment-search-title">
      <h2 id="apartment-search-title">Tìm kiếm căn hộ</h2>
      <form onSubmit={event => { event.preventDefault(); setPage(0); setFilters({ ...filterDraft }); setSearchOpen(false) }}>
        <div className="apartment-filters">
          {([['apartmentNumber', 'Số căn hộ'], ['floor', 'Tầng'], ['minArea', 'Diện tích từ (m²)'], ['maxArea', 'Diện tích đến (m²)']] as const).map(([key, label]) => <label key={key}>{label}<input value={filterDraft[key]} onChange={event => setFilterDraft({ ...filterDraft, [key]: event.target.value })} /></label>)}
          <label>Trạng thái<select value={filterDraft.status} onChange={event => setFilterDraft({ ...filterDraft, status: event.target.value })}><option value="">Tất cả</option><option value="AVAILABLE">Còn trống</option><option value="OCCUPIED">Đang được sử dụng</option><option value="MAINTENANCE">Bảo trì</option></select></label>
        </div>
        <div className="form-actions"><button className="primary" type="submit">Áp dụng</button><button type="button" onClick={() => { setPage(0); setFilters({ ...emptyFilters }); setFilterDraft({ ...emptyFilters }); setSearchOpen(false) }}>Xóa bộ lọc</button><button type="button" onClick={() => setSearchOpen(false)}>Đóng</button></div>
      </form>
    </dialog>
    <div className={formOpen ? 'apartment-grid with-form' : 'apartment-grid'}>
      <section className="apartment-card" aria-label="Danh sách căn hộ" aria-busy={loading}>
        <div className="card-heading"><h2>Danh sách căn hộ</h2><span>{data?.totalElements ?? 0} căn hộ</span></div>
        {loading ? <p role="status">Đang tải danh sách…</p> : !error && data?.items.length === 0 ? <p className="empty">Chưa có căn hộ trong danh sách này.</p> : !error && <>
          <div className="table-scroll"><table><thead><tr><th scope="col">Số căn hộ</th><th scope="col">Tầng</th><th scope="col">Diện tích (m²)</th><th scope="col">Trạng thái</th><th scope="col">Thao tác</th></tr></thead>
            <tbody>{data?.items.map(value => <tr key={value.id} data-code={value.apartmentNumber ?? ''}><th scope="row">{value.apartmentNumber ?? 'Chưa cập nhật'}</th><td>{value.floor}</td><td>{value.area}</td>
              <td><span className={`badge ${value.status.toLowerCase()}`}>{value.status === 'AVAILABLE' ? 'Còn trống' : value.status === 'OCCUPIED' ? 'Đang được sử dụng' : 'Bảo trì'}</span></td>
              <td><div className="row-actions">{value.status === 'AVAILABLE' && <button onClick={() => edit(value)} disabled={busy}>Cập nhật thông tin</button>}{value.status === 'OCCUPIED' && <button onClick={() => void showHousehold(value)}>Xem hộ gia đình</button>}{value.status !== 'OCCUPIED' && <button onClick={() => { setDeleteError(''); setChanging(value) }} disabled={busy}>{value.status === 'MAINTENANCE' ? 'Kết thúc bảo trì' : 'Bắt đầu bảo trì'}</button>}</div></td></tr>)}</tbody></table></div>
          <nav className="pagination" aria-label="Phân trang căn hộ"><button onClick={() => setPage(page - 1)} disabled={page === 0 || busy}>Trang trước</button><span>Trang {page + 1} / {Math.max(1, data?.totalPages ?? 1)}</span><button onClick={() => setPage(page + 1)} disabled={!data || page + 1 >= data.totalPages || busy}>Trang sau</button></nav>
        </>}
      </section>
      <dialog ref={formDialog} onCancel={event => { if (busy) event.preventDefault(); else setFormOpen(false) }} aria-labelledby="form-title"><h2 id="form-title">{editing ? 'Cập nhật thông tin căn hộ' : 'Thêm căn hộ'}</h2>
        <form onSubmit={save} noValidate>
          {formError && <div className="alert" role="alert"><p>{formError}</p></div>}
          {(['apartmentNumber', 'floor', 'area'] as const).map((key, index) => <div className="field" key={key}>
            <label htmlFor={`apartment-${key}`}>{key === 'apartmentNumber' ? 'Số căn hộ' : key === 'floor' ? 'Tầng' : 'Diện tích (m²)'}</label>
            <input id={`apartment-${key}`} name={key} ref={index === 0 ? firstInput : undefined} value={draft[key]} required disabled={busy}
              inputMode={key === 'floor' ? 'numeric' : key === 'area' ? 'decimal' : 'text'} maxLength={key === 'apartmentNumber' ? 32 : key === 'floor' ? 2 : 6}
              aria-invalid={!!fields[key]} aria-describedby={fields[key] ? `${key}-error` : `${key}-help`}
              onChange={event => setDraft({ ...draft, [key]: event.target.value })} />
            {fields[key] ? <p className="field-error" id={`${key}-error`}>{fields[key]}</p> : <p className="field-help" id={`${key}-help`}>{key === 'apartmentNumber' ? 'Chữ, số hoặc dấu gạch ngang.' : key === 'floor' ? 'Từ tầng 6 đến tầng 30.' : 'Từ 40 đến 350 m², tối đa 2 chữ số thập phân.'}</p>}
          </div>)}
          <div className="form-actions"><button className="primary" type="submit" disabled={busy}>{busy ? 'Đang lưu…' : 'Lưu căn hộ'}</button><button type="button" disabled={busy} onClick={() => setFormOpen(false)}>Hủy</button></div>
        </form></dialog>
    </div>
    <dialog ref={householdDialog} onCancel={() => setHouseholdOpen(false)} aria-labelledby="household-title">
      <h2 id="household-title">Thông tin hộ gia đình</h2>
      {householdLoading && <p role="status">Đang tải thông tin…</p>}
      {householdError && <p className="alert" role="alert">{householdError}</p>}
      {householdInfo && <><p>Mã hộ: <strong>{householdInfo.household.code}</strong></p><h3>Chủ hộ và các thành viên</h3><ul>{householdInfo.residents.map(resident => <li key={resident.id}>{resident.fullName} — {resident.id === householdInfo.household.headResidentId ? 'Chủ hộ' : relationshipLabels[resident.relationship]}</li>)}</ul></>}
      <button onClick={() => setHouseholdOpen(false)}>Đóng</button>
    </dialog>
    <dialog ref={dialog} onCancel={event => { if (busy) event.preventDefault(); else setChanging(null) }} aria-labelledby="delete-title">
      <h2 id="delete-title">Thay đổi trạng thái căn hộ {changing?.apartmentNumber}?</h2><p>Chỉ căn còn trống mới có thể bắt đầu bảo trì.</p>
      {deleteError && <p className="alert" role="alert">{deleteError}</p>}
      <div className="form-actions"><button className="danger" disabled={busy} onClick={() => void changeMaintenance()}>{busy ? 'Đang xử lý…' : changing?.status === 'MAINTENANCE' ? 'Kết thúc bảo trì' : 'Bắt đầu bảo trì'}</button><button disabled={busy} onClick={() => setChanging(null)}>Hủy</button></div>
    </dialog>
  </section>
}
