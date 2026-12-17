import { formatPeriod, formatRecordedAt, formatVnd, type PaymentHistory } from './paymentApi.ts'

function paymentReceiptStatus(status: PaymentHistory['status']) {
  if (status === 'ACTIVE') return 'Có hiệu lực'
  if (status === 'ADJUSTED') return 'Đã điều chỉnh'
  return 'Đã hủy'
}

export function PaymentReceipt({ payment, titleId }: { payment: PaymentHistory; titleId: string }) {
  const cancelled = payment.status === 'CANCELLED'
  return <article className={`payment-receipt-paper${cancelled ? ' is-cancelled' : ''}`}>
    <header className="payment-receipt-header">
      <div className="payment-receipt-brand"><span aria-hidden="true">BM</span><div><strong>BlueMoon</strong><small>QUẢN LÝ CHUNG CƯ</small></div></div>
      <p className="payment-receipt-reference">Mã giao dịch <strong>#{payment.id}</strong></p>
    </header>
    <div className="payment-receipt-title">
      <p className="eyebrow">CHỨNG TỪ THANH TOÁN</p>
      <h2 id={titleId}>BIÊN NHẬN THANH TOÁN</h2>
      <span className={`payment-status payment-status-${payment.status.toLowerCase()}`}>{paymentReceiptStatus(payment.status)}</span>
    </div>
    {cancelled && <p className="payment-receipt-cancelled">ĐÃ HỦY — KHÔNG CÓ GIÁ TRỊ XÁC NHẬN THANH TOÁN</p>}
    <dl className="payment-receipt-details">
      <div><dt>Hộ gia đình</dt><dd>{payment.householdCode}</dd></div>
      <div><dt>Chủ hộ</dt><dd>{payment.headName || 'Chưa có chủ hộ'}</dd></div>
      <div><dt>Căn hộ</dt><dd>{payment.apartmentNumber || 'Chưa cập nhật'}</dd></div>
      <div><dt>Khoản thu</dt><dd>{payment.feeName}</dd></div>
      <div><dt>Đợt thu</dt><dd>{formatPeriod(payment.periodMonth)}</dd></div>
      <div className="payment-receipt-amount"><dt>Số tiền hiệu lực</dt><dd>{formatVnd(payment.amount)}</dd></div>
      {(payment.status !== 'ACTIVE') && <div><dt>Số tiền ghi nhận ban đầu</dt><dd>{formatVnd(payment.originalAmount)}</dd></div>}
      <div><dt>Thời gian ghi nhận</dt><dd>{formatRecordedAt(payment.recordedAt)}</dd></div>
      <div><dt>Người ghi nhận</dt><dd>{payment.recorderName}</dd></div>
    </dl>
    <footer className="payment-receipt-footer">
      {cancelled
        ? 'Tài liệu này chỉ phản ánh trạng thái lịch sử của giao dịch đã hủy, không xác nhận hộ đã thanh toán.'
        : 'Biên nhận được lập từ dữ liệu giao dịch thanh toán trong hệ thống BlueMoon.'}
    </footer>
  </article>
}
