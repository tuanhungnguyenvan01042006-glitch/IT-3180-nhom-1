import { useEffect, useState, type FormEvent } from 'react'
import { formatVnd } from '../payments/paymentApi'
import { timeStatisticsApi, type TimeStatisticsGroupBy, type TimeStatisticsReport } from './timeStatisticsApi'
import './timeStatistics.css'

type RangeMode = 'day' | 'month' | 'year' | 'custom'
type CustomGroupBy = 'DAY' | 'MONTH' | 'YEAR'

const today = new Date()
const localDate = (date: Date) => `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
const currentMonth = localDate(new Date(today.getFullYear(), today.getMonth(), 1)).slice(0, 7)

function monthRange(month: string) {
  const [year, value] = month.split('-').map(Number)
  const lastDay = new Date(year, value, 0).getDate()
  return { from: `${month}-01`, to: `${month}-${String(lastDay).padStart(2, '0')}`, groupBy: 'MONTH' as const }
}

function selectedRange(
  mode: RangeMode,
  values: { day: string; month: string; year: string; from: string; to: string; groupBy: CustomGroupBy },
) {
  if (mode === 'day') return { from: values.day, to: values.day, groupBy: 'DAY' as const }
  if (mode === 'month') return monthRange(values.month)
  if (mode === 'year') return {
    from: `${values.year}-01-01`,
    to: `${values.year}-12-31`,
    groupBy: 'YEAR' as const,
  }
  return { from: values.from, to: values.to, groupBy: values.groupBy }
}

function errorMessage(error: unknown) {
  return error instanceof Error ? error.message : 'Không thể tải thống kê theo thời gian.'
}

function moneyInMinorUnits(value: string) {
  const [whole, fraction = ''] = value.split('.')
  return BigInt(`${whole}${fraction.padEnd(2, '0').slice(0, 2)}`)
}

function bucketLabel(bucket: string, groupBy: TimeStatisticsGroupBy) {
  if (groupBy === 'YEAR') return bucket.slice(0, 4)
  if (groupBy === 'MONTH') {
    const [year, month] = bucket.slice(0, 7).split('-')
    return `${month}/${year}`
  }
  const [year, month, day] = bucket.split('-')
  return `${day}/${month}/${year}`
}

export default function TimeStatisticsPage() {
  const [mode, setMode] = useState<RangeMode>('month')
  const [day, setDay] = useState(localDate(today))
  const [month, setMonth] = useState(currentMonth)
  const [year, setYear] = useState(String(today.getFullYear()))
  const [from, setFrom] = useState(localDate(new Date(today.getFullYear(), today.getMonth(), 1)))
  const [to, setTo] = useState(localDate(today))
  const [customGroupBy, setCustomGroupBy] = useState<CustomGroupBy>('MONTH')
  const [applied, setApplied] = useState<{ from: string; to: string; groupBy: TimeStatisticsGroupBy }>(() => monthRange(currentMonth))
  const [report, setReport] = useState<TimeStatisticsReport | null>(null)
  const [error, setError] = useState('')
  const [validationError, setValidationError] = useState('')
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    const controller = new AbortController()
    timeStatisticsApi.report(applied.from, applied.to, applied.groupBy, controller.signal)
      .then(value => { if (!controller.signal.aborted) { setReport(value); setError('') } })
      .catch(cause => { if (!controller.signal.aborted) setError(errorMessage(cause)) })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [applied])

  function applyFilters(event: FormEvent) {
    event.preventDefault()
    setValidationError('')
    const range = selectedRange(mode, { day, month, year, from, to, groupBy: customGroupBy })
    if (!range.from || !range.to || range.from > range.to) {
      setValidationError('Ngày bắt đầu phải hợp lệ và không được sau ngày kết thúc.')
      return
    }
    if (mode === 'year' && !/^\d{4}$/.test(year)) {
      setValidationError('Năm cần nhập đủ bốn chữ số.')
      return
    }
    setLoading(true)
    setError('')
    setApplied(range)
  }

  function clearFilters() {
    const initial = monthRange(currentMonth)
    setMode('month')
    setMonth(currentMonth)
    setApplied(initial)
    setValidationError('')
    setError('')
    setLoading(true)
  }

  const maximum = report?.points.reduce((value, point) => {
    const due = moneyInMinorUnits(point.amountDue)
    const collected = moneyInMinorUnits(point.amountCollected)
    return due > value ? (due > collected ? due : collected) : collected > value ? collected : value
  }, 0n) ?? 0n

  function barHeight(value: string) {
    if (maximum === 0n) return '0%'
    const amount = moneyInMinorUnits(value)
    const percent = Number((amount * 100n) / maximum)
    return `${Math.max(amount > 0n ? 2 : 0, percent)}%`
  }

  return <section className="time-statistics-page">
    <div className="page-heading">
      <div>
        <p className="eyebrow">BÁO CÁO TÀI CHÍNH</p>
        <h1>Thống kê theo thời gian</h1>
        <p>So sánh nghĩa vụ phát sinh theo kỳ thu với thanh toán ghi nhận thực tế.</p>
      </div>
    </div>

    {error && <p className="form-error" role="alert">{error}</p>}
    {validationError && <p className="form-error" role="alert">{validationError}</p>}

    <form className="form-card time-statistics-filters" onSubmit={applyFilters}>
      <div className="time-statistics-filter-grid">
        <div className="field">
          <label htmlFor="time-statistics-mode">Khoảng thống kê</label>
          <select id="time-statistics-mode" value={mode} onChange={event => setMode(event.target.value as RangeMode)}>
            <option value="day">Theo ngày</option>
            <option value="month">Theo tháng</option>
            <option value="year">Theo năm</option>
            <option value="custom">Khoảng tùy chọn</option>
          </select>
        </div>
        {mode === 'day' && <div className="field">
          <label htmlFor="time-statistics-day">Ngày</label>
          <input id="time-statistics-day" type="date" value={day} onChange={event => setDay(event.target.value)} required />
        </div>}
        {mode === 'month' && <div className="field">
          <label htmlFor="time-statistics-month">Tháng</label>
          <input id="time-statistics-month" type="month" value={month} onChange={event => setMonth(event.target.value)} required />
        </div>}
        {mode === 'year' && <div className="field">
          <label htmlFor="time-statistics-year">Năm</label>
          <input id="time-statistics-year" type="number" min="1000" max="9999" step="1" value={year} onChange={event => setYear(event.target.value)} required />
        </div>}
        {mode === 'custom' && <>
          <div className="field">
            <label htmlFor="time-statistics-from">Từ ngày</label>
            <input id="time-statistics-from" type="date" value={from} onChange={event => setFrom(event.target.value)} required />
          </div>
          <div className="field">
            <label htmlFor="time-statistics-to">Đến ngày</label>
            <input id="time-statistics-to" type="date" value={to} onChange={event => setTo(event.target.value)} required />
          </div>
          <div className="field">
            <label htmlFor="time-statistics-group">Nhóm biểu đồ theo</label>
            <select id="time-statistics-group" value={customGroupBy} onChange={event => setCustomGroupBy(event.target.value as CustomGroupBy)}>
              <option value="DAY">Ngày</option>
              <option value="MONTH">Tháng</option>
              <option value="YEAR">Năm</option>
            </select>
          </div>
        </>}
      </div>
      <div className="time-statistics-filter-actions">
        <button className="secondary-button" type="button" onClick={clearFilters}>Đặt lại</button>
        <button className="primary-button" type="submit">Áp dụng</button>
      </div>
    </form>

    {report && <>
      <div className="time-statistics-metrics">
        <article><span>Nghĩa vụ phát sinh trong kỳ</span><strong>{formatVnd(report.totals.amountDue)}</strong><small>{report.totals.obligations.toLocaleString('vi-VN')} nghĩa vụ bắt buộc</small></article>
        <article className="time-statistics-collected"><span>Thanh toán ghi nhận trong kỳ</span><strong>{formatVnd(report.totals.amountCollected)}</strong><small>{report.totals.payments.toLocaleString('vi-VN')} giao dịch hiệu lực</small></article>
      </div>
      <p className="time-statistics-note" role="note">
        Nghĩa vụ được xếp theo tháng phát sinh khoản phải thu; thanh toán được xếp theo ngày ghi nhận giao dịch. Số tiền thanh toán dùng giá trị hiệu lực hiện tại và không tính giao dịch đã hủy. Báo cáo không suy diễn công nợ lịch sử.
      </p>

      <section className="form-card time-statistics-chart-card">
        <div className="list-heading">
          <div><h2>Xu hướng thu phí</h2><p>Đối chiếu nghĩa vụ phát hành với tiền thực tế ghi nhận theo cùng mốc thời gian.</p></div>
          <div className="time-statistics-legend"><span><i className="legend-due"/>Nghĩa vụ</span><span><i className="legend-collected"/>Đã thu</span></div>
        </div>
        {loading ? <p className="time-statistics-state" role="status">Đang tải số liệu...</p>
          : report.points.length === 0 ? <p className="time-statistics-state">Không có nghĩa vụ hoặc giao dịch phù hợp trong khoảng thời gian này.</p>
            : <div className="time-statistics-chart-scroll">
              <div className="time-statistics-chart" role="img" aria-label="Biểu đồ so sánh nghĩa vụ phát sinh và thanh toán đã ghi nhận">
                {report.points.map(point => <div className="time-statistics-chart-point" key={point.bucket}>
                  <div className="time-statistics-bars">
                    <span className="time-statistics-bar bar-due" style={{ height: barHeight(point.amountDue) }} title={`Nghĩa vụ: ${formatVnd(point.amountDue)}`} />
                    <span className="time-statistics-bar bar-collected" style={{ height: barHeight(point.amountCollected) }} title={`Đã thu: ${formatVnd(point.amountCollected)}`} />
                  </div>
                  <span className="time-statistics-axis-label">{bucketLabel(point.bucket, report.groupBy)}</span>
                </div>)}
              </div>
            </div>}
      </section>

      <section className="form-card time-statistics-table-card">
        <div className="list-heading"><div><h2>Số liệu theo kỳ</h2><p>Chỉ các kỳ có dữ liệu được liệt kê; khoảng trống không được xem là công nợ bằng không.</p></div></div>
        {loading ? <p className="time-statistics-state" role="status">Đang tải số liệu...</p>
          : report.points.length === 0 ? <p className="time-statistics-state">Chưa có số liệu để hiển thị.</p>
            : <div className="time-statistics-table-scroll">
              <table className="time-statistics-table">
                <thead><tr><th scope="col">Kỳ</th><th scope="col">Nghĩa vụ phát sinh</th><th scope="col">Số nghĩa vụ</th><th scope="col">Đã thanh toán</th><th scope="col">Giao dịch</th></tr></thead>
                <tbody>{report.points.map(point => <tr key={point.bucket}>
                  <th scope="row">{bucketLabel(point.bucket, report.groupBy)}</th>
                  <td>{formatVnd(point.amountDue)}</td>
                  <td>{point.obligations.toLocaleString('vi-VN')}</td>
                  <td>{formatVnd(point.amountCollected)}</td>
                  <td>{point.payments.toLocaleString('vi-VN')}</td>
                </tr>)}</tbody>
              </table>
            </div>}
      </section>
    </>}
  </section>
}
