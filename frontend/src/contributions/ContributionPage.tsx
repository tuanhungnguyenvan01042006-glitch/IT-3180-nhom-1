import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import WorkspaceDialog from '../components/WorkspaceDialog'
import { ExistingStatisticsPage } from '../statistics/UnifiedStatisticsPage'
import '../payments/payments.css'
import ActionDialog from '../fees/FeeActionDialog'
import { formatVnd, validPaymentAmount, type PaymentHistoryOptions, type PaymentHistoryPage } from '../payments/paymentApi'
import { contributionApi, type ContributionOptions } from './contributionApi'
import './contributions.css'

const vietnamToday = () => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date())
function ContributionIcon({ name }: { name: 'plus' | 'calendar' | 'history' | 'refresh' | 'arrow' }) {
  const paths = { plus: <path d="M12 5v14M5 12h14"/>, calendar: <><rect x="3" y="5" width="18" height="16" rx="2"/><path d="M8 3v4M16 3v4M3 11h18m-12 5 2 2 4-4"/></>, history: <><path d="M3 11a9 9 0 1 1 3 8M3 4v7h7M12 7v5l3 2"/></>, refresh: <path d="M20 7v5h-5M4 17v-5h5M5 8a7 7 0 0 1 12-3l3 7M4 12l3 7a7 7 0 0 0 12-3"/>, arrow: <path d="m9 5 7 7-7 7"/> }
  return <svg aria-hidden="true" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round">{paths[name]}</svg>
}
const dateLabel = (date: string) => date.split('-').reverse().join('/')
const message = (cause: unknown) => cause instanceof Error ? cause.message : 'Không thể tải dữ liệu đóng góp.'

export default function ContributionPage({ initialView = 'current' }: { initialView?: 'current' | 'statistics' } = {}) {
  const [view, setView] = useState<'current' | 'history' | 'statistics'>(initialView)
  const [popup, setPopup] = useState<'create' | 'record' | null>(null)
  const [name, setName] = useState('')
  const [endsOn, setEndsOn] = useState('')
  const [description, setDescription] = useState('')
  const [createError, setCreateError] = useState('')
  const [creating, setCreating] = useState(false)
  const creatingRef = useRef(false)
  const [options, setOptions] = useState<ContributionOptions>({ campaigns: [], households: [] })
  const [loading, setLoading] = useState(true)
  const [optionsError, setOptionsError] = useState('')
  const [history, setHistory] = useState<PaymentHistoryPage | null>(null)
  const [historyLoading, setHistoryLoading] = useState(true)
  const [historyError, setHistoryError] = useState('')
  const [feeFilter, setFeeFilter] = useState('')
  const [householdFilter, setHouseholdFilter] = useState('')
  const [historyOptions, setHistoryOptions] = useState<PaymentHistoryOptions | null>(null)
  const [historyOptionsError, setHistoryOptionsError] = useState('')
  const [page, setPage] = useState(0)
  const [feeId, setFeeId] = useState('')
  const [householdId, setHouseholdId] = useState('')
  const [amount, setAmount] = useState('')
  const [recordError, setRecordError] = useState('')
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState('')
  const sending = useRef(false)
  const pending = useRef<{ signature: string; key: string } | null>(null)
  const optionsSequence = useRef(0)
  const historySequence = useRef(0)

  const loadOptions = useCallback(async (signal?: AbortSignal) => {
    if (signal?.aborted) return
    const sequence = ++optionsSequence.current
    setLoading(true); setOptionsError('')
    try {
      const result = await contributionApi.options(signal)
      if (!signal?.aborted && sequence === optionsSequence.current) { setOptions(result); setFeeFilter(current => current && !result.campaigns.some(c => c.id === current) ? '' : current) }
    } catch (cause) { if (!signal?.aborted && sequence === optionsSequence.current) setOptionsError(message(cause)) }
    finally { if (!signal?.aborted && sequence === optionsSequence.current) setLoading(false) }
  }, [])
  const loadHistory = useCallback(async (signal?: AbortSignal) => {
    if (signal?.aborted) return
    const sequence = ++historySequence.current
    setHistoryLoading(true); setHistoryError('')
    try {
      const result = await contributionApi.history(page, feeFilter, householdFilter, signal)
      if (!signal?.aborted && sequence === historySequence.current) {
        setHistory(result)
        if (page > 0 && page >= result.totalPages) setPage(Math.max(0, result.totalPages - 1))
      }
    } catch (cause) { if (!signal?.aborted && sequence === historySequence.current) setHistoryError(message(cause)) }
    finally { if (!signal?.aborted && sequence === historySequence.current) setHistoryLoading(false) }
  }, [page, feeFilter, householdFilter])
  useEffect(() => { const c = new AbortController(); void Promise.resolve().then(() => loadOptions(c.signal)); return () => c.abort() }, [loadOptions])
  useEffect(() => { const c = new AbortController(); void Promise.resolve().then(() => loadHistory(c.signal)); return () => c.abort() }, [loadHistory])
  useEffect(() => {
    if (view !== 'history') return
    const c = new AbortController()
    contributionApi.historyOptions(c.signal)
      .then(result => { if (!c.signal.aborted) { setHistoryOptions(result); setHistoryOptionsError('') } })
      .catch(cause => { if (!c.signal.aborted) setHistoryOptionsError(message(cause)) })
    return () => c.abort()
  }, [view, options])
  useEffect(() => { const timer = window.setInterval(() => { void loadOptions(); void loadHistory() }, 60000); return () => window.clearInterval(timer) }, [loadOptions, loadHistory])
  async function refresh() { await Promise.all([loadOptions(), loadHistory()]) }
  async function record(event: FormEvent) {
    event.preventDefault()
    if (sending.current) return
    if (!options.campaigns.some(c => c.id === feeId) || !options.households.some(h => h.id === householdId) ||
      !validPaymentAmount(amount, '99999999999999999.99')) {
      setRecordError('Chọn đợt đang diễn ra, hộ đang hoạt động và số tiền dương với tối đa hai chữ số thập phân.'); return
    }
    sending.current = true; setBusy(true); setRecordError('')
    const signature = JSON.stringify({ feeId, householdId, amount })
    if (pending.current?.signature !== signature) pending.current = { signature, key: crypto.randomUUID() }
    try {
      await contributionApi.record(feeId, householdId, amount, pending.current.key)
      pending.current = null; setAmount(''); setPopup(null); setNotice('Đã ghi nhận đóng góp thành công.')
      await refresh()
    } catch (cause) { setRecordError(message(cause)) }
    finally { sending.current = false; setBusy(false) }
  }
  function openRecord(id: string) {
    setFeeId(id); setHouseholdId(''); setAmount(''); setRecordError(''); setNotice(''); setPopup('record')
  }

  async function create(event: FormEvent) {
    event.preventDefault()
    if (creatingRef.current) return
    if (!name.trim() || !endsOn || endsOn <= vietnamToday()) { setCreateError('Nhập tên đợt và ngày kết thúc sau ngày hôm nay.'); return }
    creatingRef.current = true; setCreating(true); setCreateError('')
    try {
      const result = await contributionApi.create(name.trim(), endsOn, description.trim())
      setName(''); setEndsOn(''); setDescription(''); setPopup(null); setFeeId(String(result.id))
      setNotice('Đã tạo và phát hành đợt đóng góp. Bạn có thể ghi nhận đóng góp ngay.')
      await refresh()
    } catch (cause) { setCreateError(message(cause)) }
    finally { creatingRef.current = false; setCreating(false) }
  }
  const tomorrow = new Date(`${vietnamToday()}T00:00:00Z`)
  tomorrow.setUTCDate(tomorrow.getUTCDate() + 1)
  const minEnd = tomorrow.toISOString().slice(0, 10)
  const selectedCampaign = options.campaigns.find(c => c.id === feeId)

  return <section className="contributions-page payments-page payments-internal" aria-labelledby="contributions-title">
    <div className="payment-heading"><div><p className="eyebrow">QUẢN LÝ KHOẢN THU</p><h1 id="contributions-title">Đóng góp tự nguyện</h1><p>Tiếp nhận đóng góp của các hộ và theo dõi từng đợt vận động.</p></div>
      {view === 'current' && <button type="button" className="primary-button contribution-create-button" onClick={() => { setCreateError(''); setPopup('create') }}><ContributionIcon name="plus" />Tạo đợt đóng góp</button>}
    </div>
    <nav className="payment-subpages" aria-label="Các trang con của đóng góp tự nguyện">{([ ['current', 'Đợt đóng góp'], ['history', 'Lịch sử giao dịch'], ['statistics', 'Thống kê'] ] as const).map(([key, label]) => <button key={key} type="button" className="payment-subpage-link" aria-current={view === key ? 'page' : undefined} disabled={busy || creating} onClick={() => setView(key)}>{label}</button>)}</nav>
    {notice && <p className="form-notice" role="status">{notice}</p>}
    <div hidden={view !== 'current'}><section className="form-card contribution-campaigns" aria-labelledby="campaigns-title" aria-busy={loading}>
      <div className="contribution-record-heading"><div><h2 id="campaigns-title">Đợt đóng góp đang diễn ra</h2><p>Theo dõi số tiền đã nhận và ghi nhận đóng góp cho từng đợt.</p></div>
        <div className="contribution-list-actions"><button type="button" className="secondary-button contribution-history-button" onClick={() => setView('history')}><ContributionIcon name="history" />Lịch sử đóng góp</button>
          <button type="button" className="secondary-button contribution-refresh" aria-label="Làm mới dữ liệu" title="Làm mới dữ liệu" disabled={loading || historyLoading || busy || creating} onClick={() => void refresh()}><ContributionIcon name="refresh" /></button></div></div>
      {optionsError ? <p className="form-error" role="alert">{optionsError}</p> : loading ? <p role="status">Đang cập nhật các đợt đóng góp…</p> : !options.campaigns.length ? <p className="contribution-empty">Chưa có đợt đang diễn ra. Tạo đợt đóng góp mới để bắt đầu tiếp nhận.</p> :
          <ul className="campaign-list">{options.campaigns.map(c => <li key={c.id}>
            <div><h3>{c.name}</h3><p>Đến hết {dateLabel(c.endsOn)}</p></div>
            <div className="campaign-collected"><span>Tổng đã nhận</span><strong>{formatVnd(c.amountCollected)}</strong></div>
            <div className="fee-actions"><button type="button" className="secondary-button" onClick={() => { setFeeFilter(c.id); setHouseholdFilter(''); setPage(0); setView('history') }}>Xem lịch sử</button><button type="button" className="primary-button" onClick={() => openRecord(c.id)}>Ghi nhận đóng góp mới</button></div>
          </li>)}</ul>}
    </section></div>
    {view === 'statistics' && <ExistingStatisticsPage embedded />}
    {popup === 'record' && <ActionDialog title="Ghi nhận đóng góp" busy={busy} onClose={() => setPopup(null)}>
      {selectedCampaign ? <div className="contribution-selected"><strong>{selectedCampaign.name}</strong><span>Hạn nhận đóng góp <strong>{dateLabel(selectedCampaign.endsOn)}</strong></span><span>Đã nhận <strong>{formatVnd(selectedCampaign.amountCollected)}</strong></span></div> : <p className="form-error" role="alert">Đợt này không còn nhận đóng góp. Vui lòng chọn một đợt đang diễn ra.</p>}
      <form className="form-stack" onSubmit={record}>
        <fieldset className="contribution-fields" disabled={busy || loading || !!optionsError || !selectedCampaign}>
          <div className="field"><label htmlFor="contribution-household">Hộ gia đình</label><select id="contribution-household" required value={householdId} onChange={e => setHouseholdId(e.target.value)}><option value="">Chọn hộ đang hoạt động</option>{options.households.map(h => <option key={h.id} value={h.id}>{h.code} · Căn {h.apartmentNumber || '—'}</option>)}</select></div>
          <div className="field"><label htmlFor="contribution-amount">Số tiền đóng góp (đồng)</label><input id="contribution-amount" required inputMode="decimal" value={amount} onChange={e => setAmount(e.target.value)} /></div>
        </fieldset>
        {recordError && <p className="form-error" role="alert">{recordError}</p>}
        <div className="fee-dialog-actions"><button type="button" className="secondary-button" data-cancel disabled={busy} onClick={() => setPopup(null)}>Hủy</button><button className="primary-button" disabled={busy || loading || !!optionsError || !selectedCampaign}>{busy ? 'Đang ghi nhận…' : 'Xác nhận ghi nhận'}</button></div>
      </form>
    </ActionDialog>}
    {popup === 'create' && <ActionDialog title="Tạo đợt đóng góp" busy={creating} onClose={() => setPopup(null)}>
      <form className="form-stack" onSubmit={create}>
        <p>Đợt đóng góp sẽ được phát hành và bắt đầu nhận tiền ngay khi tạo thành công.</p>
        <fieldset className="contribution-fields" disabled={creating}>
          <div className="field"><label htmlFor="campaign-name">Tên đợt đóng góp</label><input id="campaign-name" required maxLength={160} value={name} onChange={e => setName(e.target.value)} /></div>
          <div className="field"><label htmlFor="campaign-end">Ngày kết thúc</label><input id="campaign-end" type="date" required min={minEnd} value={endsOn} onChange={e => setEndsOn(e.target.value)} /><small>Chọn từ ngày mai trở đi. Đợt nhận đóng góp đến hết ngày đã chọn.</small></div>
          <div className="field"><label htmlFor="campaign-description">Mô tả (không bắt buộc)</label><textarea id="campaign-description" rows={3} maxLength={500} value={description} onChange={e => setDescription(e.target.value)} /></div>
        </fieldset>
        {createError && <p className="form-error" role="alert">{createError}</p>}
        <div className="fee-dialog-actions"><button type="button" className="secondary-button" disabled={creating} onClick={() => setPopup(null)}>Hủy</button><button className="primary-button" disabled={creating}>{creating ? 'Đang tạo…' : 'Tạo và phát hành'}</button></div>
      </form>
    </ActionDialog>}
    {view === 'history' && <WorkspaceDialog inline title="Lịch sử giao dịch đóng góp" busy={false} onClose={() => setPopup(null)}>
      <section className="form-card campaign-section" aria-labelledby="contribution-history-title" aria-busy={historyLoading}>
        <p id="contribution-history-title">Tra cứu đóng góp của các hộ trong những đợt đang diễn ra.</p>
        <div className="contribution-history-filters">
          <div className="field"><label htmlFor="contribution-filter">Đợt đóng góp</label><select id="contribution-filter" value={feeFilter} onChange={e => { setFeeFilter(e.target.value); setPage(0) }}><option value="">Tất cả đợt đang diễn ra</option>{options.campaigns.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></div>
          <div className="field"><label htmlFor="contribution-household-filter">Hộ gia đình</label><select id="contribution-household-filter" value={householdFilter} disabled={!historyOptions || !!historyOptionsError} onChange={e => { setHouseholdFilter(e.target.value); setPage(0) }}><option value="">Tất cả hộ gia đình</option>{historyOptions?.households.map(h => <option key={h.id} value={h.id}>{h.code}{h.apartmentNumber ? ` · Căn ${h.apartmentNumber}` : ''}{h.headName ? ` · ${h.headName}` : ''}</option>)}</select></div>
          <button type="button" className="secondary-button" disabled={!feeFilter && !householdFilter} onClick={() => { setFeeFilter(''); setHouseholdFilter(''); setPage(0) }}>Xóa bộ lọc</button>
        </div>
        {historyOptionsError && <p className="form-error" role="alert">Không tải được danh sách hộ để lọc: {historyOptionsError}</p>}
        {historyLoading ? <p role="status">Đang tải lịch sử…</p> : historyError ? <p className="form-error" role="alert">{historyError}</p> : !history?.items.length ? <p>Chưa có giao dịch phù hợp.</p> : <div className="payment-table-scroll"><table className="payment-table"><thead><tr><th>Đợt đóng góp</th><th>Hộ gia đình</th><th>Số tiền</th><th>Thời gian</th><th>Người ghi nhận</th><th>Trạng thái</th></tr></thead><tbody>{history.items.map(row => <tr key={row.id}><td>{row.feeName}</td><td><strong>{row.householdCode}</strong><small>Căn {row.apartmentNumber || '—'}</small></td><td>{formatVnd(row.amount)}</td><td>{new Date(row.recordedAt).toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' })}</td><td>{row.recorderName}</td><td>{row.status === 'CANCELLED' ? 'Đã hủy' : row.status === 'ADJUSTED' ? 'Đã điều chỉnh' : 'Có hiệu lực'}</td></tr>)}</tbody></table></div>}
        {!historyLoading && !historyError && history && history.totalPages > 1 && <nav className="payment-pagination" aria-label="Phân trang lịch sử đóng góp"><button type="button" className="secondary-button" disabled={page === 0} onClick={() => setPage(page - 1)}>Trang trước</button><span>Trang {page + 1} / {history.totalPages}</span><button type="button" className="secondary-button" disabled={page + 1 >= history.totalPages} onClick={() => setPage(page + 1)}>Trang sau</button></nav>}
      </section>
    </WorkspaceDialog>}
  </section>
}
