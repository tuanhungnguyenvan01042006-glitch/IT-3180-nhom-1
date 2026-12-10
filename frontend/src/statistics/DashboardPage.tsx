import { useEffect, useState, type FormEvent } from 'react'
import { formatVnd } from '../payments/paymentApi'
import { dashboardStatisticsApi, type DashboardStatisticsReport, type DashboardTrendPoint } from './dashboardStatisticsApi'
import type { TimeStatisticsGroupBy } from './timeStatisticsApi'
import './dashboard.css'

export type DashboardDestination = 'statistics' | 'time-statistics' | 'resident-statistics'

const today = new Date()
const localDate = (date: Date) => `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
const currentDate = localDate(today)
const yearStart = `${today.getFullYear()}-01-01`
const rollingStart = localDate(new Date(today.getFullYear(), today.getMonth() - 11, 1))

function errorMessage(error: unknown) {
  return error instanceof Error ? error.message : 'Không thể tải dữ liệu tổng quan.'
}

function moneyInMinorUnits(value: string) {
  const [whole, fraction = ''] = value.split('.')
  return BigInt(`${whole}${fraction.padEnd(2, '0').slice(0, 2)}`)
}

function formatBucket(bucket: string, groupBy: TimeStatisticsGroupBy) {
  if (groupBy === 'YEAR') return bucket.slice(0, 4)
  if (groupBy === 'MONTH') {
    const [year, month] = bucket.slice(0, 7).split('-')
    return `${month}/${year}`
  }
  const [year, month, day] = bucket.split('-')
  return `${day}/${month}/${year}`
}

function TrendChart({ points, groupBy }: { points: DashboardTrendPoint[]; groupBy: TimeStatisticsGroupBy }) {
  const maximum = points.reduce((largest, point) => {
    const due = moneyInMinorUnits(point.amountDue)
    const collected = moneyInMinorUnits(point.amountCollected)
    return due > largest ? (due > collected ? due : collected) : collected > largest ? collected : largest
  }, 0n)

  function height(value: string) {
    const amount = moneyInMinorUnits(value)
    if (maximum === 0n) return '0%'
    return `${Math.max(amount > 0n ? 2 : 0, Number((amount * 100n) / maximum))}%`
  }

  if (points.length === 0) return <p className="dashboard-state">Không có khoản phải thu hoặc thanh toán trong khoảng đã chọn.</p>

  return <div className="dashboard-trend-scroll">
    <div className="dashboard-trend" role="img" aria-label="Biểu đồ khoản phải thu và tiền đã thu theo thời gian">
      {points.map(point => <div className="dashboard-trend-point" key={point.bucket}>
        <div className="dashboard-trend-bars">
          <span className="dashboard-trend-bar dashboard-bar-due" style={{ height: height(point.amountDue) }} title={`Phải thu: ${formatVnd(point.amountDue)}`} />
          <span className="dashboard-trend-bar dashboard-bar-collected" style={{ height: height(point.amountCollected) }} title={`Đã thu: ${formatVnd(point.amountCollected)}`} />
        </div>
        <span className="dashboard-axis-label">{formatBucket(point.bucket, groupBy)}</span>
      </div>)}
    </div>
  </div>
}

function DistributionChart({ title, items, color }: {
  title: string
  items: Array<{ category: string; label: string; count: number }>
  color: 'blue' | 'teal'
}) {
  const maximum = Math.max(...items.map(item => item.count), 0)
  return <section className="form-card dashboard-card dashboard-distribution-card">
    <div className="list-heading"><div><h2>{title}</h2><p>Thống kê cư dân đang thuộc hộ hoạt động.</p></div></div>
    {maximum === 0 ? <p className="dashboard-state">Chưa có số liệu dân cư.</p> : <div className="dashboard-distribution">
      {items.map(item => <div className="dashboard-distribution-row" key={item.category}>
        <span>{item.label}</span>
        <span className="dashboard-distribution-track" aria-hidden="true">
          <span className={`dashboard-distribution-bar dashboard-distribution-${color}`} style={{ width: `${(item.count / maximum) * 100}%` }} />
        </span>
        <strong>{item.count.toLocaleString('vi-VN')}</strong>
      </div>)}
    </div>}
  </section>
}

export default function DashboardPage({ onNavigate }: { onNavigate: (destination: DashboardDestination) => void }) {
  const [from, setFrom] = useState(rollingStart)
  const [to, setTo] = useState(currentDate)
  const [groupBy, setGroupBy] = useState<TimeStatisticsGroupBy>('MONTH')
  const [applied, setApplied] = useState({ from: rollingStart, to: currentDate, groupBy: 'MONTH' as TimeStatisticsGroupBy })
  const [report, setReport] = useState<DashboardStatisticsReport | null>(null)
  const [error, setError] = useState('')
  const [validationError, setValidationError] = useState('')
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    const controller = new AbortController()
    dashboardStatisticsApi.report(applied.from, applied.to, applied.groupBy, controller.signal)
      .then(value => {
        if (!controller.signal.aborted) {
          setReport(value)
          setError('')
        }
      })
      .catch(cause => {
        if (!controller.signal.aborted) setError(errorMessage(cause))
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [applied])

  function applyFilters(event: FormEvent) {
    event.preventDefault()
    setValidationError('')
    if (!from || !to || from > to) {
      setValidationError('Ngày bắt đầu phải hợp lệ và không được sau ngày kết thúc.')
      return
    }
    setLoading(true)
    setError('')
    setApplied({ from, to, groupBy })
  }

  function resetFilters() {
    setFrom(rollingStart)
    setTo(currentDate)
    setGroupBy('MONTH')
    setValidationError('')
    setError('')
    setLoading(true)
    setApplied({ from: rollingStart, to: currentDate, groupBy: 'MONTH' })
  }

  const paymentStatus = report?.paymentStatus
  const statuses = [
    { label: 'Đã thanh toán đủ', count: paymentStatus?.paid ?? 0, style: 'paid' },
    { label: 'Thanh toán một phần', count: paymentStatus?.partiallyPaid ?? 0, style: 'partial' },
    { label: 'Chưa thanh toán', count: paymentStatus?.unpaid ?? 0, style: 'unpaid' },
  ]
  const statusTotal = paymentStatus?.obligations ?? 0
  const residents = report?.residents

  return <section className="dashboard-page">
    <div className="page-heading">
      <div>
        <p className="eyebrow">TỔNG QUAN QUẢN TRỊ</p>
        <h1>Dashboard</h1>
        <p>Nắm nhanh quy mô cư dân và tình hình thu các khoản bắt buộc.</p>
      </div>
    </div>

    {error && <p className="form-error" role="alert">{error}</p>}
    {validationError && <p className="form-error" role="alert">{validationError}</p>}

    <form className="form-card dashboard-filters" onSubmit={applyFilters}>
      <div className="dashboard-filter-grid">
        <div className="field">
          <label htmlFor="dashboard-from">Từ ngày</label>
          <input id="dashboard-from" type="date" value={from} onChange={event => setFrom(event.target.value)} required />
        </div>
        <div className="field">
          <label htmlFor="dashboard-to">Đến ngày</label>
          <input id="dashboard-to" type="date" value={to} onChange={event => setTo(event.target.value)} required />
        </div>
        <div className="field">
          <label htmlFor="dashboard-group-by">Nhóm xu hướng</label>
          <select id="dashboard-group-by" value={groupBy} onChange={event => setGroupBy(event.target.value as TimeStatisticsGroupBy)}>
            <option value="DAY">Theo ngày</option>
            <option value="MONTH">Theo tháng</option>
            <option value="YEAR">Theo năm</option>
          </select>
        </div>
      </div>
      <div className="dashboard-filter-actions">
        <button className="secondary-button" type="button" onClick={resetFilters}>12 tháng gần nhất</button>
        <button className="secondary-button" type="button" onClick={() => {
          setFrom(yearStart)
          setTo(currentDate)
          setGroupBy('MONTH')
          setValidationError('')
          setError('')
          setLoading(true)
          setApplied({ from: yearStart, to: currentDate, groupBy: 'MONTH' })
        }}>Năm nay</button>
        <button className="primary-button" type="submit">Áp dụng</button>
      </div>
    </form>

    {loading && !report && <p className="dashboard-state" role="status">Đang tải dữ liệu tổng quan...</p>}
    {!report && !loading && error && <p className="dashboard-state">Không có dữ liệu để hiển thị do không tải được báo cáo.</p>}

    {report && residents && <>
      <div className="dashboard-metrics" aria-label="Chỉ số tổng quan">
        <article className="dashboard-metric">
          <span>Hộ gia đình đang hoạt động</span>
          <strong>{report.residents.totals.households.toLocaleString('vi-VN')}</strong>
          <small>Tính đến {report.residents.asOfDate}</small>
        </article>
        <article className="dashboard-metric">
          <span>Cư dân hiện tại</span>
          <strong>{report.residents.totals.residents.toLocaleString('vi-VN')}</strong>
          <small>Tính đến {report.residents.asOfDate}</small>
        </article>
        <article className="dashboard-metric">
          <span>Tổng phải thu bắt buộc</span>
          <strong>{formatVnd(report.financial.amountDue)}</strong>
          <small>Tất cả khoản bắt buộc đã phát hành</small>
        </article>
        <article className="dashboard-metric dashboard-metric-collected">
          <span>Đã thu hợp lệ</span>
          <strong>{formatVnd(report.financial.amountCollected)}</strong>
          <small>Loại trừ giao dịch đã hủy</small>
        </article>
        <article className="dashboard-metric dashboard-metric-outstanding">
          <span>Còn thiếu</span>
          <strong>{formatVnd(report.financial.amountOutstanding)}</strong>
          <small>Không gồm khoản tự nguyện</small>
        </article>
      </div>

      <div className="dashboard-chart-grid">
        <section className="form-card dashboard-card dashboard-payment-card">
          <div className="list-heading">
            <div><h2>Tình hình thanh toán</h2><p>{statusTotal.toLocaleString('vi-VN')} lượt nghĩa vụ bắt buộc theo khoản thu.</p></div>
            <button className="dashboard-link" type="button" onClick={() => onNavigate('statistics')}>Chi tiết khoản thu <span aria-hidden="true">→</span></button>
          </div>
          {statusTotal === 0 ? <p className="dashboard-state">Chưa có nghĩa vụ bắt buộc đã phát hành.</p> : <div className="dashboard-status-chart" role="list" aria-label="Trạng thái thanh toán theo nghĩa vụ">
            {statuses.map(status => <div className="dashboard-status-row" key={status.style} role="listitem">
              <span>{status.label}</span>
              <span className="dashboard-status-track" aria-hidden="true">
                <span className={`dashboard-status-bar dashboard-status-${status.style}`} style={{ width: `${(status.count / statusTotal) * 100}%` }} />
              </span>
              <strong>{status.count.toLocaleString('vi-VN')}</strong>
            </div>)}
          </div>}
        </section>

        <section className="form-card dashboard-card dashboard-trend-card">
          <div className="list-heading">
            <div><h2>Xu hướng thu phí</h2><p>Kỳ phát sinh nghĩa vụ và ngày ghi nhận thanh toán.</p></div>
            <button className="dashboard-link" type="button" onClick={() => onNavigate('time-statistics')}>Thống kê thời gian <span aria-hidden="true">→</span></button>
          </div>
          <div className="dashboard-legend"><span><i className="dashboard-legend-due" />Phải thu</span><span><i className="dashboard-legend-collected" />Đã thu</span></div>
          {loading ? <p className="dashboard-state" role="status">Đang cập nhật xu hướng...</p> : <TrendChart points={report.collectionTrend} groupBy={report.groupBy} />}
          <p className="dashboard-chart-note">Bộ lọc áp dụng cho biểu đồ xu hướng và biến động dân cư; tổng tài chính là số hiện tại của toàn bộ khoản bắt buộc đã phát hành.</p>
        </section>

        <DistributionChart title="Cơ cấu giới tính" items={residents.genderDistribution} color="blue" />
        <DistributionChart title="Cơ cấu độ tuổi" items={residents.ageDistribution} color="teal" />
      </div>

      <section className="form-card dashboard-residence-card">
        <div className="list-heading">
          <div><h2>Tình hình cư trú hiện tại</h2><p>Chỉ số tổng hợp, không hiển thị thông tin định danh cá nhân.</p></div>
          <button className="dashboard-link" type="button" onClick={() => onNavigate('resident-statistics')}>Thống kê dân cư <span aria-hidden="true">→</span></button>
        </div>
        <div className="dashboard-residence-metrics">
          <article><span>Nhân khẩu tạm trú</span><strong>{residents.residence.temporaryStay.toLocaleString('vi-VN')}</strong></article>
          <article><span>Nhân khẩu tạm vắng</span><strong>{residents.residence.temporaryAbsence.toLocaleString('vi-VN')}</strong></article>
          <article><span>Biến động trong khoảng lọc</span><strong>{residents.totalChanges.toLocaleString('vi-VN')}</strong></article>
        </div>
      </section>
    </>}
  </section>
}
