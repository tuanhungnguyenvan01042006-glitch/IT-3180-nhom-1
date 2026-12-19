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
        <div><h2 id={overdue ? "overdue-title" : "receivables-title"}>{overdue ? "Khoản thu trễ hạn" : "Công nợ và ghi nhận"}</h2><p>{overdue ? "Đã qua hạn đóng và còn thiếu tiền, bao gồm khoản đã nộp một phần." : "Theo dõi các khoản còn hạn, số tiền từng hộ đã đóng và còn thiếu. Chọn khoản thu để ghi nhận thanh toán."}</p></div>
        <div className="payment-list-tools"><span className="count-badge">{loading || error ? '—' : data?.totalElements ?? 0} khoản</span>{!overdue && <span className="payment-incomplete-count" title="Gồm khoản chưa thanh toán và thanh toán một phần còn thiếu tiền"><strong>{loading || error ? '—' : data?.incompleteCount ?? '—'}</strong> khoản chưa hoàn thành</span>}{actions}</div>
      </div>
      {loading ? <p className="payment-state" role="status"><span className="spinner" /> Đang tải danh sách phải thu…</p>
        : error ? <div className="payment-alert" role="alert"><p>{error}</p><button className="secondary-button" onClick={onRetry}>Tải lại</button></div>
          : data?.items.length === 0 ? <p className="payment-state">{overdue ? "Không có khoản trễ hạn phù hợp với bộ lọc." : "Không có khoản phải thu còn hạn phù hợp với bộ lọc."}</p>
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
        <span>{page * data.size + 1}–{page * data.size + data.items.length} / {data.totalElements} khoản · Trang {page + 1} / {data.totalPages}</span>
        <button className="secondary-button" onClick={() => onPage(page + 1)} disabled={page + 1 >= data.totalPages || busy}>Trang sau</button>
      </nav>}
    </section>
  )
}
