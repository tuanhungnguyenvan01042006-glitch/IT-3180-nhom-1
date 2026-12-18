import { useEffect, useRef, useState } from 'react'
import { householdApi, type Household, type Resident } from './householdApi'

export default function ResidentSelector({ householdId, residentId, onHousehold, onResident, activeOnly = true, disabled = false, lockHousehold = false }: {
  householdId: string; residentId: string; onHousehold: (id: string) => void; onResident: (id: string, resident?: Resident) => void; activeOnly?: boolean; disabled?: boolean; lockHousehold?: boolean
}) {
  const [households, setHouseholds] = useState<Household[]>([])
  const [members, setMembers] = useState<Resident[]>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [retry, setRetry] = useState(0)
  const sequence = useRef(0)
  useEffect(() => {
    const controller = new AbortController()
    void (async () => {
      try {
        const first = await householdApi.list(0, controller.signal)
        const values = [...first.items]
        for (let page = 1; page < first.totalPages; page++) values.push(...(await householdApi.list(page, controller.signal)).items)
        if (!controller.signal.aborted) setHouseholds(values)
      } catch (cause) { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được hộ.') }
    })()
    return () => controller.abort()
  }, [retry])
  useEffect(() => {
    const controller = new AbortController()
    const current = ++sequence.current
    void Promise.resolve().then(async () => {
      setMembers([]); setError('')
      if (!householdId) return
      setLoading(true)
      try {
        const first = await householdApi.residentPage(householdId, 0, activeOnly ? 'ACTIVE' : '', controller.signal)
        const values = [...first.items]
        for (let page = 1; page < first.totalPages; page++) values.push(...(await householdApi.residentPage(householdId, page, activeOnly ? 'ACTIVE' : '', controller.signal)).items)
        if (!controller.signal.aborted && current === sequence.current) setMembers(values)
      } catch (cause) { if (!controller.signal.aborted && current === sequence.current) setError(cause instanceof Error ? cause.message : 'Không tải được nhân khẩu.') }
      finally { if (!controller.signal.aborted && current === sequence.current) setLoading(false) }
    })
    return () => controller.abort()
  }, [householdId, activeOnly, retry])
  return <div className="resident-selector">
    <div className="field"><label htmlFor="scope-household">Hộ gia đình</label><select id="scope-household" disabled={disabled || lockHousehold} value={householdId} onChange={event => onHousehold(event.target.value)}>
      <option value="">Chọn hộ gia đình</option>{households.map(value => <option key={value.id} value={value.id}>{value.code} · {value.apartmentCode ?? value.apartmentId} · {value.status}</option>)}</select></div>
    <div className="field"><label htmlFor="scope-resident">Nhân khẩu</label><select id="scope-resident" disabled={disabled || !householdId || loading} value={residentId} onChange={event => onResident(event.target.value, members.find(value => value.id === event.target.value))}>
      <option value="">{loading ? 'Đang tải…' : 'Chọn nhân khẩu'}</option>{members.map(value => <option key={value.id} value={value.id}>{value.fullName} · {value.status} · ID {value.id}</option>)}</select></div>
    {error && <p className="alert" role="alert">{error} <button type="button" onClick={() => setRetry(retry + 1)}>Thử tải lại</button></p>}
  </div>
}
