import { useEffect, useRef, useState, type FormEvent } from 'react'
import { formatVnd, validPaymentAmount } from '../payments/paymentApi'
import { request } from '../api'
import { householdStatisticsApi, type HouseholdStatisticsOptions, type HouseholdStatisticsReport } from './householdStatisticsApi'
import { downloadExcel } from './exportReportApi'
import './householdStatistics.css'

function errorMessage(error: unknown) {
  return error instanceof Error ? error.message : 'Không thể tải thống kê theo hộ.'
}

function paymentStatusLabel(status: string) {
  if (status === 'PAID') return 'Đã thanh toán đủ'
  if (status === 'PARTIALLY_PAID') return 'Đã thanh toán một phần'
  return 'Chưa thanh toán'
}

function transactionStatusLabel(status: string) {
  if (status === 'CANCELLED') return 'Đã hủy'
  if (status === 'ADJUSTED') return 'Đã điều chỉnh'
  return 'Hiệu lực'
}

function formatRecordedAt(value: string) {
  return new Date(value).toLocaleString('vi-VN')
}

export default function HouseholdStatisticsPage() {
  const [options, setOptions] = useState<HouseholdStatisticsOptions | null>(null)
  const [householdId, setHouseholdId] = useState('')
  const [feeId, setFeeId] = useState('')
  const [draftHouseholdId, setDraftHouseholdId] = useState('')
  const [draftFeeId, setDraftFeeId] = useState('')
  const [report, setReport] = useState<HouseholdStatisticsReport | null>(null)
  const [optionsError, setOptionsError] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const [exportBusy, setExportBusy] = useState(false)
  const [exportError, setExportError] = useState('')
  const [contributionFee, setContributionFee] = useState('')
  const [contributionAmount, setContributionAmount] = useState('')
  const [contributionBusy, setContributionBusy] = useState(false)
  const [contributionMessage, setContributionMessage] = useState('')
  const contributionCommand = useRef<{ payload: string; key: string } | null>(null)
  const contributionSending = useRef(false)

  async function recordContribution(event: FormEvent) {
    event.preventDefault()
    if (contributionSending.current) return
    if (!contributionFee || !validPaymentAmount(contributionAmount, '99999999999999999.99')) {
      setContributionMessage('Chọn đợt đóng góp và nhập số tiền dương, tối đa hai chữ số thập phân.')
      return
    }
    if (!window.confirm(`Ghi nhận ${formatVnd(contributionAmount)} cho hộ ${report?.household.code}?`)) return
    const body = { feeId: contributionFee, householdId, amount: contributionAmount }
    const payload = JSON.stringify(body)
    if (contributionCommand.current?.payload !== payload) contributionCommand.current = { payload, key: crypto.randomUUID() }
    contributionSending.current = true
    setContributionBusy(true)
    setContributionMessage('')
    try {
      await request('/api/payments/contributions', 'POST', body, undefined, { 'Idempotency-Key': contributionCommand.current.key })
      contributionCommand.current = null
      setContributionAmount('')
      setReport(await householdStatisticsApi.report(householdId, feeId))
      setContributionMessage('Đã ghi nhận đóng góp. Khoản tự nguyện không phát sinh công nợ.')
    } catch (cause) { setContributionMessage(errorMessage(cause)) }
    finally { contributionSending.current = false; setContributionBusy(false) }
  }

  useEffect(() => {
    const controller = new AbortController()
    householdStatisticsApi.options(controller.signal)
      .then(value => { if (!controller.signal.aborted) setOptions(value) })
      .catch(cause => { if (!controller.signal.aborted) setOptionsError(errorMessage(cause)) })
    return () => controller.abort()
  }, [])

  useEffect(() => {
    if (!householdId) {
      return
    }
    const controller = new AbortController()
    householdStatisticsApi.report(householdId, feeId, controller.signal)
      .then(value => { if (!controller.signal.aborted) { setReport(value); setError('') } })
      .catch(cause => { if (!controller.signal.aborted) setError(errorMessage(cause)) })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [householdId, feeId])

  function applyFilters(event: FormEvent) {
    event.preventDefault()
    if (householdId === draftHouseholdId && feeId === draftFeeId) return
    setError('')
    setLoading(true)
    setReport(null)
    setHouseholdId(draftHouseholdId)
    setFeeId(draftFeeId)
  }

  function clearFilters() {
    setDraftHouseholdId('')
    setDraftFeeId('')
    setHouseholdId('')
    setFeeId('')
    setReport(null)
    setLoading(false)
    setError('')
  }

  async function exportDebt() {
    if (!householdId) {
      setExportError('Chọn hộ gia đình trước khi xuất công nợ.')
      return
    }
    setExportBusy(true)
    setExportError('')
    try {
      const query = new URLSearchParams({ householdId })
      if (feeId) query.set('feeId', feeId)
      await downloadExcel(`/api/statistics/reports/debts.xlsx?${query}`, 'blue-moon-cong-no.xlsx')
    } catch (cause) {
      setExportError(cause instanceof Error ? cause.message : 'Không thể xuất báo cáo công nợ.')
    } finally {
      setExportBusy(false)
    }
  }

  return <section className="household-statistics-page">
    <div className="page-heading">
      <div>
        <p className="eyebrow">BÁO CÁO TÀI CHÍNH</p>
        <h1>Thống kê theo hộ</h1>
        <p>Đối chiếu nghĩa vụ, số đã thu và lịch sử giao dịch của từng hộ gia đình.</p>
      </div>
      <button className="primary-button" type="button" disabled={exportBusy} onClick={() => void exportDebt()}>
        {exportBusy ? 'Đang xuất...' : 'Xuất công nợ'}
      </button>
    </div>

    {exportError && <p className="form-error" role="alert">{exportError}</p>}
    {optionsError && <p className="form-error" role="alert">{optionsError}</p>}
    {error && <p className="form-error" role="alert">{error}</p>}

    <form className="form-card household-statistics-filters" onSubmit={applyFilters}>
      <div className="household-statistics-filter-grid">
        <div className="field">
          <label htmlFor="household-statistics-household">Hộ gia đình</label>
          <select id="household-statistics-household" disabled={contributionBusy} value={draftHouseholdId} onChange={event => setDraftHouseholdId(event.target.value)} required>
            <option value="">Chọn hộ gia đình</option>
            {options?.households.map(household => <option key={household.id} value={household.id}>
              {household.code}{household.apartmentNumber ? ` · Căn hộ ${household.apartmentNumber}` : ''}
            </option>)}
          </select>
        </div>
        <div className="field">
          <label htmlFor="household-statistics-fee">Khoản thu</label>
          <select id="household-statistics-fee" disabled={contributionBusy} value={draftFeeId} onChange={event => setDraftFeeId(event.target.value)}>
            <option value="">Tất cả khoản thu</option>
            {options?.fees.map(fee => <option key={fee.id} value={fee.id}>
              {fee.name} · {fee.feeTypeName} · {fee.mandatory ? 'Bắt buộc' : 'Tự nguyện'} · {fee.periodLabel}
            </option>)}
          </select>
        </div>
      </div>
      <div className="household-statistics-filter-actions">
        <button className="secondary-button" disabled={contributionBusy} type="button" onClick={clearFilters}>Xóa bộ lọc</button>
        <button className="primary-button" disabled={contributionBusy} type="submit">Tra cứu</button>
      </div>
    </form>

    {report && <>
      <section className="form-card">
        <h2>Đóng góp tự nguyện của hộ {report.household.code}</h2>
        <p>Tổng đã đóng góp còn hiệu lực: <strong>{formatVnd(report.contributionTotal)}</strong>. Không tính vào công nợ bắt buộc.</p>
        <form className="form-stack" onSubmit={recordContribution}>
          <div className="field"><label htmlFor="contribution-fee">Đợt đóng góp</label>
            <select id="contribution-fee" required disabled={contributionBusy} value={contributionFee} onChange={e => setContributionFee(e.target.value)}>
              <option value="">Chọn đợt đã phát hành</option>
              {options?.fees.filter(f => !f.mandatory).map(f => <option key={f.id} value={f.id}>{f.name} · {f.periodLabel}</option>)}
            </select></div>
          <div className="field"><label htmlFor="contribution-amount">Số tiền đóng góp (đồng)</label>
            <input id="contribution-amount" maxLength={20} required disabled={contributionBusy} inputMode="decimal" value={contributionAmount} onChange={e => setContributionAmount(e.target.value)} /></div>
          <button className="primary-button" disabled={contributionBusy || loading}>{contributionBusy ? 'Đang ghi nhận...' : 'Ghi nhận đóng góp'}</button>
          {contributionMessage && <p role="status">{contributionMessage}</p>}
        </form>
        {report.contributions.length === 0 ? <p>Không có giao dịch đóng góp phù hợp với bộ lọc.</p> : <ul className="household-statistics-transactions">
          {report.contributions.map(c => <li key={c.id}><strong>{c.feeName}</strong> · {formatVnd(c.amount)} · {formatRecordedAt(c.recordedAt)} · {transactionStatusLabel(c.status)}</li>)}
        </ul>}
      </section>
      <div className="household-statistics-summary">
        <div className="household-statistics-summary-heading">
          <div>
            <p className="eyebrow">HỘ ĐANG TRA CỨU</p>
            <h2>{report.household.code}</h2>
            <p>{report.household.apartmentNumber ? `Căn hộ ${report.household.apartmentNumber}` : 'Chưa có số căn hộ'}</p>
          </div>
          <span className="count-badge">{report.totals.obligations.toLocaleString('vi-VN')} nghĩa vụ</span>
        </div>
        <div className="household-statistics-metrics">
          <article><span>Tổng phải đóng</span><strong>{formatVnd(report.totals.amountDue)}</strong></article>
          <article className="household-statistics-collected"><span>Đã đóng</span><strong>{formatVnd(report.totals.amountCollected)}</strong></article>
          <article className="household-statistics-outstanding"><span>Còn thiếu</span><strong>{formatVnd(report.totals.amountOutstanding)}</strong></article>
        </div>
        <div className="household-statistics-status-counts">
          <span>Đã đủ: <strong>{report.totals.paid}</strong></span>
          <span>Đóng một phần: <strong>{report.totals.partiallyPaid}</strong></span>
          <span>Chưa đóng: <strong>{report.totals.unpaid}</strong></span>
        </div>
      </div>

      <section className="form-card household-statistics-list">
        <div className="list-heading">
          <div><h2>Khoản thu và lịch sử thanh toán</h2><p>Số liệu lấy từ nghĩa vụ đã phát hành và giao dịch có sẵn; giao dịch đã hủy không tính vào tổng đã đóng.</p></div>
          <span className="count-badge">{report.items.length.toLocaleString('vi-VN')} khoản</span>
        </div>
        {loading ? <p className="household-statistics-state" role="status">Đang tải số liệu...</p>
          : report.items.length === 0 ? <p className="household-statistics-state">Không có nghĩa vụ bắt buộc đã phát hành phù hợp với bộ lọc.</p>
            : <div className="household-statistics-table-scroll">
              <table className="household-statistics-table">
                <thead><tr>
                  <th scope="col">Khoản thu / kỳ</th>
                  <th scope="col">Phải đóng</th>
                  <th scope="col">Đã đóng</th>
                  <th scope="col">Còn thiếu</th>
                  <th scope="col">Tình trạng</th>
                  <th scope="col">Lịch sử giao dịch</th>
                </tr></thead>
                <tbody>{report.items.map(item => <tr key={item.householdFeeId}>
                  <th scope="row"><strong>{item.feeName}</strong><small>{item.feeTypeName} · {item.periodLabel}</small></th>
                  <td>{formatVnd(item.amountDue)}</td>
                  <td>{formatVnd(item.amountCollected)}</td>
                  <td className={item.amountOutstanding !== '0.00' ? 'household-statistics-remaining' : ''}>{formatVnd(item.amountOutstanding)}</td>
                  <td><span className={`household-statistics-status status-${item.paymentStatus.toLowerCase()}`}>{paymentStatusLabel(item.paymentStatus)}</span></td>
                  <td>{item.payments.length === 0 ? <span className="household-statistics-no-payments">Chưa có giao dịch</span>
                    : <ul className="household-statistics-transactions">{item.payments.map(payment => <li key={payment.id}>
                      <strong>{formatVnd(payment.amount)}</strong>
                      <span>{formatRecordedAt(payment.recordedAt)}</span>
                      <span className={payment.status === 'CANCELLED' ? 'transaction-cancelled' : ''}>{transactionStatusLabel(payment.status)}</span>
                    </li>)}</ul>}
                  </td>
                </tr>)}</tbody>
              </table>
            </div>}
      </section>
    </>}
    {!report && !loading && <p className="household-statistics-placeholder">Chọn hộ gia đình để xem thống kê và lịch sử giao dịch.</p>}
  </section>
}
