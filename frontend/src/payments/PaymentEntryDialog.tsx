import { useEffect, useRef, type FormEvent } from 'react'
import { formatPeriod, formatVnd, type Receivable } from './paymentApi.ts'

export function PaymentEntryDialog({ selected, amount, amountError, dialogError, busy, onAmountChange, onDismiss, onSubmit }: {
  selected: Receivable | null
  amount: string
  amountError: string
  dialogError: string
  busy: boolean
  onAmountChange: (amount: string) => void
  onDismiss: () => void
  onSubmit: (event: FormEvent<HTMLFormElement>) => void
}) {
  const dialog = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    if (selected) dialog.current?.showModal()
    else dialog.current?.close()
  }, [selected])

  return <dialog ref={dialog} className="payment-dialog" onCancel={event => {
    if (busy) event.preventDefault()
    else onDismiss()
  }} aria-labelledby="payment-dialog-title">
    {selected && <form onSubmit={onSubmit} noValidate>
      <p className="eyebrow">XÁC NHẬN GIAO DỊCH</p>
      <h2 id="payment-dialog-title">Ghi nhận nộp tiền</h2>
      <p className="payment-confirm-copy">Xác nhận số tiền thực nhận từ hộ gia đình trước khi lưu giao dịch.</p>
      <div className="payment-confirm-summary">
        <div><span>Hộ gia đình</span><strong>{selected.householdCode} · {selected.headName || 'Chưa có chủ hộ'}</strong></div>
        <div><span>Khoản thu</span><strong>{selected.feeName} · {formatPeriod(selected.periodMonth)}</strong></div>
        <div><span>Còn thiếu</span><strong>{formatVnd(selected.remainingAmount)}</strong></div>
      </div>
      <label className="field" htmlFor="payment-amount">Số tiền nhận (đồng)
        <input id="payment-amount" autoFocus inputMode="decimal" maxLength={20} value={amount} aria-invalid={!!amountError} aria-describedby={amountError ? 'payment-amount-error' : 'payment-amount-help'} disabled={busy} onChange={event => onAmountChange(event.target.value)} />
      </label>
      {amountError ? <p className="field-error" id="payment-amount-error">{amountError}</p> : <p className="field-hint" id="payment-amount-help">Có thể ghi nhận toàn phần hoặc một phần, không vượt quá số còn thiếu.</p>}
      {dialogError && <p className="form-error" role="alert">{dialogError}</p>}
      <div className="payment-dialog-actions">
        <button className="secondary-button" type="button" disabled={busy} onClick={onDismiss}>Hủy</button>
        <button className="primary-button" type="submit" disabled={busy}>{busy ? 'Đang ghi nhận…' : 'Xác nhận thanh toán'}</button>
      </div>
    </form>}
  </dialog>
}
