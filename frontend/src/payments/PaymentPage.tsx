import { useCallback, useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react'
import './payments.css'
import ActionDialog from '../fees/FeeActionDialog'
import WorkspaceDialog from '../components/WorkspaceDialog'
import FeePage, { type FeeManagerHandle } from '../fees/FeePage'
import UtilityPage from '../utility/UtilityPage'
import MandatoryOverview from '../statistics/MandatoryOverview'
import ParkingFeesPage from '../parking/ParkingFeesPage'
import {
  emptyPaymentHistoryFilters,
  emptyReceivableFilters,
  formatPeriod,
  formatVnd,
  paymentApi,
  paymentStatusLabel,
  validPaymentAmount,
  type PaymentFeeCategory,
  type PaymentHistory,
  type PaymentHistoryFilters,
  type PaymentHistoryOptions,
  type PaymentHistoryPage,
  type Receivable,
  type ReceivableFilters,
  type ReceivablePage as Page,
  type ReceivableFilterOptions,
} from './paymentApi'

function PaymentIcon({ name }: { name: 'plus' | 'calendar' | 'history' | 'settings' | 'search' | 'arrow' }) {
  const paths = {
    plus: <path d="M12 5v14M5 12h14" />,
    calendar: <><rect x="3" y="5" width="18" height="16" rx="2"/><path d="M16 3v4M8 3v4M3 11h18m-12 5 2 2 4-4"/></>,
    history: <><path d="M3 11a9 9 0 1 1 3 8M3 4v7h7"/><path d="M12 7v5l3 2"/></>,
    settings: <><path d="M4 6h16M4 12h16M4 18h16"/><circle cx="8" cy="6" r="2" fill="white"/><circle cx="16" cy="12" r="2" fill="white"/><circle cx="9" cy="18" r="2" fill="white"/></>,
    search: <><circle cx="10.5" cy="10.5" r="6.5"/><path d="m16 16 4 4"/></>,
    arrow: <path d="m9 5 7 7-7 7" />,
  }
  return <svg aria-hidden="true" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round">{paths[name]}</svg>
}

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

function ReceivableList({ data, page, loading, error, busy, overdue = false, onPage, onChoose, onRetry, actions }: {
  data: Page | null; page: number; loading: boolean; error: string; busy: boolean; overdue?: boolean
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

export default function PaymentPage({ category = 'STANDARD', initialView = 'current', initialParkingOpen = false }: { category?: PaymentFeeCategory; initialView?: 'current' | 'statistics'; initialParkingOpen?: boolean }) {
  const utility = category === 'UTILITY'
  const [parkingOpen,setParkingOpen] = useState(category === 'UTILITY' && initialParkingOpen)
  const [data, setData] = useState<Page | null>(null)
  const [page, setPage] = useState(0)
  const [overduePage, setOverduePage] = useState(0)
  const [overdueData, setOverdueData] = useState<Page | null>(null)
  const [overdueError, setOverdueError] = useState('')
  const [filterOpen, setFilterOpen] = useState(false)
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
  const [historyOpen, setHistoryOpen] = useState(false)
  const [statisticsOpen, setStatisticsOpen] = useState(initialView === 'statistics')
  const [historyFilterOpen, setHistoryFilterOpen] = useState(false)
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
  const dialog = useRef<HTMLDialogElement>(null)
  const feeManager = useRef<FeeManagerHandle>(null)
  const historyFilterButton = useRef<HTMLButtonElement>(null)
  const sequence = useRef(0)
  const historySequence = useRef(0)
  const submitting = useRef(false)
  const pendingRequest = useRef<{ signature: string; key: string } | null>(null)

  const load = useCallback(async (signal?: AbortSignal) => {
    if (signal?.aborted) return
    const current = ++sequence.current
    setLoading(true)
    setError('')
    setOverdueError('')
    const [active, overdue] = await Promise.allSettled([
      paymentApi.list(page, filters, signal, 'ACTIVE', category),
      paymentApi.list(overduePage, filters, signal, 'OVERDUE', category),
    ])
    if (current !== sequence.current || signal?.aborted) return
    if (active.status === 'fulfilled') {
      setData(active.value)
      if (page >= active.value.totalPages && page > 0) setPage(Math.max(0, active.value.totalPages - 1))
    } else setError(message(active.reason))
    if (overdue.status === 'fulfilled') {
      setOverdueData(overdue.value)
      if (overduePage >= overdue.value.totalPages && overduePage > 0) setOverduePage(Math.max(0, overdue.value.totalPages - 1))
    } else setOverdueError(message(overdue.reason))
    setLoading(false)
  }, [page, overduePage, filters, category])

  const loadHistory = useCallback(async (signal?: AbortSignal) => {
    if (signal?.aborted) return
    const current = ++historySequence.current
    setHistoryLoading(true)
    setHistoryError('')
    try {
      const result = await paymentApi.history(historyPage, historyFilters, signal, category)
      if (current === historySequence.current && !signal?.aborted) setHistoryData(result)
    } catch (cause) {
      if (current === historySequence.current && !signal?.aborted) setHistoryError(message(cause))
    } finally {
      if (current === historySequence.current && !signal?.aborted) setHistoryLoading(false)
    }
  }, [historyPage, historyFilters, category])

  useEffect(() => {
    const controller = new AbortController()
    void Promise.resolve().then(() => load(controller.signal))
    return () => controller.abort()
  }, [load])

  useEffect(() => {
    const controller = new AbortController()
    paymentApi.filterOptions(controller.signal, category)
      .then(value => { if (!controller.signal.aborted) { setOptions(value); setOptionsError('') } })
      .catch(cause => { if (!controller.signal.aborted) setOptionsError(message(cause)) })
    return () => controller.abort()
  }, [category])

  useEffect(() => {
    if (!historyOpen) return
    const controller = new AbortController()
    void Promise.resolve().then(() => loadHistory(controller.signal))
    return () => controller.abort()
  }, [historyOpen, loadHistory])

  useEffect(() => {
    if (!historyOpen) return
    const controller = new AbortController()
    paymentApi.historyOptions(controller.signal, category)
      .then(value => { if (!controller.signal.aborted) setHistoryOptions(value) })
      .catch(cause => { if (!controller.signal.aborted) setHistoryError(message(cause)) })
    return () => controller.abort()
  }, [historyOpen, category])

  useEffect(() => {
    if (selected) dialog.current?.showModal()
    else dialog.current?.close()
  }, [selected])

  function applyFilters(event: FormEvent) {
    event.preventDefault()
    setNotice('')
    setPage(0)
    setOverduePage(0)
    setFilterOpen(false)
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

  return <section className="payments-page payments-internal" aria-labelledby="payments-title">
    <div className="payment-heading">
      <div><p className="eyebrow">QUẢN LÝ KHOẢN THU</p><h1 id="payments-title">{utility ? 'Phí tiện ích' : 'Phí nội bộ'}</h1>
        <p>{utility ? 'Tạo khoản thu điện, nước, Internet và theo dõi công nợ từng hộ.' : 'Theo dõi công nợ và ghi nhận tiền thu của từng hộ gia đình.'}</p></div>
      {(!historyOpen && !statisticsOpen) && <button type="button" className="primary-button payment-create" onClick={() => feeManager.current?.openCreate()}><PaymentIcon name="plus" />Tạo khoản thu tháng</button>}
    </div>
    <nav className="payment-subpages" aria-label={utility ? 'Các trang con của phí tiện ích' : 'Các trang con của phí nội bộ'}>
      <button type="button" className="payment-subpage-link" aria-current={!historyOpen && !statisticsOpen ? 'page' : undefined} disabled={adjustmentBusy || receiptBusy} onClick={() => { setStatisticsOpen(false); setHistoryOpen(false); setHistoryDetail(null); setReceipt(null); setAdjustmentMode(null) }}>Công nợ và thu phí</button>
      <button type="button" className="payment-subpage-link" aria-current={historyOpen ? 'page' : undefined} onClick={() => { setStatisticsOpen(false); setHistoryOpen(true) }}>Lịch sử giao dịch</button>
      <button type="button" className="payment-subpage-link" aria-current={statisticsOpen ? 'page' : undefined} disabled={adjustmentBusy || receiptBusy} onClick={() => { setHistoryOpen(false); setStatisticsOpen(true) }}>Thống kê</button>
    </nav>
    <div className="payment-current-content" hidden={historyOpen || statisticsOpen}>
    <div className="payment-utilities" role="group" aria-label="Tra cứu và thiết lập khoản thu">
      <button type="button" onClick={() => feeManager.current?.openActive()}><span className="payment-utility-icon"><PaymentIcon name="calendar" /></span><span><strong>Danh sách khoản thu trong tháng</strong></span></button>
      <button type="button" onClick={() => feeManager.current?.openTypes()}><span className="payment-utility-icon"><PaymentIcon name="settings" /></span><span><strong>{utility ? 'Danh mục phí tiện ích' : 'Danh mục phí nội bộ'}</strong></span></button>
      {utility && <button type="button" onClick={() => setParkingOpen(true)}><span className="payment-utility-icon"><PaymentIcon name="calendar" /></span><span><strong>Phát hành phí gửi xe</strong></span></button>}
    </div>
    {notice && <p className="payment-notice" role="status">{notice}</p>}
    {optionsError && <div className="payment-alert" role="alert"><p>{optionsError}</p><button className="secondary-button" onClick={() => {
      setOptionsError('')
      paymentApi.filterOptions(undefined, category).then(setOptions).catch(cause => setOptionsError(message(cause)))
    }}>Tải lại bộ lọc</button></div>}

    {parkingOpen && <WorkspaceDialog title="Phí gửi xe" busy={false} onClose={() => { setParkingOpen(false); void load(); void paymentApi.filterOptions(undefined, category).then(setOptions).catch(cause => setOptionsError(message(cause))) }}><ParkingFeesPage /></WorkspaceDialog>}
    {utility ? <UtilityPage ref={feeManager} onUpdated={async () => { await load(); setOptions(await paymentApi.filterOptions(undefined, category)) }} /> :
<FeePage mode="mandatory" ref={feeManager} onUpdated={async () => { await load(); try { setOptions(await paymentApi.filterOptions(undefined, category)); setOptionsError('') } catch (cause) { setOptionsError(message(cause)) } }} />}
    {filterOpen && <ActionDialog title="Tìm kiếm và lọc công nợ" busy={loading} onClose={() => setFilterOpen(false)}>
    <form className="payment-filters" onSubmit={applyFilters}>
      <p className="payment-confirm-copy">Áp dụng cho cả danh sách còn hạn và trễ hạn.</p>
      <div className="payment-filter-grid">
        <label className="field" htmlFor="payment-type">Loại phí
          <select id="payment-type" value={filterDraft.feeTypeId} onChange={event => setFilterDraft({ ...filterDraft, feeTypeId: event.target.value })}>
            <option value="">Tất cả loại phí</option>
            {options?.feeTypes?.map(value => <option key={value.id} value={value.id}>{value.name}</option>)}
          </select>
        </label>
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
          setOverduePage(0)
          setFilterOpen(false)
          setNotice('')
        }}>Xóa bộ lọc</button>
      </div>
    </form></ActionDialog>}

    <ReceivableList data={data} page={page} loading={loading} error={error} busy={busy} onPage={setPage} onChoose={choosePayment} onRetry={() => void load()}
      actions={<button type="button" className="secondary-button payment-search-button" onClick={() => { setFilterDraft({ ...filters }); setFilterOpen(true) }}><PaymentIcon name="search" />Tìm kiếm và bộ lọc{Object.values(filters).some(Boolean) && <span className="payment-filter-dot" aria-label="Đang áp dụng bộ lọc" />}</button>} />
    <ReceivableList data={overdueData} page={overduePage} loading={loading} error={overdueError} busy={busy} overdue onPage={setOverduePage} onChoose={choosePayment} onRetry={() => void load()} />
    </div>
    {statisticsOpen && <MandatoryOverview embedded category={category} />}
    {historyOpen && <WorkspaceDialog inline title={receipt ? 'Biên nhận thanh toán' : adjustmentMode ? (adjustmentMode === 'ADJUST' ? 'Điều chỉnh giao dịch' : 'Hủy giao dịch') : historyDetail ? `Giao dịch #${historyDetail.id}` : 'Lịch sử giao dịch'}
      step={receipt ? 'receipt' : adjustmentMode || historyDetail?.id || null} busy={adjustmentBusy || receiptBusy}
      backLabel={receipt || adjustmentMode ? 'Chi tiết giao dịch' : 'Lịch sử giao dịch'}
      onBack={() => { if (receipt) { setReceipt(null); setReceiptError('') } else if (adjustmentMode) setAdjustmentMode(null); else setHistoryDetail(null) }}
      onClose={() => { setHistoryOpen(false); setHistoryDetail(null); setReceipt(null); setReceiptError(''); setAdjustmentMode(null) }}>
      <div hidden={!!historyDetail} className="payment-history-content">
        <div className="payment-history-toolbar"><p>Tra cứu giao dịch {utility ? 'phí tiện ích' : 'phí nội bộ'} theo hộ, khoản thu và thời gian.</p>
          <button type="button" className="secondary-button payment-search-button" ref={historyFilterButton} aria-expanded={historyFilterOpen} aria-controls="history-filter-panel" onClick={() => { setHistoryDraft({ ...historyFilters }); setHistoryFilterOpen(open => !open) }}><PaymentIcon name="search" />Tìm kiếm và bộ lọc</button></div>
        <div id="history-filter-panel">{historyFilterOpen &&
      <form className="payment-filters payment-history-filters" onSubmit={event => {
        event.preventDefault()
        if (historyDraft.fromDate && historyDraft.toDate && historyDraft.toDate < historyDraft.fromDate) {
          setHistoryError('Ngày kết thúc không được trước ngày bắt đầu.')
          return
        }
        setHistoryError('')
        setHistoryPage(0)
        setHistoryFilters({ ...historyDraft })
        setHistoryFilterOpen(false); historyFilterButton.current?.focus()
      }}>
        <p className="payment-confirm-copy">Lọc giao dịch {utility ? 'phí tiện ích' : 'phí nội bộ'} theo ngày, hộ hoặc khoản thu.</p>
        {historyError && <p className="form-error" role="alert">{historyError}</p>}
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
            setHistoryFilterOpen(false); historyFilterButton.current?.focus()
          }}>Xóa bộ lọc</button>
        </div>
      </form>}

        </div>
      <section className="form-card payment-list" aria-labelledby="history-title" aria-busy={historyLoading}>
        <div className="payment-section-title payment-list-heading">
          <div><h2 id="history-title">Giao dịch đã ghi nhận</h2></div>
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
      </div>
      {historyDetail && !receipt && !adjustmentMode && <div className="payment-step-content">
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
          <button className="secondary-button" type="button" onClick={() => setHistoryDetail(null)}>Quay lại lịch sử</button>
          <button className="secondary-button" type="button" disabled={receiptBusy} onClick={() => void openReceipt(historyDetail)}>{receiptBusy ? 'Đang tải biên nhận…' : 'Xem trước biên nhận'}</button>
          {receiptError && <p className="field-error" role="alert">{receiptError}</p>}
          {historyDetail.status !== 'CANCELLED' && <button className="secondary-button" type="button" onClick={() => openAdjustment('ADJUST')}>Điều chỉnh số tiền</button>}
          {historyDetail.status !== 'CANCELLED' && <button className="danger-button" type="button" onClick={() => openAdjustment('CANCEL')}>Hủy giao dịch</button>}
        </div>
      </div>}
      {receipt && <div className="payment-step-content payment-receipt-step">
        <PaymentReceiptContent payment={receipt} titleId="payment-receipt-title" />
        {receipt.status === 'CANCELLED' && <p className="payment-receipt-warning" role="status">Giao dịch đã hủy không thể được in như một biên nhận thanh toán hợp lệ.</p>}
        {receiptError && <p className="field-error" role="alert">{receiptError}</p>}
        <div className="payment-dialog-actions payment-receipt-actions">
          <button className="secondary-button" type="button" onClick={() => { setReceipt(null); setReceiptError('') }}>Quay lại giao dịch</button>
          <button className="primary-button" type="button" disabled={receiptBusy || receipt.status === 'CANCELLED'} onClick={() => void printReceipt()}>{receiptBusy ? 'Đang kiểm tra giao dịch…' : 'In biên nhận'}</button>
        </div>
      </div>}
      {adjustmentMode && historyDetail && <form className="payment-step-content payment-dialog-form" onSubmit={submitAdjustment} noValidate>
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
    </WorkspaceDialog>}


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
    {receipt && <div className="payment-receipt-print" aria-hidden="true"><PaymentReceiptContent payment={receipt} titleId="payment-receipt-print-title" /></div>}
  </section>
}
