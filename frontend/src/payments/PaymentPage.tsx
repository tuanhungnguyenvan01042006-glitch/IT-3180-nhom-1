import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import './payments.css'
import {
  emptyPaymentHistoryFilters,
  emptyReceivableFilters,
  formatPeriod,
  formatVnd,
  paymentApi,
  paymentStatusLabel,
  validPaymentAmount,
  type PaymentHistory,
  type PaymentHistoryFilters,
  type PaymentHistoryOptions,
  type PaymentHistoryPage,
  type Receivable,
  type ReceivableFilters,
  type ReceivablePage as Page,
  type ReceivableFilterOptions,
} from './paymentApi'

function message(error: unknown) {
  return error instanceof Error ? error.message : 'Không thể thực hiện yêu cầu.'
}

function householdOptionLabel(value: ReceivableFilterOptions['households'][number]) {
  return [
    value.code,
    value.apartmentNumber ? `Căn ${value.apartmentNumber}` : '',
    value.headName ?? '',
  ].filter(Boolean).join(' · ')
}

function formatRecordedAt(value: string) {
  return new Date(value).toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' })
}

function paymentReceiptStatus(status: PaymentHistory['status']) {
  if (status === 'ACTIVE') return 'Có hiệu lực'
  if (status === 'ADJUSTED') return 'Đã điều chỉnh'
  return 'Đã hủy'
}

function PaymentReceiptContent({ payment, titleId }: { payment: PaymentHistory; titleId: string }) {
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

export default function PaymentPage() {
  const [data, setData] = useState<Page | null>(null)
  const [page, setPage] = useState(0)
  const [filterDraft, setFilterDraft] = useState<ReceivableFilters>(emptyReceivableFilters)
  const [filters, setFilters] = useState<ReceivableFilters>(emptyReceivableFilters)
  const [options, setOptions] = useState<ReceivableFilterOptions | null>(null)
  const [optionsError, setOptionsError] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [selected, setSelected] = useState<Receivable | null>(null)
  const [amount, setAmount] = useState('')
  const [amountError, setAmountError] = useState('')
  const [dialogError, setDialogError] = useState('')
  const [busy, setBusy] = useState(false)
  const [view, setView] = useState<'receivables' | 'history'>('receivables')
  const [historyData, setHistoryData] = useState<PaymentHistoryPage | null>(null)
  const [historyPage, setHistoryPage] = useState(0)
  const [historyDraft, setHistoryDraft] = useState<PaymentHistoryFilters>(emptyPaymentHistoryFilters)
  const [historyFilters, setHistoryFilters] = useState<PaymentHistoryFilters>(emptyPaymentHistoryFilters)
  const [historyOptions, setHistoryOptions] = useState<PaymentHistoryOptions | null>(null)
  const [historyLoading, setHistoryLoading] = useState(false)
  const [historyError, setHistoryError] = useState('')
  const [historyDetail, setHistoryDetail] = useState<PaymentHistory | null>(null)
  const [receipt, setReceipt] = useState<PaymentHistory | null>(null)
  const [receiptBusy, setReceiptBusy] = useState(false)
  const [receiptError, setReceiptError] = useState('')
  const [adjustmentMode, setAdjustmentMode] = useState<'ADJUST' | 'CANCEL' | null>(null)
  const [adjustmentAmount, setAdjustmentAmount] = useState('')
  const [adjustmentReason, setAdjustmentReason] = useState('')
  const [adjustmentError, setAdjustmentError] = useState('')
  const [adjustmentBusy, setAdjustmentBusy] = useState(false)
  const historyDialog = useRef<HTMLDialogElement>(null)
  const receiptDialog = useRef<HTMLDialogElement>(null)
  const adjustmentDialog = useRef<HTMLDialogElement>(null)
  const dialog = useRef<HTMLDialogElement>(null)
  const sequence = useRef(0)
  const historySequence = useRef(0)
  const submitting = useRef(false)
  const pendingRequest = useRef<{ signature: string; key: string } | null>(null)

  const load = useCallback(async (signal?: AbortSignal) => {
    if (signal?.aborted) return
    const current = ++sequence.current
    setLoading(true)
    setError('')
    try {
      const result = await paymentApi.list(page, filters, signal)
      if (current === sequence.current && !signal?.aborted) setData(result)
    } catch (cause) {
      if (current === sequence.current && !signal?.aborted) setError(message(cause))
    } finally {
      if (current === sequence.current && !signal?.aborted) setLoading(false)
    }
  }, [page, filters])

  const loadHistory = useCallback(async (signal?: AbortSignal) => {
    if (signal?.aborted) return
    const current = ++historySequence.current
    setHistoryLoading(true)
    setHistoryError('')
    try {
      const result = await paymentApi.history(historyPage, historyFilters, signal)
      if (current === historySequence.current && !signal?.aborted) setHistoryData(result)
    } catch (cause) {
      if (current === historySequence.current && !signal?.aborted) setHistoryError(message(cause))
    } finally {
      if (current === historySequence.current && !signal?.aborted) setHistoryLoading(false)
    }
  }, [historyPage, historyFilters])

  useEffect(() => {
    const controller = new AbortController()
    void Promise.resolve().then(() => load(controller.signal))
    return () => controller.abort()
  }, [load])

  useEffect(() => {
    const controller = new AbortController()
    paymentApi.filterOptions(controller.signal)
      .then(value => { if (!controller.signal.aborted) { setOptions(value); setOptionsError('') } })
      .catch(cause => { if (!controller.signal.aborted) setOptionsError(message(cause)) })
    return () => controller.abort()
  }, [])

  useEffect(() => {
    if (view !== 'history') return
    const controller = new AbortController()
    void Promise.resolve().then(() => loadHistory(controller.signal))
    return () => controller.abort()
  }, [view, loadHistory])

  useEffect(() => {
    if (view !== 'history') return
    const controller = new AbortController()
    paymentApi.historyOptions(controller.signal)
      .then(value => { if (!controller.signal.aborted) setHistoryOptions(value) })
      .catch(cause => { if (!controller.signal.aborted) setHistoryError(message(cause)) })
    return () => controller.abort()
  }, [view])

  useEffect(() => {
    if (selected) dialog.current?.showModal()
    else dialog.current?.close()
  }, [selected])

  useEffect(() => {
    if (historyDetail) historyDialog.current?.showModal()
    else historyDialog.current?.close()
  }, [historyDetail])

  useEffect(() => {
    if (receipt) receiptDialog.current?.showModal()
    else receiptDialog.current?.close()
  }, [receipt])

  useEffect(() => {
    if (adjustmentMode) adjustmentDialog.current?.showModal()
    else adjustmentDialog.current?.close()
  }, [adjustmentMode])

  function applyFilters(event: FormEvent) {
    event.preventDefault()
    setNotice('')
    setPage(0)
    setFilters({ ...filterDraft })
  }

  function choosePayment(row: Receivable) {
    setSelected(row)
    setAmount(row.remainingAmount)
    setAmountError('')
    setDialogError('')
    setNotice('')
  }

  async function submitPayment(event: FormEvent) {
    event.preventDefault()
    if (!selected || submitting.current) return
    if (!validPaymentAmount(amount, selected.remainingAmount)) {
      setAmountError('Nhập số tiền lớn hơn 0, tối đa 2 chữ số thập phân và không vượt quá số còn thiếu.')
      return
    }
    setAmountError('')
    setDialogError('')
    submitting.current = true
    setBusy(true)
    const signature = `${selected.householdFeeId}:${amount}`
    if (pendingRequest.current?.signature !== signature) {
      pendingRequest.current = { signature, key: crypto.randomUUID() }
    }
    try {
      await paymentApi.record(selected.householdFeeId, amount, pendingRequest.current.key)
      pendingRequest.current = null
      setSelected(null)
      setNotice(`Đã ghi nhận ${formatVnd(amount)} cho hộ ${selected.householdCode}.`)
      await load()
    } catch (cause) {
      setDialogError(message(cause))
    } finally {
      submitting.current = false
      setBusy(false)
    }
  }

  function openAdjustment(mode: 'ADJUST' | 'CANCEL') {
    if (!historyDetail) return
    setAdjustmentMode(mode)
    setAdjustmentAmount(historyDetail.status === 'CANCELLED' ? '' : historyDetail.amount)
    setAdjustmentReason('')
    setAdjustmentError('')
  }

  async function submitAdjustment(event: FormEvent) {
    event.preventDefault()
    if (!historyDetail || !adjustmentMode || adjustmentBusy) return
    if (!adjustmentReason.trim()) {
      setAdjustmentError('Vui lòng nhập lý do điều chỉnh hoặc hủy giao dịch.')
      return
    }
    if (adjustmentReason.trim().length > 500) {
      setAdjustmentError('Lý do không được vượt quá 500 ký tự.')
      return
    }
    if (adjustmentMode === 'ADJUST' && !/^(?:0|[1-9]\d*)(?:\.\d{1,2})?$/.test(adjustmentAmount)) {
      setAdjustmentError('Số tiền điều chỉnh phải lớn hơn 0 và có tối đa 2 chữ số thập phân.')
      return
    }
    setAdjustmentError('')
    setAdjustmentBusy(true)
    try {
      if (adjustmentMode === 'ADJUST') {
        await paymentApi.adjust(historyDetail.id, adjustmentAmount, adjustmentReason.trim())
        setNotice(`Đã điều chỉnh giao dịch #${historyDetail.id}.`)
      } else {
        await paymentApi.cancel(historyDetail.id, adjustmentReason.trim())
        setNotice(`Đã hủy giao dịch #${historyDetail.id}.`)
      }
      setAdjustmentMode(null)
      setHistoryDetail(null)
      await Promise.all([load(), loadHistory()])
    } catch (cause) {
      setAdjustmentError(message(cause))
    } finally {
      setAdjustmentBusy(false)
    }
  }

  async function openReceipt(payment: PaymentHistory) {
    if (receiptBusy) return
    setReceiptBusy(true)
    setReceiptError('')
    try {
      const current = await paymentApi.historyDetail(payment.id)
      setHistoryDetail(current)
      setReceipt(current)
    } catch (cause) {
      setReceiptError(message(cause))
    } finally {
      setReceiptBusy(false)
    }
  }

  async function printReceipt() {
    if (!receipt || receipt.status === 'CANCELLED' || receiptBusy) return
    setReceiptBusy(true)
    setReceiptError('')
    try {
      const current = await paymentApi.historyDetail(receipt.id)
      setReceipt(current)
      setHistoryDetail(current)
      if (current.status === 'CANCELLED') {
        setReceiptError('Giao dịch đã bị hủy; không thể in biên nhận thanh toán hợp lệ.')
        return
      }
      await new Promise<void>(resolve => window.requestAnimationFrame(() => resolve()))
      window.print()
    } catch (cause) {
      setReceiptError(message(cause))
    } finally {
      setReceiptBusy(false)
    }
  }

  return <section className="payments-page" aria-labelledby="payments-title">
    <div className="payment-heading">
      <div>
        <p className="eyebrow">QUẢN LÝ TÀI CHÍNH · SPRINT 04</p>
        <h1 id="payments-title">Thu phí và công nợ</h1>
        <p>Theo dõi nghĩa vụ đã phát hành và ghi nhận các lần hộ gia đình nộp tiền.</p>
      </div>
      <span className="payment-heading-mark" aria-hidden="true">₫</span>
    </div>
    <nav className="payment-tabs" aria-label="Chức năng thanh toán">
      <button type="button" className={view === 'receivables' ? 'active' : ''} aria-current={view === 'receivables' ? 'page' : undefined} onClick={() => setView('receivables')}>Công nợ và ghi nhận</button>
      <button type="button" className={view === 'history' ? 'active' : ''} aria-current={view === 'history' ? 'page' : undefined} onClick={() => setView('history')}>Lịch sử thanh toán</button>
    </nav>

    {notice && <p className="payment-notice" role="status">{notice}</p>}
    {error && <div className="payment-alert" role="alert"><p>{error}</p><button className="secondary-button" onClick={() => void load()}>Tải lại</button></div>}
    {optionsError && <div className="payment-alert" role="alert"><p>{optionsError}</p><button className="secondary-button" onClick={() => {
      setOptionsError('')
      paymentApi.filterOptions().then(setOptions).catch(cause => setOptionsError(message(cause)))
    }}>Tải lại bộ lọc</button></div>}

    {view === 'receivables' && <>
    <form className="form-card payment-filters" onSubmit={applyFilters}>
      <div className="payment-section-title"><div><h2>Tìm kiếm và lọc công nợ</h2><p>Lọc theo hộ gia đình, đợt thu hoặc tình trạng thanh toán.</p></div></div>
      <div className="payment-filter-grid">
        <label className="field" htmlFor="payment-search">Tìm hộ hoặc khoản thu
          <input id="payment-search" value={filterDraft.search} maxLength={120} placeholder="Mã hộ, chủ hộ, căn hộ, khoản thu" onChange={event => setFilterDraft({ ...filterDraft, search: event.target.value })} />
        </label>
        <label className="field" htmlFor="payment-household">Hộ gia đình
          <select id="payment-household" value={filterDraft.householdId} onChange={event => setFilterDraft({ ...filterDraft, householdId: event.target.value })}>
            <option value="">Tất cả hộ</option>
            {options?.households.map(value => <option key={value.id} value={value.id}>{householdOptionLabel(value)}</option>)}
          </select>
        </label>
        <label className="field" htmlFor="payment-period">Đợt thu
          <select id="payment-period" value={filterDraft.collectionPeriodId} onChange={event => setFilterDraft({ ...filterDraft, collectionPeriodId: event.target.value })}>
            <option value="">Tất cả đợt thu</option>
            {options?.collectionPeriods.map(value => <option key={value.id} value={value.id}>{formatPeriod(value.periodMonth)}</option>)}
          </select>
        </label>
        <label className="field" htmlFor="payment-status">Trạng thái công nợ
          <select id="payment-status" value={filterDraft.status} onChange={event => setFilterDraft({ ...filterDraft, status: event.target.value })}>
            <option value="">Tất cả trạng thái</option>
            <option value="UNPAID">Chưa thanh toán</option>
            <option value="PARTIALLY_PAID">Thanh toán một phần</option>
            <option value="PAID">Đã thanh toán</option>
          </select>
        </label>
      </div>
      <div className="payment-filter-actions">
        <button className="primary-button" type="submit" disabled={loading}>Áp dụng bộ lọc</button>
        <button className="secondary-button" type="button" disabled={loading} onClick={() => {
          setFilterDraft(emptyReceivableFilters)
          setFilters(emptyReceivableFilters)
          setPage(0)
          setNotice('')
        }}>Xóa bộ lọc</button>
      </div>
    </form>

    <section className="form-card payment-list" aria-labelledby="receivables-title" aria-busy={loading}>
      <div className="payment-section-title payment-list-heading">
        <div><h2 id="receivables-title">Danh sách phải thu</h2><p>Chỉ hiển thị nghĩa vụ bắt buộc đã phát hành; khoản tự nguyện không tính vào công nợ.</p></div>
        <span className="count-badge">{data?.totalElements ?? 0} khoản</span>
      </div>
      {loading ? <p className="payment-state" role="status"><span className="spinner" /> Đang tải danh sách phải thu…</p>
        : error ? null
          : data?.items.length === 0 ? <p className="payment-state">Không có khoản phải thu phù hợp với bộ lọc.</p>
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
                <td><span className={`payment-status payment-status-${row.status.toLowerCase()}`}>{paymentStatusLabel(row.status)}</span></td>
                <td><button className="secondary-button payment-record-button" disabled={busy || row.status === 'PAID'} onClick={() => choosePayment(row)}>{row.status === 'PAID' ? 'Đã hoàn tất' : 'Ghi nhận nộp'}</button></td>
              </tr>)}</tbody>
            </table></div>}
      {!loading && !error && data && data.totalPages > 1 && <nav className="payment-pagination" aria-label="Phân trang danh sách phải thu">
        <button className="secondary-button" onClick={() => setPage(page - 1)} disabled={page === 0 || busy}>Trang trước</button>
        <span>Trang {page + 1} / {data.totalPages}</span>
        <button className="secondary-button" onClick={() => setPage(page + 1)} disabled={page + 1 >= data.totalPages || busy}>Trang sau</button>
      </nav>}
    </section>
    </>}

    {view === 'history' && <>
      <form className="form-card payment-filters" onSubmit={event => {
        event.preventDefault()
        if (historyDraft.fromDate && historyDraft.toDate && historyDraft.toDate < historyDraft.fromDate) {
          setHistoryError('Ngày kết thúc không được trước ngày bắt đầu.')
          return
        }
        setHistoryError('')
        setHistoryPage(0)
        setHistoryFilters({ ...historyDraft })
      }}>
        <div className="payment-section-title"><div><h2>Tìm kiếm lịch sử thanh toán</h2><p>Lọc theo khoảng thời gian, hộ gia đình hoặc khoản thu.</p></div></div>
        <div className="payment-filter-grid history-filter-grid">
          <label className="field" htmlFor="history-from">Từ ngày
            <input id="history-from" type="date" value={historyDraft.fromDate} onChange={event => setHistoryDraft({ ...historyDraft, fromDate: event.target.value })} />
          </label>
          <label className="field" htmlFor="history-to">Đến ngày
            <input id="history-to" type="date" value={historyDraft.toDate} onChange={event => setHistoryDraft({ ...historyDraft, toDate: event.target.value })} />
          </label>
          <label className="field" htmlFor="history-household">Hộ gia đình
            <select id="history-household" value={historyDraft.householdId} onChange={event => setHistoryDraft({ ...historyDraft, householdId: event.target.value })}>
              <option value="">Tất cả hộ</option>
              {historyOptions?.households.map(value => <option key={value.id} value={value.id}>{[value.code, value.apartmentNumber ? `Căn ${value.apartmentNumber}` : '', value.headName ?? ''].filter(Boolean).join(' · ')}</option>)}
            </select>
          </label>
          <label className="field" htmlFor="history-fee">Khoản thu
            <select id="history-fee" value={historyDraft.feeId} onChange={event => setHistoryDraft({ ...historyDraft, feeId: event.target.value })}>
              <option value="">Tất cả khoản thu</option>
              {historyOptions?.fees.map(value => <option key={value.id} value={value.id}>{value.name} · {formatPeriod(value.periodMonth)}</option>)}
            </select>
          </label>
        </div>
        <div className="payment-filter-actions">
          <label className="field history-sort" htmlFor="history-sort">Sắp xếp
            <select id="history-sort" value={historyDraft.sort} onChange={event => setHistoryDraft({ ...historyDraft, sort: event.target.value })}>
              <option value="recordedAt,desc">Thời gian mới nhất</option>
              <option value="recordedAt,asc">Thời gian cũ nhất</option>
              <option value="amount,desc">Số tiền cao nhất</option>
              <option value="amount,asc">Số tiền thấp nhất</option>
            </select>
          </label>
          <button className="primary-button" type="submit" disabled={historyLoading}>Áp dụng bộ lọc</button>
          <button className="secondary-button" type="button" disabled={historyLoading} onClick={() => {
            setHistoryDraft(emptyPaymentHistoryFilters)
            setHistoryFilters(emptyPaymentHistoryFilters)
            setHistoryPage(0)
            setHistoryError('')
          }}>Xóa bộ lọc</button>
        </div>
      </form>

      <section className="form-card payment-list" aria-labelledby="history-title" aria-busy={historyLoading}>
        <div className="payment-section-title payment-list-heading">
          <div><h2 id="history-title">Lịch sử giao dịch</h2><p>Đối chiếu mã giao dịch, hộ gia đình, khoản thu, số tiền và người ghi nhận.</p></div>
          <span className="count-badge">{historyData?.totalElements ?? 0} giao dịch</span>
        </div>
        {historyError && <div className="payment-alert" role="alert"><p>{historyError}</p><button className="secondary-button" onClick={() => void loadHistory()}>Tải lại</button></div>}
        {historyLoading ? <p className="payment-state" role="status"><span className="spinner" /> Đang tải lịch sử thanh toán…</p>
          : historyError ? null
            : historyData?.items.length === 0 ? <p className="payment-state">Không có giao dịch phù hợp với bộ lọc.</p>
              : <div className="payment-table-scroll"><table className="payment-table history-table">
                <thead><tr>
                  <th scope="col">Mã giao dịch</th><th scope="col">Hộ gia đình</th><th scope="col">Khoản thu</th>
                  <th scope="col">Số tiền</th><th scope="col">Trạng thái</th><th scope="col">Thời gian</th><th scope="col">Người ghi nhận</th><th scope="col">Chi tiết</th>
                </tr></thead>
                <tbody>{historyData?.items.map(row => <tr key={row.id}>
                  <th scope="row"><strong>#{row.id}</strong></th>
                  <td><strong>{row.householdCode}</strong><small>{row.headName || 'Chưa có chủ hộ'} · Căn {row.apartmentNumber || '—'}</small></td>
                  <td><strong>{row.feeName}</strong><small>{row.feeTypeName} · {formatPeriod(row.periodMonth)}</small></td>
                  <td className={row.status === 'CANCELLED' ? 'payment-remaining' : 'payment-zero'}>{formatVnd(row.amount)}</td>
                  <td><span className={`payment-status payment-status-${row.status.toLowerCase()}`}>{row.status === 'ACTIVE' ? 'Hiệu lực' : row.status === 'ADJUSTED' ? 'Đã điều chỉnh' : 'Đã hủy'}</span></td>
                  <td>{formatRecordedAt(row.recordedAt)}</td>
                  <td>{row.recorderName}</td>
                  <td><button className="secondary-button payment-record-button" onClick={() => setHistoryDetail(row)}>Xem chi tiết</button></td>
                </tr>)}</tbody>
              </table></div>}
        {!historyLoading && !historyError && historyData && historyData.totalPages > 1 && <nav className="payment-pagination" aria-label="Phân trang lịch sử thanh toán">
          <button className="secondary-button" onClick={() => setHistoryPage(historyPage - 1)} disabled={historyPage === 0}>Trang trước</button>
          <span>Trang {historyPage + 1} / {historyData.totalPages}</span>
          <button className="secondary-button" onClick={() => setHistoryPage(historyPage + 1)} disabled={historyPage + 1 >= historyData.totalPages}>Trang sau</button>
        </nav>}
      </section>
    </>}

    <dialog ref={dialog} className="payment-dialog" onCancel={event => {
      if (busy) event.preventDefault()
      else setSelected(null)
    }} aria-labelledby="payment-dialog-title">
      {selected && <form onSubmit={submitPayment} noValidate>
        <p className="eyebrow">XÁC NHẬN GIAO DỊCH</p>
        <h2 id="payment-dialog-title">Ghi nhận nộp tiền</h2>
        <p className="payment-confirm-copy">Xác nhận số tiền thực nhận từ hộ gia đình trước khi lưu giao dịch.</p>
        <div className="payment-confirm-summary">
          <div><span>Hộ gia đình</span><strong>{selected.householdCode} · {selected.headName || 'Chưa có chủ hộ'}</strong></div>
          <div><span>Khoản thu</span><strong>{selected.feeName} · {formatPeriod(selected.periodMonth)}</strong></div>
          <div><span>Còn thiếu</span><strong>{formatVnd(selected.remainingAmount)}</strong></div>
        </div>
        <label className="field" htmlFor="payment-amount">Số tiền nhận (đồng)
          <input id="payment-amount" autoFocus inputMode="decimal" maxLength={20} value={amount} aria-invalid={!!amountError} aria-describedby={amountError ? 'payment-amount-error' : 'payment-amount-help'} disabled={busy} onChange={event => { setAmount(event.target.value); setAmountError('') }} />
        </label>
        {amountError ? <p className="field-error" id="payment-amount-error">{amountError}</p> : <p className="field-hint" id="payment-amount-help">Có thể ghi nhận toàn phần hoặc một phần, không vượt quá số còn thiếu.</p>}
        {dialogError && <p className="form-error" role="alert">{dialogError}</p>}
        <div className="payment-dialog-actions">
          <button className="secondary-button" type="button" disabled={busy} onClick={() => setSelected(null)}>Hủy</button>
          <button className="primary-button" type="submit" disabled={busy}>{busy ? 'Đang ghi nhận…' : 'Xác nhận thanh toán'}</button>
        </div>
      </form>}
    </dialog>
    <dialog ref={historyDialog} className="payment-dialog" onCancel={() => setHistoryDetail(null)} aria-labelledby="history-detail-title">
      {historyDetail && <div>
        <p className="eyebrow">CHI TIẾT GIAO DỊCH</p>
        <h2 id="history-detail-title">Giao dịch #{historyDetail.id}</h2>
        <div className="payment-confirm-summary">
          <div><span>Mã giao dịch</span><strong>#{historyDetail.id}</strong></div>
          <div><span>Hộ gia đình</span><strong>{historyDetail.householdCode} · {historyDetail.headName || 'Chưa có chủ hộ'} · Căn {historyDetail.apartmentNumber || '—'}</strong></div>
          <div><span>Khoản thu</span><strong>{historyDetail.feeName} · {formatPeriod(historyDetail.periodMonth)}</strong></div>
          <div><span>Loại phí</span><strong>{historyDetail.feeTypeName}</strong></div>
          <div><span>Số tiền</span><strong>{formatVnd(historyDetail.amount)}</strong></div>
          <div><span>Số tiền gốc</span><strong>{formatVnd(historyDetail.originalAmount)}</strong></div>
          <div><span>Trạng thái</span><strong>{historyDetail.status === 'ACTIVE' ? 'Hiệu lực' : historyDetail.status === 'ADJUSTED' ? 'Đã điều chỉnh' : 'Đã hủy'}</strong></div>
          <div><span>Thời gian ghi nhận</span><strong>{formatRecordedAt(historyDetail.recordedAt)}</strong></div>
          <div><span>Người ghi nhận</span><strong>{historyDetail.recorderName} (ID {historyDetail.recordedBy})</strong></div>
          {historyDetail.adjustedAt && <div><span>Lần điều chỉnh gần nhất</span><strong>{new Date(historyDetail.adjustedAt).toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' })}{historyDetail.adjusterName ? ` · ${historyDetail.adjusterName}` : ''}</strong></div>}
        </div>
        <div className="payment-dialog-actions">
          <button className="secondary-button" type="button" onClick={() => setHistoryDetail(null)}>Đóng</button>
          <button className="secondary-button" type="button" disabled={receiptBusy} onClick={() => void openReceipt(historyDetail)}>{receiptBusy ? 'Đang tải biên nhận…' : 'Xem trước biên nhận'}</button>
          {receiptError && <p className="field-error" role="alert">{receiptError}</p>}
          {historyDetail.status !== 'CANCELLED' && <button className="secondary-button" type="button" onClick={() => openAdjustment('ADJUST')}>Điều chỉnh số tiền</button>}
          {historyDetail.status !== 'CANCELLED' && <button className="danger-button" type="button" onClick={() => openAdjustment('CANCEL')}>Hủy giao dịch</button>}
        </div>
      </div>}
    </dialog>
    <dialog ref={receiptDialog} className="payment-dialog payment-receipt-dialog" onCancel={event => {
      event.preventDefault()
      setReceipt(null)
    }} aria-labelledby="payment-receipt-title">
      {receipt && <>
        <PaymentReceiptContent payment={receipt} titleId="payment-receipt-title" />
        {receipt.status === 'CANCELLED' && <p className="payment-receipt-warning" role="status">Giao dịch đã hủy không thể được in như một biên nhận thanh toán hợp lệ.</p>}
        {receiptError && <p className="field-error" role="alert">{receiptError}</p>}
        <div className="payment-dialog-actions payment-receipt-actions">
          <button className="secondary-button" type="button" onClick={() => { setReceipt(null); setReceiptError('') }}>Đóng</button>
          <button className="primary-button" type="button" disabled={receiptBusy || receipt.status === 'CANCELLED'} onClick={() => void printReceipt()}>{receiptBusy ? 'Đang kiểm tra giao dịch…' : 'In biên nhận'}</button>
        </div>
      </>}
    </dialog>
    {receipt && <div className="payment-receipt-print" aria-hidden="true"><PaymentReceiptContent payment={receipt} titleId="payment-receipt-print-title" /></div>}
    <dialog ref={adjustmentDialog} className="payment-dialog" onCancel={event => {
      if (adjustmentBusy) event.preventDefault()
      else setAdjustmentMode(null)
    }} aria-labelledby="adjustment-dialog-title">
      {adjustmentMode && historyDetail && <form onSubmit={submitAdjustment} noValidate>
        <p className="eyebrow">{adjustmentMode === 'ADJUST' ? 'ĐIỀU CHỈNH GIAO DỊCH' : 'HỦY GIAO DỊCH'}</p>
        <h2 id="adjustment-dialog-title">{adjustmentMode === 'ADJUST' ? `Điều chỉnh giao dịch #${historyDetail.id}` : `Hủy giao dịch #${historyDetail.id}`}</h2>
        <p className="payment-confirm-copy">Thao tác có hậu quả tài chính. Giao dịch gốc và lịch sử trước/sau sẽ được giữ lại trong audit log.</p>
        {adjustmentMode === 'ADJUST' && <label className="field" htmlFor="adjustment-amount">Số tiền mới (đồng)
          <input id="adjustment-amount" autoFocus inputMode="decimal" maxLength={20} value={adjustmentAmount} disabled={adjustmentBusy} onChange={event => setAdjustmentAmount(event.target.value)} />
        </label>}
        <label className="field" htmlFor="adjustment-reason">Lý do {adjustmentMode === 'ADJUST' ? 'điều chỉnh' : 'hủy'} <span aria-hidden="true">*</span>
          <textarea id="adjustment-reason" rows={4} maxLength={500} value={adjustmentReason} disabled={adjustmentBusy} onChange={event => setAdjustmentReason(event.target.value)} />
        </label>
        {adjustmentError && <p className="form-error" role="alert">{adjustmentError}</p>}
        <div className="payment-dialog-actions">
          <button className="secondary-button" type="button" disabled={adjustmentBusy} onClick={() => setAdjustmentMode(null)}>Quay lại</button>
          <button className={adjustmentMode === 'CANCEL' ? 'danger-button' : 'primary-button'} type="submit" disabled={adjustmentBusy}>{adjustmentBusy ? 'Đang xử lý…' : adjustmentMode === 'ADJUST' ? 'Xác nhận điều chỉnh' : 'Xác nhận hủy'}</button>
        </div>
      </form>}
    </dialog>
  </section>
}
