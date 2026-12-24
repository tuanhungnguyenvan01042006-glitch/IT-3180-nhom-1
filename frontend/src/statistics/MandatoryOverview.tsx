import { useEffect, useState } from 'react'
import { request } from '../api'
import WorkspaceDialog from '../components/WorkspaceDialog'
import { formatVnd, type PaymentFeeCategory } from '../payments/paymentApi'
import { feeStatisticsApi, type FeeStatisticsItem } from './feeStatisticsApi'
import { householdStatisticsApi, type HouseholdStatisticsReport } from './householdStatisticsApi'
import { downloadExcel } from './exportReportApi'
import './unifiedStatistics.css'
import './mandatoryOverview.css'

type Group = 'paid' | 'partial' | 'unpaid'
const labels: Record<Group, string> = { paid: 'Đã đóng đủ', partial: 'Đóng một phần', unpaid: 'Chưa đóng' }
const cents = (amount: string) => { const [whole, fraction = ''] = amount.split('.'); return BigInt(whole) * 100n + BigInt(fraction.padEnd(2, '0')) }
const money = (value: bigint) => `${value / 100n}.${String(value % 100n).padStart(2, '0')}`
const ratio = (paid: bigint, due: bigint) => due === 0n ? '0' : String(Number(paid * 1000n / due) / 10)

function AnnualChart({ fees, year }: { fees: FeeStatisticsItem[]; year: string }) {
  const months = Array.from({ length: 12 }, (_, index) => {
    const prefix = `${year}-${String(index + 1).padStart(2, '0')}`
    const items = fees.filter(fee => fee.periodMonth?.startsWith(prefix))
    return {
      month: index + 1,
      due: items.reduce((sum, fee) => sum + cents(fee.amountDue), 0n),
      paid: items.reduce((sum, fee) => sum + cents(fee.amountCollected ?? '0'), 0n),
    }
  })
  const maximum = months.reduce((max, item) => {
    const highest = item.due > item.paid ? item.due : item.paid
    return highest > max ? highest : max
  }, 0n)
  const height = (amount: bigint) => maximum === 0n ? 0 : Number(amount * 1000n / maximum) / 10

  return <div className="overview-status">
    <h2>Tình hình thu phí qua các tháng</h2>
    <p className="internal-period-caption">Theo kỳ thu năm {year}, cập nhật đến hiện tại.</p>
    {maximum === 0n ? <p>Chưa có số tiền phải thu hoặc đã thu trong năm này.</p> :
      <div className="annual-chart-scroll" role="region" aria-label="Biểu đồ thu phí theo tháng" tabIndex={0}>
        <div className="annual-chart" role="list" aria-label={`Thu phí năm ${year}`}>
          {months.map(item => <div className="annual-chart-month" role="listitem" key={item.month} aria-label={`Tháng ${item.month}, phải thu ${formatVnd(money(item.due))}, đã thu ${formatVnd(money(item.paid))}`}>
            <div className="annual-chart-bars" aria-hidden="true">
              <div className="annual-chart-bar due" style={{ height: `${height(item.due)}%` }} title={`Phải thu: ${formatVnd(money(item.due))}`} />
              <div className="annual-chart-bar paid" style={{ height: `${height(item.paid)}%` }} title={`Đã thu: ${formatVnd(money(item.paid))}`} />
            </div><span>T{item.month}</span>
          </div>)}
        </div>
      </div>}
    {maximum > 0n && <div className="annual-chart-legend"><span><i className="due" />Phải thu</span><span><i className="paid" />Đã thu</span></div>}
    {maximum > 0n && <details className="annual-chart-details"><summary>Xem số tiền từng tháng</summary><div className="unified-table-scroll"><table className="unified-table"><thead><tr><th>Tháng</th><th>Phải thu</th><th>Đã thu</th></tr></thead><tbody>{months.map(item => <tr key={item.month}><th scope="row">Tháng {item.month}</th><td>{formatVnd(money(item.due))}</td><td>{formatVnd(money(item.paid))}</td></tr>)}</tbody></table></div></details>}
  </div>
}

export default function MandatoryOverview({ embedded = false, category = 'STANDARD' }: { embedded?: boolean; category?: PaymentFeeCategory }) {
  const [month, setMonth] = useState(() => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit' }).format(new Date()))
  const [yearMode, setYearMode] = useState(false)
  const [data, setData] = useState<{ fees: FeeStatisticsItem[]; households: HouseholdStatisticsReport[] } | null>(null)
  const [error, setError] = useState('')
  const [exporting, setExporting] = useState(false)
  const [exportError, setExportError] = useState('')
  const [group, setGroup] = useState<Group | null>(null)
  const [selectedType, setSelectedType] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    Promise.all([feeStatisticsApi.report({ mandatory: 'true', feeTypeId: '', collectionPeriodId: '' }, controller.signal), householdStatisticsApi.options(controller.signal), request<Array<{id: number; code: string}>>('/api/fees/types', 'GET', undefined, controller.signal)])
      .then(async ([report, options, feeTypes]) => {
        const utilityCodes = new Set(['ELECTRICITY_V2', 'WATER_V2', 'INTERNET_V2', 'PARKING_V2'])
        const internalTypeIds = new Set(feeTypes.filter(type => category === 'PARKING' ? type.code === 'PARKING_V2' : category === 'UTILITY' ? utilityCodes.has(type.code) && type.code !== 'PARKING_V2' : !utilityCodes.has(type.code)).map(type => String(type.id)))
        const households: HouseholdStatisticsReport[] = []
        for (let i = 0; i < options.households.length; i += 8) {
          households.push(...await Promise.all(options.households.slice(i, i + 8).map(item => householdStatisticsApi.report(item.id, '', controller.signal))))
        }
        if (!controller.signal.aborted) setData({ fees: report.items.filter(fee => internalTypeIds.has(fee.feeTypeId)), households })
      }).catch(err => { if (!controller.signal.aborted) setError(err instanceof Error ? err.message : 'Vui lòng thử lại.') })
    return () => controller.abort()
  }, [category])
  const fees = data?.fees.filter(fee => fee.periodMonth?.startsWith(yearMode ? month.slice(0, 4) : month)) ?? []
  const availableTypes = new Map(fees.map(fee => [fee.feeTypeId, fee.feeTypeName]))
  const activeType = availableTypes.has(selectedType) ? selectedType : (availableTypes.keys().next().value ?? '')
  const exportPeriods = [...new Set(fees.filter(fee => fee.feeTypeId === activeType).map(fee => fee.collectionPeriodId))]
  const exportable = !yearMode && Boolean(activeType) && exportPeriods.length === 1
  const activeName = availableTypes.get(activeType)
  const feeIds = new Set(fees.filter(fee => fee.feeTypeId === activeType).map(fee => fee.feeId))
  const grouped: Record<Group, HouseholdStatisticsReport[]> = { paid: [], partial: [], unpaid: [] }
  for (const household of data?.households ?? []) {
    const items = household.items.filter(item => feeIds.has(item.feeId))
    if (!items.length) continue
    const due = items.reduce((sum, item) => sum + cents(item.amountDue), 0n)
    const remaining = items.reduce((sum, item) => sum + cents(item.amountOutstanding), 0n)
    const paid = items.reduce((sum, item) => sum + cents(item.amountCollected), 0n)
    grouped[remaining === 0n ? 'paid' : paid > 0n && due > 0n ? 'partial' : 'unpaid'].push(household)
  }
  const due = fees.reduce((sum, fee) => sum + cents(fee.amountDue), 0n)
  const paid = fees.reduce((sum, fee) => sum + cents(fee.amountCollected ?? '0'), 0n)
  const remaining = fees.reduce((sum, fee) => sum + cents(fee.amountOutstanding), 0n)
  const types = new Map<string, { name: string; due: bigint; paid: bigint }>()
  for (const fee of fees) {
    const item = types.get(fee.feeTypeId) ?? { name: fee.feeTypeName, due: 0n, paid: 0n }
    item.due += cents(fee.amountDue); item.paid += cents(fee.amountCollected ?? '0'); types.set(fee.feeTypeId, item)
  }
  const count = grouped.paid.length + grouped.partial.length + grouped.unpaid.length
  const periodLabel = yearMode ? `Năm ${month.slice(0, 4)}` : `Tháng ${month.slice(5)}/${month.slice(0, 4)}`
  function changePeriod(nextMonth: string, nextYearMode: boolean) {
    const nextFees = data?.fees.filter(fee => fee.periodMonth?.startsWith(nextYearMode ? nextMonth.slice(0, 4) : nextMonth)) ?? []
    setSelectedType(nextFees.some(fee => fee.feeTypeId === activeType) ? activeType : (nextFees[0]?.feeTypeId ?? ''))
    setExportError('')
    setMonth(nextMonth)
    setYearMode(nextYearMode)
    setGroup(null)
  }
  async function exportDebt() {
    if (!exportable) {
      setExportError(yearMode
        ? 'Hãy chuyển sang xem theo tháng để xuất đúng một kỳ thu.'
        : 'Chọn tháng có khoản thu đã phát hành để xuất công nợ.')
      return
    }
    setExporting(true)
    setExportError('')
    const query = new URLSearchParams({ mandatory: 'true', feeTypeId: activeType, collectionPeriodId: exportPeriods[0] })
    try {
      await downloadExcel(`/api/statistics/reports/debts.xlsx?${query}`, 'blue-moon-cong-no.xlsx')
    } catch (cause) {
      setExportError(cause instanceof Error ? cause.message : 'Không thể xuất báo cáo công nợ.')
    } finally {
      setExporting(false)
    }
  }
  const exportHint = yearMode
    ? 'API Excel hiện hỗ trợ xuất theo một kỳ thu; chuyển sang chế độ tháng.'
    : exportable
      ? `Xuất công nợ ${activeName} của ${periodLabel}.`
      : 'Chọn tháng có khoản thu đã phát hành để xuất công nợ.'
  return <section className="unified-statistics internal-fee-overview" aria-label={category === 'PARKING' ? 'Thống kê phí gửi xe' : category === 'UTILITY' ? 'Thống kê phí tiện ích' : 'Thống kê phí nội bộ'}>
    {!embedded && <header><h1>{category === 'PARKING' ? 'Thống kê phí gửi xe' : category === 'UTILITY' ? 'Thống kê phí tiện ích' : 'Thống kê phí nội bộ'}</h1></header>}
    <div className="internal-overview-toolbar"><h2>Kết quả thu phí</h2><div className="internal-period-fields">
      <label className="field">{yearMode ? 'Năm' : 'Tháng'}{yearMode ? <input type="number" min="1900" max="9999" value={month.slice(0, 4)} onChange={event => { if (/^[0-9]{4}$/.test(event.target.value)) changePeriod(`${event.target.value}-${month.slice(5)}`, yearMode) }} /> : <input type="month" value={month} onChange={event => { if (event.target.value) changePeriod(event.target.value, yearMode) }} />}</label>
      <button type="button" className="secondary-button internal-period-switch" onClick={() => changePeriod(month, !yearMode)}>{yearMode ? 'Thống kê theo tháng' : 'Thống kê theo năm'}</button>
    </div><button className="secondary-button" type="button" disabled={!exportable || exporting} title={exportHint} onClick={() => void exportDebt()}>{exporting ? 'Đang xuất…' : 'Xuất công nợ Excel'}</button></div>
    {exportError && <p className="form-error" role="alert">{exportError}</p>}
    {error && <p className="form-error" role="alert">Không thể tải thống kê. {error}</p>}
    {!data && !error && <p role="status">Đang tải thống kê…</p>}
    {data && <><section className="form-card unified-card"><p className="internal-period-caption">{periodLabel} · Các khoản đã phát hành</p>
      <dl className="unified-metrics"><div><dt>Phải thu</dt><dd>{formatVnd(money(due))}</dd></div><div className="unified-received"><dt>Đã thu</dt><dd>{formatVnd(money(paid))}</dd></div><div className="unified-unpaid"><dt>Còn phải thu</dt><dd>{formatVnd(money(remaining))}</dd></div><div><dt>Tỷ lệ thu phí</dt><dd>{ratio(paid, due)}%</dd></div></dl>
      {yearMode ? <AnnualChart fees={fees} year={month.slice(0, 4)} /> : <div className="overview-status"><h2>Thanh toán theo hộ</h2>
        {activeName ? <><label className="field overview-type">Loại phí<select value={activeType} onChange={event => { setSelectedType(event.target.value); setExportError(''); setGroup(null) }}>{[...availableTypes].map(([id, name]) => <option key={id} value={id}>{name}</option>)}</select></label>
          <p className="internal-period-caption">{count} hộ · {activeName}</p>
          <div className="internal-household-groups">{(['paid', 'partial', 'unpaid'] as Group[]).map(key => <button type="button" key={key} className="internal-household-group" onClick={() => setGroup(key)}><span className="internal-group-label"><span className={`overview-dot ${key}`} />{labels[key]}<strong>{grouped[key].length} hộ</strong></span><span className="internal-group-track" aria-hidden="true"><span className={`internal-group-fill ${key}`} style={{ width: `${count ? grouped[key].length / count * 100 : 0}%` }} /></span></button>)}</div></> : <p>Không có loại phí đã phát hành trong kỳ này.</p>}
      </div>}
    </section><section className="form-card unified-card"><h2>Thống kê theo loại phí</h2>{types.size === 0 ? <p>Không có khoản phí đã phát hành trong kỳ này.</p> : <div className="unified-table-scroll"><table className="unified-table"><thead><tr><th>Loại phí</th><th>Phải thu</th><th>Đã thu</th><th>Còn nợ</th><th>Tỷ lệ</th></tr></thead><tbody>{[...types.entries()].map(([id, type]) => <tr key={id}><th scope="row">{yearMode ? type.name : <button type="button" className="overview-type-link" aria-pressed={id === activeType} onClick={() => { setSelectedType(id); setGroup(null) }}>{type.name}</button>}</th><td>{formatVnd(money(type.due))}</td><td>{formatVnd(money(type.paid))}</td><td>{formatVnd(money(type.due - type.paid))}</td><td>{ratio(type.paid, type.due)}%</td></tr>)}</tbody></table></div>}</section></>}
    {group && <WorkspaceDialog title={`${labels[group]} · ${activeName} · ${periodLabel}`} busy={false} onClose={() => setGroup(null)}>{grouped[group].length ? <ul className="overview-households">{grouped[group].map(item => <li key={item.household.id}><strong>{item.household.code}</strong>{item.household.apartmentNumber && <span>Căn {item.household.apartmentNumber}</span>}</li>)}</ul> : <p>Không có hộ gia đình trong nhóm này.</p>}</WorkspaceDialog>}
  </section>
}
