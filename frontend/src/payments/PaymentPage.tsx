import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import './payments.css'
import WorkspaceDialog from '../components/WorkspaceDialog'
import FeePage, { type FeeManagerHandle } from '../fees/FeePage'
import { PaymentEntryDialog } from './PaymentEntryDialog'
import { PaymentIcon } from './PaymentIcon'
import { PaymentReceipt } from './PaymentReceipt'
import { ReceivableFiltersDialog } from './ReceivableFiltersDialog'
import { ReceivableList } from './ReceivableList'
import UtilityPage from '../utility/UtilityPage'
import MandatoryOverview from '../statistics/MandatoryOverview'
import ParkingFeesPage from '../parking/ParkingFeesPage'
import {
  emptyPaymentHistoryFilters,
  emptyReceivableFilters,
  formatPeriod,
  formatRecordedAt,
  formatVnd,
  paymentApi,
  validPaymentAmount,
  type PaymentFeeCategory,
  type PaymentHistory,
  type PaymentHistoryFilters,
  type PaymentHistoryOptions,
  type PaymentHistoryPage,
  type Receivable,
  type ReceivableFilterOptions,
  type ReceivableFilters,
  type ReceivablePage as Page,
} from './paymentApi.ts'

function message(error: unknown) {
  return error instanceof Error ? error.message : 'Không thể thực hiện yêu cầu.'
}

export default function PaymentPage({ category = 'STANDARD', initialView = 'current' }: { category?: PaymentFeeCategory; initialView?: 'current' | 'statistics' }) {
  const utility = category === 'UTILITY'
  const parking = category === 'PARKING'
  const moduleTitle = parking ? 'Phí gửi xe' : utility ? 'Phí tiện ích' : 'Phí nội bộ'
  const feeLabel = parking ? 'phí gửi xe' : utility ? 'phí tiện ích' : 'phí nội bộ'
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
      <div><p className="eyebrow">QUẢN LÝ KHOẢN THU</p><h1 id="payments-title">{moduleTitle}</h1>
        <p>{parking ? 'Tính phí gửi xe theo xe đăng ký và theo dõi công nợ từng hộ.' : utility ? 'Tạo khoản thu điện, nước, Internet và theo dõi công nợ từng hộ.' : 'Theo dõi công nợ và ghi nhận tiền thu của từng hộ gia đình.'}</p></div>
      {(!historyOpen && !statisticsOpen) && <button type="button" className="primary-button payment-create" onClick={() => feeManager.current?.openCreate()}><PaymentIcon name="plus" />Tạo bản nháp khoản thu</button>}
    </div>
    <nav className="payment-subpages" aria-label={`Các trang con của ${feeLabel}`}>
      <button type="button" className="payment-subpage-link" aria-current={!historyOpen && !statisticsOpen ? 'page' : undefined} disabled={adjustmentBusy || receiptBusy} onClick={() => { setStatisticsOpen(false); setHistoryOpen(false); setHistoryDetail(null); setReceipt(null); setAdjustmentMode(null) }}>Công nợ và thu phí</button>
      <button type="button" className="payment-subpage-link" aria-current={historyOpen ? 'page' : undefined} onClick={() => { setStatisticsOpen(false); setHistoryOpen(true) }}>Lịch sử giao dịch</button>
      <button type="button" className="payment-subpage-link" aria-current={statisticsOpen ? 'page' : undefined} disabled={adjustmentBusy || receiptBusy} onClick={() => { setHistoryOpen(false); setStatisticsOpen(true) }}>Thống kê</button>
    </nav>
    <div className="payment-current-content" hidden={historyOpen || statisticsOpen}>
    <div className="payment-utilities" role="group" aria-label="Tra cứu và thiết lập khoản thu">
      <button type="button" onClick={() => feeManager.current?.openActive()}><span className="payment-utility-icon"><PaymentIcon name="calendar" /></span><span><strong>Danh sách khoản thu</strong></span></button>
      <button type="button" onClick={() => feeManager.current?.openTypes()}><span className="payment-utility-icon"><PaymentIcon name="settings" /></span><span><strong>{parking ? 'Đơn giá gửi xe' : utility ? 'Danh mục phí tiện ích' : 'Danh mục phí nội bộ'}</strong></span></button>
    </div>
    {notice && <p className="payment-notice" role="status">{notice}</p>}
    {optionsError && <div className="payment-alert" role="alert"><p>{optionsError}</p><button className="secondary-button" onClick={() => {
      setOptionsError('')
      paymentApi.filterOptions(undefined, category).then(setOptions).catch(cause => setOptionsError(message(cause)))
    }}>Tải lại bộ lọc</button></div>}

    {parking ? <ParkingFeesPage ref={feeManager} onUpdated={async () => { await load(); setOptions(await paymentApi.filterOptions(undefined, category)) }} /> : utility ? <UtilityPage ref={feeManager} onUpdated={async () => { await load(); setOptions(await paymentApi.filterOptions(undefined, category)) }} /> :
<FeePage mode="mandatory" ref={feeManager} onUpdated={async () => { await load(); try { setOptions(await paymentApi.filterOptions(undefined, category)); setOptionsError('') } catch (cause) { setOptionsError(message(cause)) } }} />}
    <ReceivableFiltersDialog open={filterOpen} busy={loading} draft={filterDraft} options={options} onDraftChange={setFilterDraft}
      onSubmit={applyFilters} onClose={() => setFilterOpen(false)} onClear={() => {
        setFilterDraft(emptyReceivableFilters)
        setFilters(emptyReceivableFilters)
        setPage(0)
        setOverduePage(0)
        setFilterOpen(false)
        setNotice('')
      }} />

    {filters.collectionPeriodId && <p className="payment-notice" role="status">{options?.collectionPeriods.find(item => item.id === filters.collectionPeriodId)?.feeName ?? 'Khoản thu đã chọn'} · {loading ? 'Đang cập nhật kết quả…' : error || overdueError ? 'Chưa tải đủ kết quả. Vui lòng tải lại danh sách.' : `${(data?.incompleteCount ?? 0) + (overdueData?.incompleteCount ?? 0)} hộ còn nợ theo bộ lọc (gồm còn hạn và trễ hạn).`}</p>}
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
        <div className="payment-history-toolbar"><p>Tra cứu giao dịch {feeLabel} theo hộ, khoản thu và thời gian.</p>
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
        <p className="payment-confirm-copy">Lọc giao dịch {feeLabel} theo ngày, hộ hoặc khoản thu.</p>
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
        <PaymentReceipt payment={receipt} titleId="payment-receipt-title" />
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


    <PaymentEntryDialog selected={selected} amount={amount} amountError={amountError} dialogError={dialogError} busy={busy}
      onAmountChange={value => { setAmount(value); setAmountError('') }} onDismiss={() => setSelected(null)} onSubmit={submitPayment} />
    {receipt && <div className="payment-receipt-print" aria-hidden="true"><PaymentReceipt payment={receipt} titleId="payment-receipt-print-title" /></div>}
  </section>
}
