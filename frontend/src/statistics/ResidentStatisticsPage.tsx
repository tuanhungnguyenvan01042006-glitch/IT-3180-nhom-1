import { useEffect, useState, type FormEvent } from 'react'
import { currentChangeTypes, residentStatisticsApi, type ResidentDistribution, type ResidentStatisticsReport } from './residentStatisticsApi'
import { downloadExcel } from './exportReportApi'
import './residentStatistics.css'

function localDate(date: Date) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

const today = localDate(new Date())
const currentMonthStart = `${today.slice(0, 7)}-01`

function errorMessage(error: unknown) {
  return error instanceof Error ? error.message : 'Không thể tải thống kê dân cư.'
}

function formatDate(value: string) {
  const [year, month, day] = value.split('-')
  return `${day}/${month}/${year}`
}

export function DistributionChart({ title, description, items, centerLabel = 'cư dân' }: {
  title: string
  description: string
  items: ResidentDistribution[]
  centerLabel?: string
}) {
  const total = items.reduce((sum, item) => sum + item.count, 0)
  const colors = ['#2563eb', '#0f766e', '#b45309', '#64748b', '#7c3aed', '#be185d']
  const segments = items.map((item, index) => {
    const start = items.slice(0, index).reduce((sum, value) => sum + value.count, 0)
    return `${colors[index % colors.length]} ${total ? start * 100 / total : 0}% ${total ? (start + item.count) * 100 / total : 0}%`
  })

  return <section className="form-card resident-statistics-chart">
    <div className="list-heading">
      <div><h2>{title}</h2><p>{description}</p></div>
    </div>
    {total === 0
      ? <p className="resident-statistics-state">Chưa có cư dân phù hợp để thống kê.</p>
      : <div className="resident-statistics-distribution">
        <div className="resident-statistics-donut" aria-hidden="true" style={{ background: `conic-gradient(${segments.join(', ')})` }}>
          <div className="resident-statistics-donut-center"><strong>{total.toLocaleString('vi-VN')}</strong><span>{centerLabel}</span></div>
        </div>
        <ul className="resident-statistics-legend" aria-label={title}>
          {items.map((item, index) => <li key={item.category}>
            <span className="resident-statistics-legend-label"><span className="resident-statistics-swatch" aria-hidden="true" style={{ backgroundColor: colors[index % colors.length] }} />{item.label}</span>
            <strong>{item.count.toLocaleString('vi-VN')} người · {(item.count * 100 / total).toLocaleString('vi-VN', { maximumFractionDigits: 1 })}%</strong>
          </li>)}
        </ul>
      </div>}
  </section>
}

export default function ResidentStatisticsPage() {
  const [fromDate, setFromDate] = useState(currentMonthStart)
  const [toDate, setToDate] = useState(today)
  const [applied, setApplied] = useState({ fromDate: currentMonthStart, toDate: today })
  const [report, setReport] = useState<ResidentStatisticsReport | null>(null)
  const [error, setError] = useState('')
  const [validationError, setValidationError] = useState('')
  const [loading, setLoading] = useState(true)
  const [exportBusy, setExportBusy] = useState(false)
  const [exportError, setExportError] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    residentStatisticsApi.report(applied.fromDate, applied.toDate, controller.signal)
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
    if (!fromDate || !toDate || fromDate > toDate) {
      setValidationError('Ngày bắt đầu phải hợp lệ và không được sau ngày kết thúc.')
      return
    }
    setLoading(true)
    setError('')
    setReport(null)
    setApplied({ fromDate, toDate })
  }

  function resetFilters() {
    setFromDate(currentMonthStart)
    setToDate(today)
    setValidationError('')
    setError('')
    setLoading(true)
    setReport(null)
    setApplied({ fromDate: currentMonthStart, toDate: today })
  }

  async function exportResidents() {
    setExportBusy(true)
    setExportError('')
    try {
      const query = new URLSearchParams({ fromDate: applied.fromDate, toDate: applied.toDate })
      await downloadExcel(`/api/statistics/reports/residents.xlsx?${query}`, 'blue-moon-nhan-khau.xlsx')
    } catch (cause) {
      setExportError(cause instanceof Error ? cause.message : 'Không thể xuất báo cáo nhân khẩu.')
    } finally {
      setExportBusy(false)
    }
  }

  const displayedChanges = currentChangeTypes(report?.changesByType ?? [])
  const totalChangeCount = displayedChanges.reduce((sum, item) => sum + item.count, 0)
  const maximumChangeCount = Math.max(...displayedChanges.map(item => item.count), 0)
  const genderItems = (report?.genderDistribution ?? []).filter(item => item.category === 'MALE' || item.category === 'FEMALE')
  const excludedGenderCount = (report?.genderDistribution ?? []).filter(item => item.category !== 'MALE' && item.category !== 'FEMALE').reduce((sum, item) => sum + item.count, 0)

  return <section className="resident-statistics-page">
    <div className="page-heading">
      <div>
        <p className="eyebrow">BÁO CÁO DÂN CƯ</p>
        <h1>Thống kê dân cư</h1>
        <p>Tổng hợp tình hình cư trú hiện tại và biến động nhân khẩu.</p>
      </div>
      <button className="primary-button" type="button" disabled={exportBusy} onClick={() => void exportResidents()}>
        {exportBusy ? 'Đang xuất...' : 'Xuất báo cáo nhân khẩu'}
      </button>
    </div>

    {exportError && <p className="form-error" role="alert">{exportError}</p>}
    {error && <p className="form-error" role="alert">{error}</p>}
    {validationError && <p className="form-error" role="alert">{validationError}</p>}

    <form className="form-card resident-statistics-filters" onSubmit={applyFilters}>
      <div className="resident-statistics-filter-grid">
        <div className="field">
          <label htmlFor="resident-statistics-from">Biến động từ ngày</label>
          <input id="resident-statistics-from" type="date" value={fromDate} onChange={event => setFromDate(event.target.value)} required />
        </div>
        <div className="field">
          <label htmlFor="resident-statistics-to">Đến ngày</label>
          <input id="resident-statistics-to" type="date" value={toDate} onChange={event => setToDate(event.target.value)} required />
        </div>
      </div>
      <div className="resident-statistics-filter-actions">
        <button className="secondary-button" type="button" onClick={resetFilters}>Đặt lại</button>
        <button className="primary-button" type="submit">Áp dụng</button>
      </div>
    </form>

    {loading && !report && <p className="resident-statistics-loading" role="status">Đang tải thống kê dân cư...</p>}
    {!report && !loading && error && <p className="resident-statistics-state">Không có số liệu để hiển thị do không tải được báo cáo.</p>}

    {report && <>
      <p className="resident-statistics-as-of" role="note">
        Quy mô, giới tính, độ tuổi và tình trạng cư trú được tính tại ngày {formatDate(report.asOfDate)}.
        Bộ lọc thời gian chỉ áp dụng cho biến động nhân khẩu.
      </p>

      <div className="resident-statistics-metrics">
        <article><span>Hộ gia đình đang hoạt động</span><strong>{report.totals.households.toLocaleString('vi-VN')}</strong></article>
        <article><span>Cư dân hiện tại</span><strong>{report.totals.residents.toLocaleString('vi-VN')}</strong></article>
        <article className="resident-statistics-stay"><span>Nhân khẩu tạm trú hiện tại</span><strong>{report.residence.temporaryStay.toLocaleString('vi-VN')}</strong></article>
        <article className="resident-statistics-absence"><span>Nhân khẩu tạm vắng hiện tại</span><strong>{report.residence.temporaryAbsence.toLocaleString('vi-VN')}</strong></article>
      </div>

      {loading && <p className="resident-statistics-loading" role="status">Đang cập nhật số liệu biến động...</p>}

      <div className="resident-statistics-chart-grid">
        <DistributionChart title="Phân bố giới tính" description={`Tỷ lệ tính trên cư dân Nam và Nữ thuộc hộ đang hoạt động.${excludedGenderCount ? ` Không tính ${excludedGenderCount.toLocaleString('vi-VN')} cư dân thuộc nhóm giới tính khác hoặc chưa xác định.` : ''}`} items={genderItems} centerLabel="nam và nữ" />
        <DistributionChart title="Phân bố độ tuổi" description="Tuổi tròn tại ngày thống kê, chia theo nhóm để theo dõi cơ cấu cư dân." items={report.ageDistribution} />
      </div>

      <section className="form-card resident-statistics-changes">
        <div className="list-heading">
          <div>
            <h2>Biến động nhân khẩu</h2>
            <p>{formatDate(applied.fromDate)} – {formatDate(applied.toDate)} · {totalChangeCount.toLocaleString('vi-VN')} lượt thuộc hai loại hiển thị</p>
          </div>
        </div>
        {loading ? <p className="resident-statistics-state" role="status">Đang tải số liệu biến động...</p>
          : totalChangeCount === 0 ? <p className="resident-statistics-state">Không có biến động thuộc hai loại hiển thị trong khoảng thời gian đã chọn.</p>
            : <div className="resident-statistics-bars" role="list" aria-label="Biến động nhân khẩu theo loại">
              {displayedChanges.map(item => <div className="resident-statistics-bar-row" key={item.type} role="listitem">
                <span className="resident-statistics-bar-label">{item.label}</span>
                <div className="resident-statistics-track" aria-hidden="true">
                  <span className="resident-statistics-bar resident-statistics-bar-amber" style={{ width: `${(item.count / maximumChangeCount) * 100}%` }} />
                </div>
                <strong className="resident-statistics-bar-count">{item.count.toLocaleString('vi-VN')}</strong>
              </div>)}
            </div>}
        <p className="resident-statistics-footnote">
          Mỗi lượt là một dòng biến động nhân khẩu theo loại; thao tác ảnh hưởng nhiều người có thể tạo nhiều lượt.
          Số liệu không bao gồm tên hoặc thông tin giấy tờ cá nhân.
        </p>
      </section>
    </>}
  </section>
}
