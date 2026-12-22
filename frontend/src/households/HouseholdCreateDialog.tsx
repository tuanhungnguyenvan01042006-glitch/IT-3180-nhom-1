import type { Dispatch, FormEventHandler, SetStateAction } from 'react'
import type { Apartment } from '../apartments/apartmentApi'
import ActionDialog from '../fees/FeeActionDialog'
import type { HouseholdDraft, ResidentDraft } from './householdApi'

export default function HouseholdCreateDialog({ busy, apartments, householdDraft, setHouseholdDraft, headDraft, setHeadDraft,
  fields, formError, startMonth, onStartMonthChange, today, onClose, onSubmit }: {
  busy: boolean
  apartments: Apartment[]
  householdDraft: HouseholdDraft
  setHouseholdDraft: Dispatch<SetStateAction<HouseholdDraft>>
  headDraft: ResidentDraft
  setHeadDraft: Dispatch<SetStateAction<ResidentDraft>>
  fields: Record<string, string>
  formError: string
  startMonth: string
  onStartMonthChange: (month: string) => void
  today: string
  onClose: () => void
  onSubmit: FormEventHandler<HTMLFormElement>
}) {
  return <ActionDialog title="Thêm hộ gia đình" busy={busy} onClose={onClose}>
    <form onSubmit={onSubmit} noValidate>
      {formError && <p className="alert" role="alert">{formError}</p>}
      <div className="field"><label htmlFor="start-month">Tháng chuyển đến</label><input id="start-month" type="month" required value={startMonth} max={today.slice(0, 7)} onChange={event => onStartMonthChange(event.target.value)} /></div>
      <div className="field"><label htmlFor="household-apartment">Căn hộ đang sử dụng</label><select id="household-apartment" value={householdDraft.apartmentId}
        aria-invalid={!!fields.apartmentId} aria-describedby={fields.apartmentId ? 'household-apartment-error' : undefined}
        onChange={event => setHouseholdDraft(draft => ({ ...draft, apartmentId: event.target.value }))}>
        <option value="">Chọn căn hộ</option>{apartments.map(value => <option key={value.id} value={value.id}>{value.apartmentNumber ?? 'Chưa cập nhật'}</option>)}</select>
        {fields.apartmentId && <p className="field-error" id="household-apartment-error">{fields.apartmentId}</p>}</div>
      <div className="field"><label htmlFor="household-note">Ghi chú (không bắt buộc)</label><textarea id="household-note" maxLength={500}
        value={householdDraft.note} aria-invalid={!!fields.note}
        onChange={event => setHouseholdDraft(draft => ({ ...draft, note: event.target.value }))} />
        {fields.note && <p className="field-error">{fields.note}</p>}</div>
      <h3>Thông tin chủ hộ (bắt buộc)</h3>
      <div className="field"><label htmlFor="head-name">Họ và tên</label><input id="head-name" value={headDraft.fullName} aria-invalid={!!fields.fullName}
        onChange={event => setHeadDraft(draft => ({ ...draft, fullName: event.target.value }))} />{fields.fullName && <p className="field-error">{fields.fullName}</p>}</div>
      <div className="field"><label htmlFor="head-dob">Ngày sinh</label><input id="head-dob" type="date" max={today} value={headDraft.dateOfBirth} aria-invalid={!!fields.dateOfBirth}
        onChange={event => setHeadDraft(draft => ({ ...draft, dateOfBirth: event.target.value }))} />{fields.dateOfBirth && <p className="field-error">{fields.dateOfBirth}</p>}</div>
      <div className="field"><label htmlFor="head-gender">Giới tính</label><select id="head-gender" value={headDraft.gender}
        onChange={event => setHeadDraft(draft => ({ ...draft, gender: event.target.value as ResidentDraft['gender'] }))}>
        <option value="UNSPECIFIED">Chưa xác định</option><option value="FEMALE">Nữ</option><option value="MALE">Nam</option><option value="OTHER">Khác</option></select></div>
      <div className="field"><label htmlFor="head-identity">CCCD chủ hộ (bắt buộc)</label><input id="head-identity" inputMode="numeric" maxLength={12} required value={headDraft.identityNumber}
        aria-invalid={!!fields.identityNumber} onChange={event => setHeadDraft(draft => ({ ...draft, identityNumber: event.target.value }))} />{fields.identityNumber && <p className="field-error">{fields.identityNumber}</p>}</div>
      <p className="field-help">Các nhân khẩu khác có thể thêm sau tại mục Quản lý.</p>
      <div className="form-actions"><button className="primary" disabled={busy}>{busy ? 'Đang lưu…' : 'Thêm hộ'}</button></div>
    </form>
  </ActionDialog>
}
