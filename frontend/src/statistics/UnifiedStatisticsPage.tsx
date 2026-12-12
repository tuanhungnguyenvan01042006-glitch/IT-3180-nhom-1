import { useEffect, useRef, useState } from 'react'
import WorkspaceDialog from '../components/WorkspaceDialog'
import { formatPeriod, formatVnd, paymentStatusLabel } from '../payments/paymentApi'
import { feeStatisticsApi, type FeeStatisticsItem, type FeeStatisticsReport } from './feeStatisticsApi'
import { householdStatisticsApi, type HouseholdStatisticsOptions, type HouseholdStatisticsReport } from './householdStatisticsApi'
import { type TimeStatisticsGroupBy, type TimeStatisticsReport, timeStatisticsApi } from './timeStatisticsApi'
import { downloadExcel } from './exportReportApi'
import './unifiedStatistics.css'

type Filters = { mandatory: 'true' | 'false'; feeTypeId: string; collectionPeriodId: string; householdId: string }
type Transaction = { id: string; amount: string; recordedAt: string; status: string }
type Obligation = HouseholdStatisticsReport['items'][number]
type ReportRow = { fee: FeeStatisticsItem; received: string | null; obligation?: Obligation; transactions?: Transaction[] }
const defaultFilters: Filters = { mandatory: 'true', feeTypeId: '', collectionPeriodId: '', householdId: '' }
const pageSize = 8
const describeError = (error: unknown) => error instanceof Error ? error.message : 'Vui lòng thử lại.'
const formatDay = (value: string) => value.split('-').reverse().join('/')
const localDate = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' })
const transactionDate = new Intl.DateTimeFormat('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', dateStyle: 'short', timeStyle: 'short' })

function minorUnits(value: string) {
  const [whole, fraction = ''] = value.split('.')
  return BigInt(whole) * 100n + BigInt(fraction.padEnd(2, '0'))
}

function sumMoney(amounts: string[]) {
  const sum = amounts.reduce((total, amount) => total + minorUnits(amount), 0n)
  return `${sum / 100n}.${String(sum % 100n).padStart(2, '0')}`
}

function getReportRows(report: FeeStatisticsReport, household: HouseholdStatisticsReport | null, mandatory: boolean): ReportRow[] {
  if (!household) return report.items.map(fee => ({ fee, received: fee.amountCollected }))
  const fees = new Map(report.items.map(fee => [fee.feeId, fee]))
  if (mandatory) {
    return household.items.flatMap(obligation => {
      const fee = fees.get(obligation.feeId)
      if (!fee) return []
      return [{ fee, received: obligation.amountCollected, obligation, transactions: obligation.payments }]
    })
  }
  const byCampaign = new Map<string, Transaction[]>()
  for (const contribution of household.contributions) {
    if (!fees.has(contribution.feeId)) continue
    const transactions = byCampaign.get(contribution.feeId) ?? []
    transactions.push(contribution)
    byCampaign.set(contribution.feeId, transactions)
  }
  return report.items.flatMap(fee => {
    const transactions = byCampaign.get(fee.feeId)
    if (!transactions) return []
    const received = sumMoney(transactions.filter(item => item.status !== 'CANCELLED').map(item => item.amount))
    return [{ fee, received, transactions }]
  })
}

function outstanding(row: ReportRow) {
  return row.obligation?.amountOutstanding ?? row.fee.amountOutstanding
}

function CashFlow({ filters, focusOnMount }: { filters: Filters; focusOnMount: boolean }) {
  const sectionRef = useRef<HTMLElement>(null)
  const [range, setRange] = useState(() => {
    const to = localDate.format(new Date())
    const firstMonth = new Date(`${to.slice(0, 7)}-01T00:00:00Z`)
    firstMonth.setUTCMonth(firstMonth.getUTCMonth() - 5)
    return { from: firstMonth.toISOString().slice(0, 10), to }
  })
  const [result, setResult] = useState<{ key: string; report?: TimeStatisticsReport; error?: string } | null>(null)
  const elapsedDays = (Date.parse(range.to) - Date.parse(range.from)) / 86400000
  const invalidRange = !range.from || !range.to || elapsedDays < 0
  const groupBy: TimeStatisticsGroupBy = elapsedDays < 32 ? 'DAY' : elapsedDays < 730 ? 'MONTH' : 'YEAR'
  const key = JSON.stringify([filters, range])
  const current = result?.key === key ? result : null

  useEffect(() => {
    if (focusOnMount) sectionRef.current?.focus()
  }, [focusOnMount])

  useEffect(() => {
    if (invalidRange) return
    const controller = new AbortController()
    timeStatisticsApi.report(range.from, range.to, groupBy, controller.signal, filters)
      .then(report => { if (!controller.signal.aborted) setResult({ key, report }) })
      .catch(error => { if (!controller.signal.aborted) setResult({ key, error: describeError(error) }) })
    return () => controller.abort()
  }, [filters, groupBy, invalidRange, key, range])

  const trend = current?.report
  const payments = trend?.points.filter(point => point.payments > 0) ?? []
  const maximum = payments.reduce((max, point) => {
    const amount = minorUnits(point.amountCollected)
    return amount > max ? amount : max
  }, 1n)

  return <section className="form-card unified-card" ref={sectionRef} tabIndex={-1} aria-labelledby="statistics-cashflow">
    <div className="unified-section-head">
      <div><h2 id="statistics-cashflow">Tiền thu theo thời gian</h2><p>Dựa trên ngày ghi nhận giao dịch. Khoảng ngày chỉ áp dụng cho phần này.</p></div>
      {trend && <div className="unified-cash-total"><span>Thực nhận trong khoảng</span><strong>{formatVnd(trend.totals.amountCollected)}</strong></div>}
    </div>
    <div className="unified-time-filters">
      <label className="field" htmlFor="statistics-from">Từ ngày<input id="statistics-from" type="date" value={range.from} max={range.to} onChange={event => setRange({ ...range, from: event.target.value })} /></label>
      <label className="field" htmlFor="statistics-to">Đến ngày<input id="statistics-to" type="date" value={range.to} min={range.from} onChange={event => setRange({ ...range, to: event.target.value })} /></label>
    </div>
    {invalidRange && <p role="alert">Chọn khoảng ngày hợp lệ để xem tiền đã thu.</p>}
    {!invalidRange && !current && <p role="status">Đang tải tiền đã thu…</p>}
    {current?.error && <p className="form-error" role="alert">Không thể tải dòng tiền. {current.error}</p>}
    {trend && (payments.length === 0 ? <p>Chưa có tiền thu trong khoảng ngày này.</p> :
      <ul className="unified-trend" aria-label="Tiền thực nhận theo kỳ">
        {payments.map(point => {
          const width = Number(minorUnits(point.amountCollected) * 1000n / maximum) / 10
          const label = groupBy === 'DAY' ? formatDay(point.bucket) : groupBy === 'YEAR' ? point.bucket.slice(0, 4) : formatPeriod(point.bucket)
          return <li className="unified-trend-row" key={point.bucket}>
            <span>{label}</span><div className="unified-bar-track" aria-hidden="true"><i style={{ width: `${width}%` }} /></div>
            <strong>{formatVnd(point.amountCollected)}</strong>
          </li>
        })}
      </ul>)}
  </section>
}

function ReportDetails({ rows, mandatory, household, onTransactions }: {
  rows: ReportRow[]; mandatory: boolean; household: HouseholdStatisticsReport['household'] | undefined
  onTransactions: (row: ReportRow) => void
}) {
  const [onlyOutstanding, setOnlyOutstanding] = useState(false)
  const [page, setPage] = useState(0)
  const visibleRows = rows.filter(row => !mandatory || !onlyOutstanding || minorUnits(outstanding(row)) > 0n)
  if (mandatory) {
    visibleRows.sort((left, right) => {
      const difference = minorUnits(outstanding(right)) - minorUnits(outstanding(left))
      return difference > 0n ? 1 : difference < 0n ? -1 : 0
    })
  }
  const pageCount = Math.ceil(visibleRows.length / pageSize)
  return <section className="form-card unified-card" aria-labelledby="statistics-details">
    <div className="unified-section-head">
      <div><h2 id="statistics-details">{mandatory ? 'Chi tiết khoản phải thu' : 'Chi tiết đóng góp'}</h2>
        {household && <p>Hộ {household.code}{household.apartmentNumber && ` · Căn ${household.apartmentNumber}`}</p>}
      </div>
      {mandatory && <label className="unified-checkbox"><input type="checkbox" checked={onlyOutstanding} onChange={event => { setOnlyOutstanding(event.target.checked); setPage(0) }} /> Chỉ hiện khoản còn thiếu</label>}
    </div>
    {visibleRows.length === 0 ? <p className="unified-empty">{onlyOutstanding ? 'Không có khoản còn thiếu trong phạm vi này.' : 'Không có khoản thu phù hợp với bộ lọc.'}</p> :
      <div className="unified-table-scroll" tabIndex={0} role="region" aria-label="Bảng chi tiết khoản thu">
        <table className="unified-table">
          <thead><tr><th scope="col">{mandatory ? 'Khoản thu' : 'Đợt đóng góp'}</th>
            {mandatory && <th scope="col">Phải thu</th>}<th scope="col">Đã thu</th>
            {mandatory && <><th scope="col">Còn thiếu</th><th scope="col">{household ? 'Trạng thái' : 'Hộ còn phải đóng'}</th></>}
            {household && <th scope="col">Giao dịch</th>}
          </tr></thead>
          <tbody>{visibleRows.slice(page * pageSize, (page + 1) * pageSize).map(row => {
            const { fee, obligation, received, transactions } = row
            const date = mandatory ? (fee.periodMonth ? formatPeriod(fee.periodMonth) : 'Chưa xác định kỳ') : fee.endsOn ? `Đến ${formatDay(fee.endsOn)}` : ''
            return <tr key={obligation?.householdFeeId ?? fee.feeId}>
              <th scope="row">{fee.feeName}{date && <small>{date}</small>}</th>
              {mandatory && <td>{formatVnd(obligation?.amountDue ?? fee.amountDue)}</td>}
              <td>{received === null ? 'Chưa có số liệu' : formatVnd(received)}</td>
              {mandatory && <><td className={minorUnits(outstanding(row)) > 0n ? 'unified-outstanding' : undefined}>{formatVnd(outstanding(row))}</td>
                <td>{obligation ? paymentStatusLabel(obligation.paymentStatus) : (fee.householdsPartiallyPaid ?? 0) + (fee.householdsUnpaid ?? 0)}</td></>}
              {household && <td>{transactions?.length ? <button className="secondary-button" type="button" aria-label={`Xem giao dịch của ${fee.feeName}`} onClick={() => onTransactions(row)}>Xem ({transactions.length})</button> : '—'}</td>}
            </tr>
          })}</tbody>
        </table>
      </div>}
    {pageCount > 1 && <nav className="payment-pagination" aria-label="Phân trang khoản thu">
      <button className="secondary-button" type="button" disabled={page === 0} onClick={() => setPage(page - 1)}>Trang trước</button>
      <span>Trang {page + 1} / {pageCount}</span>
      <button className="secondary-button" type="button" disabled={page + 1 === pageCount} onClick={() => setPage(page + 1)}>Trang sau</button>
    </nav>}
  </section>
}

export default function UnifiedStatisticsPage({ focusCashFlow = false }: { focusCashFlow?: boolean }) {
  const [filters, setFilters] = useState<Filters>(defaultFilters)
  const [catalog, setCatalog] = useState<{ fees: FeeStatisticsItem[]; households: HouseholdStatisticsOptions['households'] } | null>(null)
  const [optionsError, setOptionsError] = useState('')
  const [result, setResult] = useState<{ filters: Filters; report?: FeeStatisticsReport; household?: HouseholdStatisticsReport | null; error?: string } | null>(null)
  const [exporting, setExporting] = useState(false)
  const [exportError, setExportError] = useState('')
  const [transactionRow, setTransactionRow] = useState<ReportRow | null>(null)
  const mandatory = filters.mandatory === 'true'
  const current = result?.filters === filters ? result : null

  useEffect(() => {
    const controller = new AbortController()
    const { signal } = controller
    Promise.all([
      feeStatisticsApi.report({ mandatory: '', feeTypeId: '', collectionPeriodId: '' }, signal),
      householdStatisticsApi.options(signal),
    ]).then(([fees, options]) => { if (!signal.aborted) setCatalog({ fees: fees.items, households: options.households }) })
      .catch(error => { if (!signal.aborted) setOptionsError(describeError(error)) })
    return () => controller.abort()
  }, [])

  useEffect(() => {
    const controller = new AbortController()
    const { signal } = controller
    const { householdId, ...feeFilters } = filters
    Promise.all([
      feeStatisticsApi.report(feeFilters, signal),
      householdId ? householdStatisticsApi.report(householdId, '', signal) : Promise.resolve(null),
    ]).then(([report, household]) => { if (!signal.aborted) setResult({ filters, report, household }) })
      .catch(error => { if (!signal.aborted) setResult({ filters, error: describeError(error) }) })
    return () => controller.abort()
  }, [filters])

  const candidates = catalog?.fees.filter(fee => fee.mandatory === mandatory) ?? []
  const feeTypes = new Map(candidates.map(fee => [fee.feeTypeId, fee.feeTypeName]))
  const periods = new Map(candidates.filter(fee => !filters.feeTypeId || filters.feeTypeId === fee.feeTypeId)
    .map(fee => [fee.collectionPeriodId, fee]))
  const rows = current?.report ? getReportRows(current.report, current.household ?? null, mandatory) : []
  const totals = current?.report?.totals
  const collected = current?.household ? sumMoney(rows.flatMap(row => row.received ?? [])) : totals?.amountCollected
  const due = current?.household ? sumMoney(rows.flatMap(row => row.obligation?.amountDue ?? [])) : totals?.amountDue
  const remaining = current?.household ? sumMoney(rows.flatMap(row => row.obligation?.amountOutstanding ?? [])) : totals?.amountOutstanding
  const hasFilters = Object.entries(filters).some(([key, value]) => defaultFilters[key as keyof Filters] !== value)

  function applyFilters(next: Filters) {
    setExportError('')
    setFilters(next)
  }

  async function exportReport() {
    setExporting(true)
    setExportError('')
    const query = new URLSearchParams(Object.entries(filters).filter(([, value]) => value !== ''))
    const reportName = mandatory ? 'debts' : 'contributions'
    try {
      await downloadExcel(`/api/statistics/reports/${reportName}.xlsx?${query}`, mandatory ? 'blue-moon-cong-no.xlsx' : 'blue-moon-dong-gop.xlsx')
    } catch (error) {
      setExportError(describeError(error))
    } finally {
      setExporting(false)
    }
  }

  return <section className="unified-statistics" aria-labelledby="statistics-title">
    <header className="page-heading">
      <div><h1 id="statistics-title">Thống kê khoản thu</h1><p>Theo dõi tiền thực nhận và các khoản còn phải thu.</p></div>
      <button className="secondary-button" type="button" disabled={exporting || !current?.report} onClick={() => void exportReport()}>
        {exporting ? 'Đang xuất…' : mandatory ? 'Xuất công nợ Excel' : 'Xuất đóng góp Excel'}
      </button>
    </header>
    {exportError && <p className="form-error" role="alert">{exportError}</p>}
    <section className="form-card unified-card unified-filter" aria-label="Bộ lọc khoản thu">
      {optionsError && <p className="form-error" role="alert">Không tải được bộ lọc. {optionsError}</p>}
      <div className="unified-filter-grid">
        <label className="field" htmlFor="statistics-mandatory">Tính chất khoản thu
          <select id="statistics-mandatory" value={filters.mandatory} onChange={event => applyFilters({ ...defaultFilters, mandatory: event.target.value as Filters['mandatory'], householdId: filters.householdId })}>
            <option value="true">Phí bắt buộc</option><option value="false">Đóng góp tự nguyện</option>
          </select>
        </label>
        {mandatory && <label className="field" htmlFor="statistics-fee-type">Loại phí
          <select id="statistics-fee-type" value={filters.feeTypeId} disabled={!catalog} onChange={event => applyFilters({ ...filters, feeTypeId: event.target.value, collectionPeriodId: '' })}>
            <option value="">Tất cả loại phí</option>{[...feeTypes].map(([id, name]) => <option key={id} value={id}>{name}</option>)}
          </select>
        </label>}
        <label className="field" htmlFor="statistics-period">{mandatory ? 'Kỳ thu' : 'Đợt đóng góp'}
          <select id="statistics-period" value={filters.collectionPeriodId} disabled={!catalog} onChange={event => applyFilters({ ...filters, collectionPeriodId: event.target.value })}>
            <option value="">{mandatory ? 'Tất cả kỳ thu' : 'Tất cả đợt đóng góp'}</option>
            {[...periods].map(([id, fee]) => <option key={id} value={id}>{mandatory && fee.periodMonth ? `${formatPeriod(fee.periodMonth)} · ${fee.feeName}` : fee.feeName}</option>)}
          </select>
        </label>
        <label className="field" htmlFor="statistics-household">Hộ gia đình
          <select id="statistics-household" value={filters.householdId} disabled={!catalog} onChange={event => applyFilters({ ...filters, householdId: event.target.value })}>
            <option value="">Tất cả hộ</option>{catalog?.households.map(household => <option key={household.id} value={household.id}>{household.code}{household.apartmentNumber && ` · Căn ${household.apartmentNumber}`}</option>)}
          </select>
        </label>
        {hasFilters && <button className="secondary-button" type="button" onClick={() => applyFilters(defaultFilters)}>Xóa bộ lọc</button>}
      </div>
    </section>
    {!current && <p role="status">Đang tải khoản thu…</p>}
    {current?.error && <p className="form-error" role="alert">Không thể tải khoản thu. {current.error}</p>}
    {current?.report && <dl className="unified-metrics" aria-label="Tổng hợp các khoản theo bộ lọc">
      <div className="unified-received"><dt>{mandatory ? 'Đã thu theo khoản' : 'Tổng đóng góp đã nhận'}</dt><dd>{formatVnd(collected ?? '0')}</dd></div>
      {mandatory && <><div className="unified-unpaid"><dt>Còn phải thu</dt><dd>{formatVnd(remaining ?? '0')}</dd></div>
        <div><dt>Tổng phải thu</dt><dd>{formatVnd(due ?? '0')}</dd></div></>}
    </dl>}
    <CashFlow filters={filters} focusOnMount={focusCashFlow} />
    {current?.report && <ReportDetails key={JSON.stringify(filters)} rows={rows} mandatory={mandatory} household={current.household?.household} onTransactions={setTransactionRow} />}
    {transactionRow && <WorkspaceDialog title={`Giao dịch · ${transactionRow.fee.feeName}`} busy={false} onClose={() => setTransactionRow(null)}>
      <ul className="unified-transactions">{transactionRow.transactions?.map(transaction => <li key={transaction.id}>
        <strong>{formatVnd(transaction.amount)}</strong><span>{transactionDate.format(new Date(transaction.recordedAt))}</span>
        <span>{transaction.status === 'CANCELLED' ? 'Đã hủy' : transaction.status === 'ADJUSTED' ? 'Đã điều chỉnh' : 'Hiệu lực'}</span>
      </li>)}</ul>
    </WorkspaceDialog>}
  </section>
}
