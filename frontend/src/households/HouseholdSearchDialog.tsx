import type { Dispatch, SetStateAction } from 'react'
import ActionDialog from '../fees/FeeActionDialog'
import type { HouseholdFilters } from './householdApi'

export default function HouseholdSearchDialog({ busy, filterDraft, setFilterDraft, onClose, onApply, onClear }: {
  busy: boolean
  filterDraft: HouseholdFilters
  setFilterDraft: Dispatch<SetStateAction<HouseholdFilters>>
  onClose: () => void
  onApply: () => void
  onClear: () => void
}) {
  return <ActionDialog title="Tra cứu hộ gia đình" busy={busy} onClose={onClose}>
    <form id="household-search" onSubmit={event => { event.preventDefault(); onApply() }}>
      {([['code', 'Mã hộ'], ['headName', 'Tên chủ hộ'], ['apartmentCode', 'Số căn hộ']] as const).map(([key, label]) =>
        <div className="field" key={key}><label htmlFor={`search-${key}`}>{label}</label><input id={`search-${key}`} maxLength={120}
          value={filterDraft[key]} onChange={event => setFilterDraft(draft => ({ ...draft, [key]: event.target.value }))} /></div>)}
      <div className="field"><label htmlFor="search-status">Trạng thái hộ</label><select id="search-status" value={filterDraft.status}
        onChange={event => setFilterDraft(draft => ({ ...draft, status: event.target.value }))}><option value="">Tất cả</option>
        <option value="DRAFT">Bản nháp</option><option value="ACTIVE">Đang hoạt động</option><option value="INACTIVE">Ngừng sử dụng</option></select></div>
      <div className="form-actions"><button className="primary" disabled={busy}>Tìm kiếm</button><button type="button" disabled={busy} onClick={onClear}>Xóa bộ lọc</button></div>
    </form>
  </ActionDialog>
}
