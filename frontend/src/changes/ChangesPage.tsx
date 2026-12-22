import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { ApiError } from '../api'
import type { Apartment } from '../apartments/apartmentApi'
import ResidentSelector from '../households/ResidentSelector'
import ActionDialog from '../fees/FeeActionDialog'
import { memberRelationships, relationshipLabels } from '../households/relationshipLabels'
import { householdApi, validateResidentDraft, type Household, type Resident, type ResidentDraft } from '../households/householdApi'
import { businessToday } from '../residence/residenceApi'
import { allHouseholds, changeApi, expectedVersions, PendingChange, type ChangePage, type ChangeState, type ChangeType } from './changeApi'
import '../households/households.css'

const labels: Record<ChangeType, string> = { ADD: 'Thêm nhân khẩu', MOVE_IN: 'Chuyển đến', MOVE_OUT: 'Chuyển đi', TRANSFER: 'Chuyển hộ', HEAD_CHANGE: 'Đổi chủ hộ', SPLIT: 'Tách hộ' }
const selectableTypes: ChangeType[] = ['ADD', 'MOVE_IN', 'MOVE_OUT']
const historyTypes: ChangeType[] = ['ADD', 'MOVE_OUT']
const relationLabels: Record<string, string> = relationshipLabels
const relations = memberRelationships
function stateText(state: ChangeState | null) {
  return state ? `Hộ ${state.householdCode} · ${state.status === 'ACTIVE' ? 'Đang cư trú' : 'Đã ngừng cư trú'} · ${relationLabels[state.relationship] ?? 'Không xác định'} · Chủ hộ ID ${state.headResidentId}` : 'Chưa có nhân khẩu'
}
export default function ChangesPage({ editHouseholdId, inactiveHousehold = false, onChanged, onBusyChange, embedded = false }: { editHouseholdId?: string; inactiveHousehold?: boolean; onChanged?: () => Promise<void>; onBusyChange?: (busy: boolean) => void; embedded?: boolean } = {}) {
  const editing = !!editHouseholdId
  const [confirming, setConfirming] = useState(false)
  const [householdId, setHouseholdId] = useState(editHouseholdId ?? '')
  const [residentId, setResidentId] = useState('')
  const [households, setHouseholds] = useState<Household[]>([])
  const [apartments, setApartments] = useState<Apartment[]>([])
  const [members, setMembers] = useState<Resident[]>([])
  const [sourceSnapshot, setSourceSnapshot] = useState<Household | null>(null)
  const [residentSnapshot, setResidentSnapshot] = useState<Resident | null>(null)
  const [directoryVersion, setDirectoryVersion] = useState(0)
  const [memberLoading, setMemberLoading] = useState(false)
  const [type, setType] = useState<ChangeType>(inactiveHousehold ? 'MOVE_IN' : 'ADD')
  const [targetId, setTargetId] = useState('')
  const [reason, setReason] = useState('')
  const [personal, setPersonal] = useState<ResidentDraft>({ fullName: '', dateOfBirth: '', gender: 'UNSPECIFIED', identityNumber: '', relationship: 'OTHER' })
  const [selectedIds, setSelectedIds] = useState<string[]>([])
  const [sourceHead, setSourceHead] = useState('')
  const [targetHead, setTargetHead] = useState('')
  const [relationships, setRelationships] = useState<Record<string, string>>({})
  const [apartmentId, setApartmentId] = useState('')
  const [error, setError] = useState('')
  const [fields, setFields] = useState<Record<string, string>>({})
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
  const [data, setData] = useState<ChangePage | null>(null)
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(true)
  const [historyError, setHistoryError] = useState('')
  const [historyFilters, setHistoryFilters] = useState({ type: '', fromDate: '', toDate: '' })
  const submitting = useRef(false)
  const pending = useRef(new PendingChange())
  const sequence = useRef(0)
  const memberSequence = useRef(0)
  const loadOptions = useCallback(async (signal?: AbortSignal) => {
    try {
      const [h, a] = await Promise.all([allHouseholds(signal), householdApi.apartments(signal)])
      if (!signal?.aborted) { setHouseholds(h); setApartments(a.items.filter(value => value.status === 'ACTIVE')) }
    } catch (cause) { if (!signal?.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được hộ/căn hộ.') }
  }, [])
  useEffect(() => { const controller = new AbortController(); void Promise.resolve().then(() => loadOptions(controller.signal)); return () => controller.abort() }, [loadOptions])
  const loadMembers = useCallback(async (signal?: AbortSignal) => {
    const current = ++memberSequence.current
    if (!householdId) { setMembers([]); setSourceSnapshot(null); return }
    setMemberLoading(true)
    try {
      const [result, source] = await Promise.all([householdApi.residents(householdId, signal), householdApi.get(householdId, signal)])
      if (!signal?.aborted && current === memberSequence.current) { setMembers(result.items); setSourceSnapshot(source) }
    }
    catch (cause) { if (!signal?.aborted && current === memberSequence.current) setError(cause instanceof Error ? cause.message : 'Không tải được nhân khẩu.') }
    finally { if (!signal?.aborted && current === memberSequence.current) setMemberLoading(false) }
  }, [householdId])
  useEffect(() => { const controller = new AbortController(); void Promise.resolve().then(() => loadMembers(controller.signal)); return () => controller.abort() }, [loadMembers])
  const loadHistory = useCallback(async (signal?: AbortSignal) => {
    const current = ++sequence.current
    setLoading(true); setHistoryError('')
    try {
      const result = await changeApi.list(page, { householdId, ...historyFilters }, signal)
      if (!signal?.aborted && current === sequence.current) setData(result)
    } catch (cause) { if (!signal?.aborted && current === sequence.current) setHistoryError(cause instanceof Error ? cause.message : 'Không tải được lịch sử.') }
    finally { if (!signal?.aborted && current === sequence.current) setLoading(false) }
  }, [page, householdId, historyFilters])
  useEffect(() => { const controller = new AbortController(); void Promise.resolve().then(() => loadHistory(controller.signal)); return () => controller.abort() }, [loadHistory])

  async function build() {
    const common = { effectiveOn: businessToday(), reason: reason.trim() }
    const source = sourceSnapshot
    if (!source || source.id !== householdId) throw new Error('Tải lại dữ liệu hộ trước khi ghi nhận.')
    if (type === 'HEAD_CHANGE' || type === 'SPLIT') {
      const values = members
      const versions = expectedVersions([source], values)
      const relationshipMap = (values: Resident[], head: string) => Object.fromEntries(values.filter(r => r.id !== head).map(r => [r.id, relationships[r.id] ?? 'OTHER']))
      if (type === 'HEAD_CHANGE') return { path: `/api/households/${householdId}/change-head`, body: { ...common, newHeadResidentId: residentId, relationships: relationshipMap(values, residentId), expectedVersions: versions } }
      return { path: `/api/households/${householdId}/split`, body: { ...common, residentIds: selectedIds, apartmentId,
        sourceHeadId: sourceHead, targetHeadId: targetHead, sourceRelationships: relationshipMap(values.filter(r => !selectedIds.includes(r.id)), sourceHead),
        targetRelationships: relationshipMap(values.filter(r => selectedIds.includes(r.id)), targetHead), expectedVersions: versions } }
    }
    if (type === 'ADD') return { path: '/api/resident-changes/add', body: { ...common, toHouseholdId: householdId, ...personal, fullName: personal.fullName.trim(),
      identityNumber: personal.identityNumber.trim() || null, expectedVersions: expectedVersions([source], []) } }
    const resident = residentSnapshot
    if (!resident || resident.id !== residentId) throw new Error('Chọn lại nhân khẩu trước khi ghi nhận.')
    const values = [source]
    if (type !== 'MOVE_OUT' && targetId !== source.id) {
      const target = households.find(value => value.id === targetId)
      if (!target) throw new Error('Chọn lại hộ đích.')
      values.push(target)
    }
    const path = `/api/resident-changes/${type === 'MOVE_IN' ? 'move-in' : type === 'MOVE_OUT' ? 'move-out' : 'transfer'}`
    return { path, body: { ...common, residentId, ...(type === 'MOVE_IN' ? {} : { fromHouseholdId: householdId }),
      ...(type === 'MOVE_OUT' ? {} : { toHouseholdId: targetId, relationship: personal.relationship }), expectedVersions: expectedVersions(values, [resident]) } }
  }
  async function submit(event: FormEvent) {
    event.preventDefault()
    if (submitting.current) return
    const errors: Record<string, string> = {}
    if (!householdId) errors.householdId = 'Chọn hộ gia đình.'
    if (!reason.trim() || reason.trim().length > 500) errors.reason = 'Nhập lý do, tối đa 500 ký tự.'
    if (type === 'ADD') Object.assign(errors, validateResidentDraft(personal))
    if (!['ADD', 'SPLIT'].includes(type) && !residentId) errors.residentId = 'Chọn nhân khẩu.'
    if (residentId && type === 'MOVE_IN' && residentSnapshot?.status !== 'INACTIVE') errors.residentId = 'Chuyển đến chỉ áp dụng cho nhân khẩu đã ngừng cư trú. Hãy chọn nhân khẩu có trạng thái đã ngừng.'
    if (residentId && type === 'MOVE_OUT' && residentSnapshot?.status !== 'ACTIVE') errors.residentId = 'Chuyển đi chỉ áp dụng cho nhân khẩu đang cư trú.'
    if (['MOVE_IN', 'TRANSFER'].includes(type) && !targetId) errors.targetId = 'Chọn hộ đích.'
    if (type === 'SPLIT') {
      if (!selectedIds.length || selectedIds.length >= members.length) errors.residentIds = 'Chỉ chọn một phần thành viên của hộ nguồn.'
      if (!sourceHead || !targetHead) errors.head = 'Chọn chủ hộ cho cả hai hộ.'
      if (!apartmentId) errors.apartmentId = 'Chọn căn hộ đích.'
    }
    setFields(errors); setError(''); setNotice('')
    if (Object.keys(errors).length) return
    if (!confirming) { setConfirming(true); return }
    setConfirming(false)
    submitting.current = true; setBusy(true)
    const signature = JSON.stringify({ householdId, residentId, type, targetId, reason, personal, selectedIds, sourceHead, targetHead, relationships, apartmentId })
    try {
      const command = await pending.current.prepare(signature, build)
      const result = await changeApi.execute(command.path, command.body, command.key)
      pending.current.clear(); setNotice(`Đã ghi nhận biến động cho ${result.affectedResidentIds.length} nhân khẩu.`)
      if (type === 'ADD') setPersonal({ ...personal, fullName: '', identityNumber: '' })
      setResidentId(''); setResidentSnapshot(null); setSelectedIds([]); setSourceHead(''); setTargetHead(''); setRelationships({}); setReason(''); setDirectoryVersion(value => value + 1)
      await Promise.all([loadOptions(), loadMembers(), loadHistory()])
      await onChanged?.()
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Không ghi nhận được biến động.')
      if (cause instanceof ApiError) {
        setFields(Object.fromEntries(cause.fields.map(field => [field.field, field.message])))
        if (cause.status === 400 || cause.status === 409) pending.current.clear()
      }
    } finally { submitting.current = false; setBusy(false) }
  }
  useEffect(() => { onBusyChange?.(busy) }, [busy, onBusyChange])
  function relationSelect(member: Resident) {
    return <div className="field" key={member.id}><label htmlFor={`change-relation-${member.id}`}>Quan hệ mới của {member.fullName} (ID {member.id})</label>
      <select id={`change-relation-${member.id}`} value={relationships[member.id] ?? 'OTHER'} onChange={event => setRelationships({ ...relationships, [member.id]: event.target.value })}>
        {relations.map(value => <option value={value} key={value}>{relationLabels[value]}</option>)}</select></div>
  }
  return <section className={editing ? 'changes-editor' : embedded ? 'changes-history' : 'households'} aria-label={editing ? 'Ghi nhận biến động' : undefined}>
    {!editing && !embedded && <><h1>Biến động nhân khẩu</h1><p>Tra cứu lịch sử thay đổi nhân khẩu và người thực hiện.</p></>}
    {notice && <p className="success" role="status">{notice}</p>}{error && <p className="alert" role="alert">{error}</p>}
    {editing ? <div className="household-card"><ResidentSelector key={directoryVersion} householdId={householdId} residentId={residentId} activeOnly={false} disabled={busy} lockHousehold
      onHousehold={id => { setHouseholdId(id); setSourceSnapshot(null); setResidentId(''); setResidentSnapshot(null); setSelectedIds([]); setSourceHead(''); setTargetHead(''); setRelationships({}); setPage(0) }}
      onResident={(id, resident) => { setResidentId(id); setResidentSnapshot(resident ?? null); setFields(current => { const next = { ...current }; delete next.residentId; return next }); setError(''); setPage(0) }} />
      <button disabled={busy} onClick={() => { setDirectoryVersion(value => value + 1); setResidentSnapshot(null); setResidentId(''); void loadOptions(); void loadMembers(); void loadHistory() }}>Tải lại dữ liệu biến động</button></div> :
      <section className="household-card change-filter-card" aria-labelledby="history-filter-title"><h2 id="history-filter-title">Bộ lọc lịch sử</h2><p>Danh sách tự cập nhật khi thay đổi điều kiện lọc.</p><div className="change-filter-grid">
      <div className="field"><label htmlFor="history-household">Hộ gia đình</label><select id="history-household" value={householdId} disabled={busy} onChange={event => { setHouseholdId(event.target.value); setPage(0) }}>
        <option value="">Tất cả hộ gia đình</option>{households.map(h => <option key={h.id} value={h.id}>{h.code} · {h.apartmentCode ?? h.apartmentId} · {h.status}</option>)}
      </select></div>
      <div className="field"><label htmlFor="history-type">Loại biến động</label><select id="history-type" value={historyFilters.type} disabled={busy} onChange={event => { setHistoryFilters({ ...historyFilters, type: event.target.value }); setPage(0) }}><option value="">Tất cả</option>{historyTypes.map(key => <option key={key} value={key}>{labels[key]}</option>)}</select></div>
      {([['fromDate', 'Từ ngày'], ['toDate', 'Đến ngày']] as const).map(([key, label]) => <div className="field" key={key}><label htmlFor={`history-${key}`}>{label}</label><input id={`history-${key}`} type="date" disabled={busy} value={historyFilters[key]} onChange={event => { setHistoryFilters({ ...historyFilters, [key]: event.target.value }); setPage(0) }} /></div>)}
      </div><div className="form-actions"><button type="button" disabled={busy} onClick={() => { setHouseholdId(''); setResidentId(''); setHistoryFilters({ type: '', fromDate: '', toDate: '' }); setPage(0) }}>Xóa bộ lọc lịch sử</button><button type="button" disabled={busy} onClick={() => { void loadOptions(); void loadHistory() }}>Tải lại dữ liệu</button></div></section>}
    <div>{editing && <section className="household-card"><h2>Ghi nhận biến động</h2><form onSubmit={submit} noValidate>
      <fieldset disabled={busy || memberLoading} className="change-fields"><legend>Thông tin biến động</legend>
      <div className="field"><label htmlFor="change-type">Loại biến động</label><select id="change-type" value={type} onChange={event => { setType(event.target.value as ChangeType); setFields({}); setNotice(''); setError('') }}>{selectableTypes.filter(key => !inactiveHousehold || key === 'MOVE_IN').map(key => <option key={key} value={key}>{labels[key]}</option>)}</select>
        {type === 'MOVE_IN' && <p className="field-help">Chọn nhân khẩu đã ngừng cư trú ở phần Nhân khẩu phía trên để ghi nhận chuyển đến.</p>}
        {type === 'MOVE_OUT' && <p className="field-help">Chọn nhân khẩu đang cư trú ở phần Nhân khẩu phía trên để ghi nhận chuyển đi.</p>}
      </div>
      <p>Ngày hiệu lực: {businessToday()}</p>
      {type === 'ADD' && <>
        {([['fullName', 'Họ tên', 'text'], ['dateOfBirth', 'Ngày sinh', 'date'], ['identityNumber', 'CCCD (không bắt buộc)', 'text']] as const).map(([key, label, inputType]) => <div className="field" key={key}><label htmlFor={`change-${key}`}>{label}</label><input id={`change-${key}`} type={inputType} value={personal[key]} maxLength={key === 'identityNumber' ? 12 : 120} aria-invalid={!!fields[key]} aria-describedby={`change-${key}-error`} onChange={event => setPersonal({ ...personal, [key]: event.target.value })} /><p className="field-error" id={`change-${key}-error`}>{fields[key]}</p></div>)}
        <div className="field"><label htmlFor="change-gender">Giới tính</label><select id="change-gender" value={personal.gender} onChange={event => setPersonal({ ...personal, gender: event.target.value as Resident['gender'] })}><option value="UNSPECIFIED">Chưa xác định</option><option value="FEMALE">Nữ</option><option value="MALE">Nam</option><option value="OTHER">Khác</option></select></div>
      </>}
      {['ADD', 'MOVE_IN', 'TRANSFER'].includes(type) && <div className="field"><label htmlFor="change-relationship">Quan hệ với chủ hộ đích</label><select id="change-relationship" value={personal.relationship} onChange={event => setPersonal({ ...personal, relationship: event.target.value as ResidentDraft['relationship'] })}>{relations.map(value => <option value={value} key={value}>{relationLabels[value]}</option>)}</select></div>}
      {['MOVE_IN', 'TRANSFER'].includes(type) && <div className="field"><label htmlFor="change-target">Hộ đích đang hoạt động</label><select id="change-target" value={targetId} onChange={event => setTargetId(event.target.value)}><option value="">Chọn hộ đích</option>{households.filter(h => h.status === 'ACTIVE').map(h => <option value={h.id} key={h.id}>{h.code}</option>)}</select></div>}
      {type === 'HEAD_CHANGE' && <><p>Nhân khẩu được chọn phía trên sẽ làm chủ hộ mới. Cần chọn quan hệ cho tất cả thành viên còn lại.</p>{members.filter(r => r.id !== residentId).map(relationSelect)}</>}
      {type === 'SPLIT' && <>
        <fieldset><legend>Thành viên chuyển sang hộ mới</legend>{members.map(member => <label className="role-option" key={member.id}><input type="checkbox" checked={selectedIds.includes(member.id)} onChange={event => { setSelectedIds(event.target.checked ? [...selectedIds, member.id] : selectedIds.filter(id => id !== member.id)); setSourceHead(''); setTargetHead('') }} />{member.fullName} (ID {member.id})</label>)}</fieldset>
        <div className="field"><label htmlFor="change-source-head">Chủ hộ nguồn sau tách</label><select id="change-source-head" value={sourceHead} onChange={event => setSourceHead(event.target.value)}><option value="">Chọn chủ hộ nguồn</option>{members.filter(r => !selectedIds.includes(r.id)).map(r => <option key={r.id} value={r.id}>{r.fullName} · {r.id}</option>)}</select></div>
        <div className="field"><label htmlFor="change-target-head">Chủ hộ mới</label><select id="change-target-head" value={targetHead} onChange={event => setTargetHead(event.target.value)}><option value="">Chọn chủ hộ mới</option>{members.filter(r => selectedIds.includes(r.id)).map(r => <option key={r.id} value={r.id}>{r.fullName} · {r.id}</option>)}</select></div>
        <p className="field-help">Mã hộ mới sẽ được hệ thống tự tạo.</p>
        <div className="field"><label htmlFor="change-apartment">Căn hộ đích</label><select id="change-apartment" value={apartmentId} onChange={event => setApartmentId(event.target.value)}><option value="">Chọn căn hộ đích</option>{apartments.map(a => <option key={a.id} value={a.id}>{a.code}</option>)}</select></div>
        {members.filter(r => r.id !== sourceHead && r.id !== targetHead).map(relationSelect)}
      </>}
      <div className="field"><label htmlFor="change-reason">Lý do biến động</label><textarea id="change-reason" maxLength={500} value={reason} aria-invalid={!!fields.reason} aria-describedby="change-reason-error" onChange={event => setReason(event.target.value)} /><p className="field-error" id="change-reason-error">{fields.reason}</p></div>
      {Object.entries(fields).filter(([key]) => !['fullName', 'dateOfBirth', 'identityNumber', 'reason'].includes(key)).map(([key, value]) => <p className="field-error" role="alert" key={key}>{value}</p>)}
      <button className="primary" disabled={busy || memberLoading || !householdId || !sourceSnapshot}>{busy ? 'Đang ghi nhận…' : 'Ghi nhận biến động'}</button>
      </fieldset>
    </form>{confirming && <ActionDialog title={`Xác nhận ${labels[type].toLowerCase()}?`} busy={busy} onClose={() => setConfirming(false)}><p>Biến động có hiệu lực hôm nay và được lưu vào lịch sử.</p><div className="form-actions"><button type="button" data-cancel onClick={() => setConfirming(false)}>Quay lại</button><button type="button" className="primary" onClick={() => { void submit({ preventDefault() {} } as FormEvent) }}>Xác nhận</button></div></ActionDialog>}</section>}{!editing && <section className="household-card" aria-label="Lịch sử biến động" aria-busy={loading}>
      <h2>Lịch sử biến động · {data?.totalElements ?? 0}</h2>
      {historyError && <p className="alert" role="alert">{historyError} <button onClick={() => void loadHistory()}>Thử lại</button></p>}
      {loading ? <p role="status">Đang tải lịch sử…</p> : data?.items.length === 0 ? <p className="empty">Chưa có biến động phù hợp.</p> : <ol className="change-timeline">{data?.items.map(change => <li key={change.id}>
        <h3>{labels[change.type]} · {change.residentName || `Nhân khẩu ${change.residentId}`}</h3><p>{change.effectiveOn} · {change.actorDisplayName}</p><p>{change.reason}</p>
        <details><summary>Thông tin trước và sau</summary><p>Trước: {stateText(change.before)}</p><p>Sau: {stateText(change.after)}</p><p>Ghi nhận: {new Date(change.recordedAt).toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' })}</p></details>
      </li>)}</ol>}
      <nav className="pagination" aria-label="Phân trang biến động"><button disabled={busy || page === 0} onClick={() => setPage(page - 1)}>Trang trước</button><span>{page + 1} / {Math.max(1, data?.totalPages ?? 1)}</span><button disabled={busy || !data || page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>Trang sau</button></nav>
    </section>}</div>
  </section>
}
