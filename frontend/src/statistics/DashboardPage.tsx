import { useCallback, useEffect, useState } from 'react'
import { request } from '../api'
import { formatVnd } from '../payments/paymentApi'
import { feeStatisticsApi, type FeeStatisticsItem } from './feeStatisticsApi'
import { residentStatisticsApi } from './residentStatisticsApi'
import './dashboard.css'

export type DashboardDestination = 'payments' | 'utility' | 'statistics' | 'utility-statistics' | 'parking-fees' | 'parking-statistics' | 'households' | 'resident-statistics'
type Summary = { due: bigint; paid: bigint; remaining: bigint; invoices: number; complete: number; partial: number; unpaid: number }
const cents = (value: string) => { const [whole, fraction = ''] = value.split('.'); return BigInt(whole) * 100n + BigInt(fraction.padEnd(2, '0').slice(0, 2)) }
const amount = (value: bigint) => formatVnd(`${value / 100n}.${String(value % 100n).padStart(2, '0')}`)
export function summarizeMonthlyFees(fees: FeeStatisticsItem[]): Summary {
  return fees.reduce((s, fee) => ({ due: s.due + cents(fee.amountDue), paid: s.paid + cents(fee.amountCollected ?? '0'), remaining: s.remaining + cents(fee.amountOutstanding), invoices: s.invoices + (fee.householdObligations ?? 0), complete: s.complete + (fee.householdsPaid ?? 0), partial: s.partial + (fee.householdsPartiallyPaid ?? 0), unpaid: s.unpaid + (fee.householdsUnpaid ?? 0) }), { due: 0n, paid: 0n, remaining: 0n, invoices: 0, complete: 0, partial: 0, unpaid: 0 })
}
export default function DashboardPage({ onNavigate }: { onNavigate: (destination: DashboardDestination) => void }) {
  const today = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date())
  const month = today.slice(0, 7)
  const [data, setData] = useState<{ standard: Summary; utility: Summary; parking: Summary; households: number; residents: number } | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const load = useCallback(async (signal?: AbortSignal) => {
    setLoading(true); setError('')
    try {
      const [report, types, residents] = await Promise.all([
        feeStatisticsApi.report({ mandatory: 'true', feeTypeId: '', collectionPeriodId: '' }, signal),
        request<Array<{ id: number; code: string }>>('/api/fees/types', 'GET', undefined, signal),
        residentStatisticsApi.report(`${month}-01`, today, signal),
      ])
      const utilityCodes = new Set(['ELECTRICITY_V2', 'WATER_V2', 'INTERNET_V2', 'PARKING_V2'])
      const utilityIds = new Set(types.filter(t => utilityCodes.has(t.code)).map(t => String(t.id)))
      const parkingIds = new Set(types.filter(t => t.code === 'PARKING_V2').map(t => String(t.id)))
      const fees = report.items.filter(f => f.periodMonth?.slice(0, 7) === month)
      if (!signal?.aborted) setData({ standard: summarizeMonthlyFees(fees.filter(f => !utilityIds.has(f.feeTypeId))), utility: summarizeMonthlyFees(fees.filter(f => utilityIds.has(f.feeTypeId) && !parkingIds.has(f.feeTypeId))), parking: summarizeMonthlyFees(fees.filter(f => parkingIds.has(f.feeTypeId))), households: residents.totals.households, residents: residents.totals.residents })
    } catch (cause) { if (!signal?.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được tổng quan.') }
    finally { if (!signal?.aborted) setLoading(false) }
  }, [month, today])
  useEffect(() => { const c = new AbortController(); void load(c.signal); return () => c.abort() }, [load])
  const total = data ? { due: data.standard.due + data.utility.due + data.parking.due, paid: data.standard.paid + data.utility.paid + data.parking.paid, remaining: data.standard.remaining + data.utility.remaining + data.parking.remaining } : null
  return <section className="management-dashboard" aria-labelledby="dashboard-title">
    <header className="management-dashboard-heading"><div><p className="eyebrow">BAN QUẢN LÝ</p><h1 id="dashboard-title">Tổng quan</h1><p>Tình hình thu phí tháng {month.slice(5)}/{month.slice(0, 4)}</p></div><span className="dashboard-period-label">Tháng {month.slice(5)}/{month.slice(0, 4)}</span></header>
    {error && <div className="form-error" role="alert">{error} <button type="button" className="secondary-button" onClick={() => void load()}>Thử lại</button></div>}
    {loading && <p role="status">Đang cập nhật tổng quan…</p>}
    {data && total && !error && <>
      <section className="management-money" aria-label="Thu phí nội bộ, tiện ích và gửi xe trong tháng">
        <article><span>Phải thu tháng này</span><strong>{amount(total.due)}</strong><small>Phí nội bộ, tiện ích và gửi xe đã phát hành</small></article>
        <article className="is-collected"><span>Đã thu cho kỳ tháng này</span><strong>{amount(total.paid)}</strong><small>Thanh toán đã ghi nhận, trừ giao dịch hủy</small></article>
        <article className="is-outstanding"><span>Còn phải thu</span><strong>{amount(total.remaining)}</strong><small>Của các hóa đơn thuộc tháng này</small></article>
      </section>
      <div className="management-fee-grid">{([['standard', 'Phí nội bộ', 'payments', 'statistics'], ['utility', 'Phí tiện ích', 'utility', 'utility-statistics'], ['parking', 'Phí gửi xe', 'parking-fees', 'parking-statistics']] as const).map(([key, label, debt, stats]) => {
        const s = data[key]; const rate = s.due > 0n ? Number(s.paid * 1000n / s.due) / 10 : 0
        return <section key={key} className="form-card management-fee-card"><header><h2>{label}</h2><span>{s.invoices} hóa đơn</span></header><dl className="management-fee-money"><div><dt>Phải thu</dt><dd>{amount(s.due)}</dd></div><div><dt>Đã thu</dt><dd>{amount(s.paid)}</dd></div><div><dt>Còn thiếu</dt><dd>{amount(s.remaining)}</dd></div></dl>
          <div className="management-progress-label"><span>Đã thu {rate.toLocaleString('vi-VN')}%</span></div><div className="management-progress" role="progressbar" aria-label={`Tỷ lệ thu ${label}`} aria-valuenow={rate} aria-valuemin={0} aria-valuemax={100}><span style={{ width: `${Math.min(100, rate)}%` }} /></div>
          <ul className="management-status-list"><li><span className="status-dot paid"/>Đã đóng đủ<strong>{s.complete}</strong></li><li><span className="status-dot partial"/>Đóng một phần<strong>{s.partial}</strong></li><li><span className="status-dot unpaid"/>Chưa đóng<strong>{s.unpaid}</strong></li></ul>
          {!s.invoices && <p className="management-empty">Chưa có hóa đơn đã phát hành trong tháng.</p>}
          <footer><button type="button" onClick={() => onNavigate(debt)}>Công nợ và thu phí →</button><button type="button" onClick={() => onNavigate(stats)}>Thống kê →</button></footer>
        </section>
      })}</div>
      <section className="form-card management-population" aria-label="Quy mô dân cư"><div><span>Hộ đang hoạt động</span><strong>{data.households.toLocaleString('vi-VN')}</strong></div><div><span>Cư dân hiện tại</span><strong>{data.residents.toLocaleString('vi-VN')}</strong></div><button type="button" className="secondary-button" onClick={() => onNavigate('households')}>Quản lý hộ gia đình →</button><button type="button" className="secondary-button" onClick={() => onNavigate('resident-statistics')}>Thống kê dân cư →</button></section>
      <p className="management-note">Số liệu theo kỳ thu tháng {month.slice(5)}/{month.slice(0, 4)}, cập nhật đến hiện tại. Xem Công nợ để xử lý thêm các hóa đơn trễ hạn từ tháng trước.</p>
    </>}
  </section>
}
