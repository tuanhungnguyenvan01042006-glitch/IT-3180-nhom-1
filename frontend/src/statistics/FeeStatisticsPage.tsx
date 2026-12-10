import { useEffect, useState, type FormEvent } from 'react'
import { formatVnd } from '../payments/paymentApi'
import {
  feeStatisticsApi,
  type FeeStatisticsFilters,
  type FeeStatisticsOptions,
  type FeeStatisticsReport,
} from './feeStatisticsApi'
import { downloadExcel } from './exportReportApi'
import './feeStatistics.css'

const emptyFilters: FeeStatisticsFilters = {
  feeTypeId: '',
  collectionPeriodId: '',
  mandatory: '',
}

function message(error: unknown) {
  return error instanceof Error ? error.message : 'Không thể tải thống kê khoản thu.'
}

function periodLabel(value: {
  periodMonth: string | null
  startsOn: string | null
  endsOn: string | null
}) {
  if (value.periodMonth) {
    const [year, month] = value.periodMonth.slice(0, 7).split('-')
    return `${month}/${year}`
  }
  if (value.startsOn && value.endsOn) {
    return `${new Date(`${value.startsOn}T00:00:00`).toLocaleDateString('vi-VN')} – ${new Date(`${value.endsOn}T00:00:00`).toLocaleDateString('vi-VN')}`
  }
  return 'Chưa xác định'
}

export default function FeeStatisticsPage() {
  const [options, setOptions] = useState<FeeStatisticsOptions | null>(null)
  const [draft, setDraft] = useState<FeeStatisticsFilters>(emptyFilters)
  const [filters, setFilters] = useState<FeeStatisticsFilters>(emptyFilters)
  const [report, setReport] = useState<FeeStatisticsReport | null>(null)
  const [optionsError, setOptionsError] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [exportBusy, setExportBusy] = useState(false)
  const [exportError, setExportError] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    feeStatisticsApi.options(controller.signal)
      .then(value => { if (!controller.signal.aborted) setOptions(value) })
      .catch(cause => { if (!controller.signal.aborted) setOptionsError(message(cause)) })
    return () => controller.abort()
  }, [])

  useEffect(() => {
    const controller = new AbortController()
    feeStatisticsApi.report(filters, controller.signal)
      .then(value => { if (!controller.signal.aborted) setReport(value) })
      .catch(cause => { if (!controller.signal.aborted) setError(message(cause)) })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [filters])

  function applyFilters(event: FormEvent) {
    event.preventDefault()
    if (filters.feeTypeId !== draft.feeTypeId
      || filters.collectionPeriodId !== draft.collectionPeriodId
      || filters.mandatory !== draft.mandatory) {
      setError('')
      setLoading(true)
      setFilters({ ...draft })
    }
  }

  function clearFilters() {
    setDraft(emptyFilters)
    if (filters.feeTypeId || filters.collectionPeriodId || filters.mandatory) {
      setError('')
      setLoading(true)
      setFilters(emptyFilters)
    }
  }

  async function exportDebt() {
    setExportBusy(true)
    setExportError('')
    try {
      const query = new URLSearchParams()
      if (filters.feeTypeId) query.set('feeTypeId', filters.feeTypeId)
      if (filters.collectionPeriodId) query.set('collectionPeriodId', filters.collectionPeriodId)
      if (filters.mandatory) query.set('mandatory', filters.mandatory)
      await downloadExcel(`/api/statistics/reports/debts.xlsx${query.size ? `?${query}` : ''}`, 'blue-moon-cong-no.xlsx')
    } catch (cause) {
      setExportError(cause instanceof Error ? cause.message : 'Không thể xuất báo cáo công nợ.')
    } finally {
      setExportBusy(false)
    }
  }

  async function exportContributions() {
    setExportBusy(true)
    setExportError('')
    try {
      const query = new URLSearchParams()
      if (filters.feeTypeId) query.set('feeTypeId', filters.feeTypeId)
      if (filters.collectionPeriodId) query.set('collectionPeriodId', filters.collectionPeriodId)
      if (filters.mandatory) query.set('mandatory', filters.mandatory)
      await downloadExcel(`/api/statistics/reports/contributions.xlsx${query.size ? `?${query}` : ''}`, 'blue-moon-dong-gop.xlsx')
    } catch (cause) {
      setExportError(cause instanceof Error ? cause.message : 'Không thể xuất báo cáo đóng góp.')
    } finally {
      setExportBusy(false)
    }
  }

  return <section className="fee-statistics-page">
    <div className="page-heading">
      <div>
        <p className="eyebrow">BÁO CÁO TÀI CHÍNH</p>
        <h1>Thống kê khoản thu</h1>
        <p>Tổng hợp các khoản thu đã phát hành và tiến độ thanh toán theo hộ.</p>
      </div>
      <div className="page-heading-actions">
        <button className="secondary-button" type="button" disabled={exportBusy} onClick={() => void exportContributions()}>Xuất đóng góp</button>
        <button className="primary-button" type="button" disabled={exportBusy} onClick={() => void exportDebt()}>{exportBusy ? 'Đang xuất...' : 'Xuất công nợ'}</button>
      </div>
    </div>

    {exportError && <p className="form-error" role="alert">{exportError}</p>}
    {error && <p className="form-error" role="alert">{error}</p>}
    {optionsError && <p className="form-error" role="alert">{optionsError}</p>}

    <form className="form-card fee-statistics-filters" onSubmit={applyFilters}>
      <div className="fee-statistics-filter-grid">
        <div className="field">
          <label htmlFor="statistics-fee-type">Loại phí</label>
          <select id="statistics-fee-type" value={draft.feeTypeId} onChange={event => setDraft({ ...draft, feeTypeId: event.target.value })}>
            <option value="">Tất cả loại phí</option>
            {options?.feeTypes.map(type => <option key={type.id} value={type.id}>{type.name} · {type.mandatory ? 'Bắt buộc' : 'Tự nguyện'}</option>)}
          </select>
        </div>
        <div className="field">
          <label htmlFor="statistics-period">Kỳ thu</label>
          <select id="statistics-period" value={draft.collectionPeriodId} onChange={event => setDraft({ ...draft, collectionPeriodId: event.target.value })}>
            <option value="">Tất cả kỳ thu</option>
            {options?.collectionPeriods.map(period => <option key={period.id} value={period.id}>{periodLabel(period)}</option>)}
          </select>
        </div>
        <div className="field">
          <label htmlFor="statistics-mandatory">Tính chất khoản thu</label>
          <select id="statistics-mandatory" value={draft.mandatory} onChange={event => setDraft({ ...draft, mandatory: event.target.value as FeeStatisticsFilters['mandatory'] })}>
            <option value="">Bắt buộc và tự nguyện</option>
            <option value="true">Bắt buộc</option>
            <option value="false">Tự nguyện</option>
          </select>
        </div>
      </div>
      <div className="fee-statistics-filter-actions">
        <button className="secondary-button" type="button" onClick={clearFilters}>Xóa bộ lọc</button>
        <button className="primary-button" type="submit">Áp dụng</button>
      </div>
    </form>

    {report && <>
      <div className="fee-statistics-metrics" aria-label="Tổng hợp khoản thu">
        <article className="fee-statistics-metric">
          <span>Tổng phải thu bắt buộc</span>
          <strong>{formatVnd(report.totals.amountDue)}</strong>
        </article>
        <article className="fee-statistics-metric metric-collected">
          <span>Đã thu hợp lệ</span>
          <strong>{formatVnd(report.totals.amountCollected)}</strong>
        </article>
        <article className="fee-statistics-metric metric-outstanding">
          <span>Còn thiếu</span>
          <strong>{formatVnd(report.totals.amountOutstanding)}</strong>
        </article>
        <article className="fee-statistics-metric">
          <span>Lượt hộ đóng đủ</span>
          <strong>{report.totals.householdsPaid.toLocaleString('vi-VN')}</strong>
        </article>
        <article className="fee-statistics-metric">
          <span>Lượt hộ đóng một phần</span>
          <strong>{report.totals.householdsPartiallyPaid.toLocaleString('vi-VN')}</strong>
        </article>
        <article className="fee-statistics-metric">
          <span>Lượt hộ chưa đóng</span>
          <strong>{report.totals.householdsUnpaid.toLocaleString('vi-VN')}</strong>
        </article>
      </div>

      <section className="form-card fee-statistics-table-card">
        <div className="list-heading">
          <div>
            <h2>Chi tiết theo khoản thu</h2>
            <p>Số hộ được tính theo từng nghĩa vụ của khoản thu; khoản tự nguyện không thuộc công nợ bắt buộc.</p>
          </div>
          <span className="count-badge">{report.items.length.toLocaleString('vi-VN')} khoản thu</span>
        </div>
        {loading ? <p className="fee-statistics-state" role="status">Đang tải số liệu...</p>
          : report.items.length === 0 ? <p className="fee-statistics-state">Không có khoản thu đã phát hành phù hợp với bộ lọc.</p>
            : <div className="fee-statistics-table-scroll">
              <table className="fee-statistics-table">
                <thead><tr>
                  <th scope="col">Khoản thu</th>
                  <th scope="col">Kỳ thu</th>
                  <th scope="col">Phải thu</th>
                  <th scope="col">Đã thu</th>
                  <th scope="col">Còn thiếu</th>
                  <th scope="col">Đóng đủ / đã góp</th>
                  <th scope="col">Đóng một phần</th>
                  <th scope="col">Chưa đóng</th>
                </tr></thead>
                <tbody>{report.items.map(item => <tr key={item.feeId}>
                  <th scope="row">
                    <strong>{item.feeName}</strong>
                    <small>{item.feeTypeName}</small>
                    <span className={`fee-statistics-badge ${item.mandatory ? 'badge-mandatory' : 'badge-voluntary'}`}>
                      {item.mandatory ? 'Bắt buộc' : 'Tự nguyện'}
                    </span>
                  </th>
                  <td>{periodLabel(item)}</td>
                  <td>{formatVnd(item.amountDue)}</td>
                  <td>{item.amountCollected === null ? 'Chưa theo dõi' : formatVnd(item.amountCollected)}</td>
                  <td className={item.mandatory && !/^0(?:\.0+)?$/.test(item.amountOutstanding) ? 'fee-statistics-remaining' : ''}>
                    {formatVnd(item.amountOutstanding)}
                  </td>
                  <td>{item.householdsPaid?.toLocaleString('vi-VN') ?? '—'}</td>
                  <td>{item.householdsPartiallyPaid?.toLocaleString('vi-VN') ?? '—'}</td>
                  <td>{item.householdsUnpaid?.toLocaleString('vi-VN') ?? '—'}</td>
                </tr>)}</tbody>
              </table>
            </div>}
      </section>
    </>}
  </section>
}
