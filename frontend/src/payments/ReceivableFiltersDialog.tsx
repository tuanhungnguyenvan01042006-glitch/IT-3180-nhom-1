import type { FormEvent } from 'react'
import ActionDialog from '../fees/FeeActionDialog'
import { formatPeriod, type ReceivableFilterOptions, type ReceivableFilters } from './paymentApi.ts'

function householdOptionLabel(value: ReceivableFilterOptions['households'][number]) {
  return [
    value.code,
    value.apartmentNumber ? `Căn ${value.apartmentNumber}` : '',
    value.headName ?? '',
  ].filter(Boolean).join(' · ')
}

export function ReceivableFiltersDialog({ open, busy, draft, options, onDraftChange, onSubmit, onClear, onClose }: {
  open: boolean
  busy: boolean
  draft: ReceivableFilters
  options: ReceivableFilterOptions | null
  onDraftChange: (draft: ReceivableFilters) => void
  onSubmit: (event: FormEvent<HTMLFormElement>) => void
  onClear: () => void
  onClose: () => void
}) {
  if (!open) return null
  return <ActionDialog title="Tìm kiếm và lọc công nợ" busy={busy} onClose={onClose}>
    <form className="payment-filters" onSubmit={onSubmit}>
      <p className="payment-confirm-copy">Chọn khoản thu / đợt thu và trạng thái để tra cứu các hộ. Kết quả gồm cả công nợ còn hạn và trễ hạn.</p>
      <div className="payment-filter-grid">
        <label className="field" htmlFor="payment-search">Tìm hộ hoặc khoản thu
          <input id="payment-search" value={draft.search} maxLength={120} placeholder="Mã hộ, chủ hộ, căn hộ, khoản thu" onChange={event => onDraftChange({ ...draft, search: event.target.value })} />
        </label>
        <label className="field" htmlFor="payment-household">Hộ gia đình
          <select id="payment-household" value={draft.householdId} onChange={event => onDraftChange({ ...draft, householdId: event.target.value })}>
            <option value="">Tất cả hộ</option>
            {options?.households.map(value => <option key={value.id} value={value.id}>{householdOptionLabel(value)}</option>)}
          </select>
        </label>
        <label className="field" htmlFor="payment-period">Khoản thu / đợt thu
          <select id="payment-period" value={draft.collectionPeriodId} onChange={event => onDraftChange({ ...draft, collectionPeriodId: event.target.value, status: draft.status || 'OUTSTANDING' })}>
            <option value="">Tất cả đợt thu</option>
            {options?.collectionPeriods.map(value => <option key={value.id} value={value.id}>{value.feeName} · {value.feeTypeName} · {formatPeriod(value.periodMonth)}</option>)}
          </select>
        </label>
        <label className="field" htmlFor="payment-status">Trạng thái công nợ
          <select id="payment-status" value={draft.status} onChange={event => onDraftChange({ ...draft, status: event.target.value })}>
            <option value="">Tất cả trạng thái</option>
            <option value="OUTSTANDING">Còn nợ (chưa đóng hoặc đóng một phần)</option>
            <option value="UNPAID">Chưa thanh toán</option>
            <option value="PARTIALLY_PAID">Thanh toán một phần</option>
            <option value="PAID">Đã thanh toán</option>
          </select>
        </label>
      </div>
      <div className="payment-filter-actions">
        <button className="primary-button" type="submit" disabled={busy}>Áp dụng bộ lọc</button>
        <button className="secondary-button" type="button" disabled={busy} onClick={onClear}>Xóa bộ lọc</button>
      </div>
    </form>
  </ActionDialog>
}
