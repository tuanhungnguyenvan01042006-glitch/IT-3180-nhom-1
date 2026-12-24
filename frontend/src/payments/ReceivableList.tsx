import type { ReactNode } from 'react'
import { formatPeriod, formatVnd, paymentStatusLabel, type Receivable, type ReceivablePage } from './paymentApi.ts'

export function ReceivableList({ data, page, loading, error, busy, overdue = false, onPage, onChoose, onRetry, actions }: {
  data: ReceivablePage | null; page: number; loading: boolean; error: string; busy: boolean; overdue?: boolean
  onPage: (page: number) => void; onChoose: (row: Receivable) => void; onRetry: () => void
  actions?: ReactNode
}) {
  return (
    <section className="form-card payment-list" aria-labelledby={overdue ? "overdue-title" : "receivables-title"} aria-busy={loading}>
      <div className="payment-section-title payment-list-heading">
        <div className="payment-list-summary"><div className="payment-list-title"><h2 id={overdue ? "overdue-title" : "receivables-title"}>{overdue ? "Hóa đơn trễ hạn" : "Công nợ và ghi nhận"}</h2><span className="payment-invoice-total">{loading || error ? '—' : data?.totalElements ?? 0} hóa đơn</span></div><p>{overdue ? "Các hóa đơn đã quá hạn và vẫn còn số tiền chưa thanh toán." : "Theo dõi hóa đơn còn hạn và ghi nhận thanh toán của từng hộ."}</p>{!overdue && <p className="payment-invoice-pending"><strong>{loading || error ? '—' : data?.incompleteCount ?? '—'}</strong> hóa đơn chưa hoàn thành</p>}</div>
        {actions && <div className="payment-list-tools">{actions}</div>}
      </div>
      {loading ? <p className="payment-state" role="status"><span className="spinner" /> Đang tải danh sách phải thu…</p>
        : error ? <div className="payment-alert" role="alert"><p>{error}</p><button className="secondary-button" onClick={onRetry}>Tải lại</button></div>
          : data?.items.length === 0 ? <p className="payment-state">{overdue ? "Không có hóa đơn trễ hạn phù hợp với bộ lọc." : "Không có hóa đơn còn hạn phù hợp với bộ lọc."}</p>
            : <div className="payment-table-scroll"><table className="payment-table">
              <thead><tr>
                <th scope="col">Hộ gia đình</th><th scope="col">Khoản thu · đợt thu</th>
                <th scope="col">Phải đóng</th><th scope="col">Đã đóng</th>
                <th scope="col">Còn thiếu</th><th scope="col">Trạng thái</th><th scope="col">Thao tác</th>
              </tr></thead>
              <tbody>{data?.items.map(row => <tr key={row.householdFeeId}>
                <th scope="row"><strong>{row.householdCode}</strong><small>{row.headName || 'Chưa có chủ hộ'} · Căn {row.apartmentNumber || '—'}</small></th>
                <td><strong>{row.feeName}</strong><small>{row.feeTypeName} · {formatPeriod(row.periodMonth)}{row.dueDate ? ` · Hạn ${row.dueDate.split('-').reverse().join('/')}` : ''}</small></td>
                <td>{formatVnd(row.amountDue)}</td><td>{formatVnd(row.paidAmount)}</td><td className={row.remainingAmount === '0.00' || row.remainingAmount === '0' ? 'payment-zero' : 'payment-remaining'}>{formatVnd(row.remainingAmount)}</td>
                <td>{overdue && <span className="payment-status payment-status-overdue">Trễ hạn</span>}<span className={`payment-status payment-status-${row.status.toLowerCase()}`}>{paymentStatusLabel(row.status)}</span></td>
                <td><button className="secondary-button payment-record-button" disabled={busy || row.status === 'PAID'} onClick={() => onChoose(row)}>{row.status === 'PAID' ? 'Đã hoàn tất' : 'Ghi nhận nộp'}</button></td>
              </tr>)}</tbody>
            </table></div>}
      {!loading && !error && data && data.totalPages > 1 && <nav className="payment-pagination" aria-label={overdue ? "Phân trang khoản trễ hạn" : "Phân trang danh sách còn hạn"}>
        <button className="secondary-button" onClick={() => onPage(page - 1)} disabled={page === 0 || busy}>Trang trước</button>
        <span>{page * data.size + 1}–{page * data.size + data.items.length} / {data.totalElements} hóa đơn · Trang {page + 1} / {data.totalPages}</span>
        <button className="secondary-button" onClick={() => onPage(page + 1)} disabled={page + 1 >= data.totalPages || busy}>Trang sau</button>
      </nav>}
    </section>
  )
}
