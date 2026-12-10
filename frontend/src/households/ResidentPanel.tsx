import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { ApiError } from '../api'
import { householdApi, validateResidentDraft, type Household, type Resident, type ResidentDraft, type ResidentPage } from './householdApi'
import { changeApi, expectedVersions, PendingChange } from '../changes/changeApi'
import { memberRelationships, relationshipLabels } from './relationshipLabels'

export default function ResidentPanel({ household, onChanged }: { household: Household; onChanged: () => Promise<void> }) {
  const [data, setData] = useState<ResidentPage | null>(null)
  const [page, setPage] = useState(0)
  const [status, setStatus] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [selected, setSelected] = useState<Resident | null>(null)
  const [draft, setDraft] = useState<ResidentDraft>({ fullName: '', dateOfBirth: '', gender: 'UNSPECIFIED', relationship: 'OTHER', identityNumber: '' })
  const [replaceIdentity, setReplaceIdentity] = useState(false)
  const [fields, setFields] = useState<Record<string, string>>({})
  const [busy, setBusy] = useState(false)
  const [adding, setAdding] = useState(false)
  const [newMember, setNewMember] = useState<ResidentDraft>({ fullName: '', dateOfBirth: '', gender: 'UNSPECIFIED', relationship: 'OTHER', identityNumber: '' })
  const pendingAdd = useRef(new PendingChange())
  const submitting = useRef(false)
  const sequence = useRef(0)
  const load = useCallback(async (signal?: AbortSignal) => {
    const current = ++sequence.current
    setLoading(true); setError('')
    try {
      const result = await householdApi.residentPage(household.id, page, status, signal)
      if (!signal?.aborted && current === sequence.current) setData(result)
    } catch (cause) { if (!signal?.aborted && current === sequence.current) setError(cause instanceof Error ? cause.message : 'Không tải được nhân khẩu.') }
    finally { if (!signal?.aborted && current === sequence.current) setLoading(false) }
  }, [household.id, page, status])
  useEffect(() => { const controller = new AbortController(); void Promise.resolve().then(() => load(controller.signal)); return () => controller.abort() }, [load])

  async function save(event: FormEvent) {
    event.preventDefault()
    if (!selected || submitting.current) return
    const errors = validateResidentDraft({ ...draft, identityNumber: replaceIdentity ? draft.identityNumber : '' })
    setFields(errors); setError('')
    if (Object.keys(errors).length) return
    submitting.current = true; setBusy(true)
    try {
      await householdApi.updateResident(selected, draft, household.status === 'DRAFT', replaceIdentity)
      setSelected(null); setNotice('Đã cập nhật nhân khẩu.'); await load(); await onChanged()
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Không lưu được nhân khẩu.')
      if (cause instanceof ApiError) setFields(Object.fromEntries(cause.fields.map(field => [field.field, field.message])))
    } finally { submitting.current = false; setBusy(false) }
  }
  async function deactivate(value: Resident) {
    if (submitting.current || !window.confirm(`Ngừng nhân khẩu ${value.fullName} trong hộ nháp? Lịch sử được giữ lại.`)) return
    submitting.current = true; setBusy(true); setError('')
    try { await householdApi.deactivateResident(value); setNotice('Đã ngừng nhân khẩu.'); await load(); await onChanged() }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'Không thực hiện được yêu cầu.') }
    finally { submitting.current = false; setBusy(false) }
  }
  async function addMember(event: FormEvent) {
    event.preventDefault()
    if (submitting.current) return
    const errors = validateResidentDraft(newMember)
    setFields(errors); setError('')
    if (Object.keys(errors).length) return
    submitting.current = true; setBusy(true)
    try {
      const effectiveOn = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date())
      const body = { toHouseholdId: household.id, ...newMember, fullName: newMember.fullName.trim(), identityNumber: newMember.identityNumber.trim() || null,
        effectiveOn, reason: 'Thêm nhân khẩu vào hộ gia đình', expectedVersions: expectedVersions([household], []) }
      const signature = JSON.stringify({ household: household.id, member: newMember, effectiveOn })
      const command = await pendingAdd.current.prepare(signature, async () => ({ path: '/api/resident-changes/add', body }))
      await changeApi.execute(command.path, command.body, command.key)
      pendingAdd.current.clear(); setAdding(false); setNewMember({ fullName: '', dateOfBirth: '', gender: 'UNSPECIFIED', relationship: 'OTHER', identityNumber: '' })
      setNotice('Đã thêm nhân khẩu.'); await load(); await onChanged()
    } catch (cause) { setError(cause instanceof Error ? cause.message : 'Không thêm được nhân khẩu.') }
    finally { submitting.current = false; setBusy(false) }
  }
  return <section className="household-edit" aria-label="Quản lý nhân khẩu">
    <h3>Quản lý nhân khẩu</h3>
    <label htmlFor="member-status">Trạng thái nhân khẩu</label><select id="member-status" value={status} disabled={busy}
      onChange={event => { setStatus(event.target.value); setPage(0); setSelected(null) }}><option value="">Tất cả</option><option value="ACTIVE">Đang cư trú</option><option value="INACTIVE">Đã ngừng</option></select>
    {notice && <p role="status">{notice}</p>}
    {error && <div className="alert" role="alert">{error}<button onClick={() => void load()} disabled={busy}>Tải lại danh sách</button></div>}
    {loading ? <p role="status">Đang tải nhân khẩu…</p> : <>
      <p>{data?.totalElements ?? 0} nhân khẩu</p>
      {data?.items.length === 0 ? <p className="empty">Không có nhân khẩu phù hợp.</p> : <ul className="member-list">{data?.items.map(value => <li key={value.id}>
        <span>{value.fullName} · {value.dateOfBirth} · {relationshipLabels[value.relationship] ?? 'Không xác định'} · {value.status === 'ACTIVE' ? 'Đang cư trú' : 'Đã ngừng'}</span>
        <button disabled={busy || household.status === 'INACTIVE'} onClick={() => {
          setSelected(value); setDraft({ fullName: value.fullName, dateOfBirth: value.dateOfBirth, gender: value.gender,
            relationship: value.relationship === 'HEAD' ? 'OTHER' : value.relationship, identityNumber: '' }); setReplaceIdentity(false); setFields({}); setError('')
        }}>Sửa {value.fullName}</button>
        {household.status === 'DRAFT' && value.status === 'ACTIVE' && <button disabled={busy} onClick={() => void deactivate(value)}>Ngừng {value.fullName}</button>}
      </li>)}</ul>}
      <nav className="pagination" aria-label="Phân trang nhân khẩu"><button disabled={busy || page === 0} onClick={() => setPage(page - 1)}>Trước</button>
        <span>{page + 1} / {Math.max(1, data?.totalPages ?? 1)}</span><button disabled={busy || !data || page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>Sau</button></nav>
    </>}
    {household.status === 'ACTIVE' && <button type="button" disabled={busy} onClick={() => { setAdding(!adding); setFields({}); setError('') }}>{adding ? 'Đóng' : 'Thêm nhân khẩu'}</button>}
    {adding && household.status === 'ACTIVE' && <form onSubmit={addMember} noValidate>
      <h3>Thêm nhân khẩu</h3>
      {([['fullName', 'Họ và tên', 'text'], ['dateOfBirth', 'Ngày sinh', 'date'], ['identityNumber', 'CCCD (không bắt buộc)', 'text']] as const).map(([key, label, type]) => <div className="field" key={key}><label htmlFor={`new-member-${key}`}>{label}</label><input id={`new-member-${key}`} type={type} value={newMember[key]} aria-invalid={!!fields[key]} onChange={event => setNewMember({ ...newMember, [key]: event.target.value })} />{fields[key] && <p className="field-error">{fields[key]}</p>}</div>)}
      <div className="field"><label htmlFor="new-member-gender">Giới tính</label><select id="new-member-gender" value={newMember.gender} onChange={event => setNewMember({ ...newMember, gender: event.target.value as ResidentDraft['gender'] })}><option value="UNSPECIFIED">Chưa xác định</option><option value="FEMALE">Nữ</option><option value="MALE">Nam</option><option value="OTHER">Khác</option></select></div>
      <div className="field"><label htmlFor="new-member-relation">Quan hệ với chủ hộ</label><select id="new-member-relation" value={newMember.relationship} onChange={event => setNewMember({ ...newMember, relationship: event.target.value as ResidentDraft['relationship'] })}>{memberRelationships.map(value => <option key={value} value={value}>{relationshipLabels[value]}</option>)}</select></div>
      <button className="primary" disabled={busy}>Lưu nhân khẩu</button>
    </form>}
    {selected && <form onSubmit={save} noValidate>
      <h3>Sửa thông tin {selected.fullName}</h3>
      {([['fullName', 'Họ tên', 'text'], ['dateOfBirth', 'Ngày sinh', 'date']] as const).map(([key, label, type]) => <div className="field" key={key}>
        <label htmlFor={`edit-member-${key}`}>{label}</label><input id={`edit-member-${key}`} type={type} value={draft[key]} aria-invalid={!!fields[key]}
          aria-describedby={fields[key] ? `edit-member-${key}-error` : undefined} onChange={event => setDraft({ ...draft, [key]: event.target.value })} />
        {fields[key] && <p className="field-error" id={`edit-member-${key}-error`}>{fields[key]}</p>}</div>)}
      <div className="field"><label htmlFor="edit-member-gender">Giới tính</label><select id="edit-member-gender" value={draft.gender} onChange={event => setDraft({ ...draft, gender: event.target.value as Resident['gender'] })}>
        <option value="UNSPECIFIED">Chưa xác định</option><option value="FEMALE">Nữ</option><option value="MALE">Nam</option><option value="OTHER">Khác</option></select></div>
      {household.status === 'DRAFT' && <div className="field"><label htmlFor="edit-member-relationship">Quan hệ với chủ hộ</label><select id="edit-member-relationship" value={draft.relationship}
        onChange={event => setDraft({ ...draft, relationship: event.target.value as ResidentDraft['relationship'] })}>{memberRelationships.map(value => <option key={value} value={value}>{relationshipLabels[value]}</option>)}</select></div>}
      <label><input type="checkbox" checked={replaceIdentity} onChange={event => setReplaceIdentity(event.target.checked)} /> Thay thế hoặc xóa CCCD đã lưu</label>
      {replaceIdentity && <div className="field"><label htmlFor="edit-member-identity">CCCD mới (để trống để xóa)</label><input id="edit-member-identity" maxLength={12} inputMode="numeric" value={draft.identityNumber}
        aria-invalid={!!fields.identityNumber} aria-describedby="edit-member-identity-error" onChange={event => setDraft({ ...draft, identityNumber: event.target.value })} /><p className="field-error" id="edit-member-identity-error">{fields.identityNumber}</p></div>}
      <div className="form-actions"><button className="primary" disabled={busy}>Lưu nhân khẩu</button><button type="button" disabled={busy} onClick={() => setSelected(null)}>Đóng</button></div>
    </form>}
  </section>
}
