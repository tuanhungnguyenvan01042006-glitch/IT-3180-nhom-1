import { request } from '../api.ts'
export type PaymentFeeCategory = 'STANDARD' | 'UTILITY' | 'PARKING'

export type Receivable = {
  householdFeeId: string
  householdId: string
  householdCode: string
  headName: string | null
  apartmentNumber: string | null
  feeId: string
  feeName: string
  feeTypeName: string
  collectionPeriodId: string
  periodMonth: string
  dueDate: string | null
  amountDue: string
  paidAmount: string
  remainingAmount: string
  status: 'UNPAID' | 'PARTIALLY_PAID' | 'PAID'
}

export type ReceivablePage = {
  items: Receivable[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  incompleteCount: number
}

export type ReceivableFilterOptions = {
  feeTypes: Array<{ id: string; name: string }>
  households: Array<{ id: string; code: string; headName: string | null; apartmentNumber: string | null }>
  collectionPeriods: Array<{ id: string; periodMonth: string }>
}

export type ReceivableFilters = {
  feeTypeId: string
  search: string
  householdId: string
  collectionPeriodId: string
  status: string
}

export type PaymentHistory = {
  id: string
  householdFeeId: string | null
  householdId: string
  householdCode: string
  headName: string | null
  apartmentNumber: string | null
  feeId: string
  feeName: string
  feeTypeName: string
  collectionPeriodId: string
  periodMonth: string | null
  amount: string
  recordedAt: string
  recordedBy: string
  recorderName: string
  originalAmount: string
  status: 'ACTIVE' | 'ADJUSTED' | 'CANCELLED'
  adjustedAt: string | null
  adjustedBy: string | null
  adjusterName: string | null
}

export type PaymentAdjustment = {
  id: string
  householdFeeId: string | null
  originalAmount: string
  amount: string
  status: 'ACTIVE' | 'ADJUSTED' | 'CANCELLED'
  amountDue: string
  paidAmount: string
  remainingAmount: string
  paymentStatus: 'UNPAID' | 'PARTIALLY_PAID' | 'PAID' | 'CONTRIBUTED'
}

export type PaymentHistoryPage = {
  items: PaymentHistory[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export type PaymentHistoryOptions = {
  households: Array<{ id: string; code: string; headName: string | null; apartmentNumber: string | null }>
  fees: Array<{ id: string; name: string; periodMonth: string | null }>
}

export type PaymentHistoryFilters = {
  fromDate: string
  toDate: string
  householdId: string
  feeId: string
  sort: string
}

export const emptyReceivableFilters: ReceivableFilters = {
  feeTypeId: '',
  search: '',
  householdId: '',
  collectionPeriodId: '',
  status: '',
}

export const emptyPaymentHistoryFilters: PaymentHistoryFilters = {
  fromDate: '',
  toDate: '',
  householdId: '',
  feeId: '',
  sort: 'recordedAt,desc',
}

const financePath = (category: PaymentFeeCategory) => category === 'PARKING' ? '/api/parking/finance' : '/api/payments'
export const paymentApi = {
  list: (page: number, filters: ReceivableFilters, signal?: AbortSignal, scope: 'ACTIVE' | 'OVERDUE' = 'ACTIVE', feeCategory: PaymentFeeCategory = 'STANDARD') => {
    const query = new URLSearchParams({ page: String(page), size: '5', scope, feeCategory })
    for (const [key, value] of Object.entries(filters)) if (value) query.set(key, value)
    return request<ReceivablePage>(`${financePath(feeCategory)}/receivables?${query}`, 'GET', undefined, signal)
  },
  filterOptions: (signal?: AbortSignal, feeCategory: PaymentFeeCategory = 'STANDARD') =>
    request<ReceivableFilterOptions>(financePath(feeCategory) + '/receivables/options?feeCategory=' + feeCategory, 'GET', undefined, signal),
  record: (householdFeeId: string, amount: string, idempotencyKey: string, feeCategory: PaymentFeeCategory = 'STANDARD') =>
    request(financePath(feeCategory), 'POST', { householdFeeId, amount }, undefined, { 'Idempotency-Key': idempotencyKey }),
  history: (page: number, filters: PaymentHistoryFilters, signal?: AbortSignal, feeCategory: PaymentFeeCategory = 'STANDARD') => {
    const query = new URLSearchParams({ page: String(page), size: '20', sort: filters.sort, source: 'MANDATORY', feeCategory })
    for (const [key, value] of Object.entries(filters)) if (value && key !== 'sort') query.set(key, value)
    return request<PaymentHistoryPage>(`${financePath(feeCategory)}/history?${query}`, 'GET', undefined, signal)
  },
  historyOptions: (signal?: AbortSignal, feeCategory: PaymentFeeCategory = 'STANDARD') =>
    request<PaymentHistoryOptions>(financePath(feeCategory) + '/history/options?source=MANDATORY&feeCategory=' + feeCategory, 'GET', undefined, signal),
  historyDetail: (id: string, signal?: AbortSignal, feeCategory: PaymentFeeCategory = 'STANDARD') =>
    request<PaymentHistory>(`${financePath(feeCategory)}/history/${encodeURIComponent(id)}`, 'GET', undefined, signal),
  adjust: (id: string, amount: string, reason: string, feeCategory: PaymentFeeCategory = 'STANDARD') =>
    request<PaymentAdjustment>(`${financePath(feeCategory)}/history/${encodeURIComponent(id)}`, 'PATCH', { amount, reason }),
  cancel: (id: string, reason: string, feeCategory: PaymentFeeCategory = 'STANDARD') =>
    request<PaymentAdjustment>(`${financePath(feeCategory)}/history/${encodeURIComponent(id)}/cancel`, 'POST', { reason }),
}

export function validPaymentAmount(value: string, remaining: string): boolean {
  const pattern = /^(?:0|[1-9]\d*)(?:\.\d{1,2})?$/
  if (!pattern.test(value) || !pattern.test(remaining)) return false
  const toMinorUnits = (amount: string) => {
    const [whole, fraction = ''] = amount.split('.')
    return BigInt(whole) * 100n + BigInt(fraction.padEnd(2, '0'))
  }
  const amount = toMinorUnits(value)
  return amount > 0n && amount <= toMinorUnits(remaining)
}

export function formatVnd(value: string): string {
  const [whole, fraction = ''] = value.split('.')
  const formattedWhole = new Intl.NumberFormat('vi-VN').format(BigInt(whole))
  const significantFraction = fraction.replace(/0+$/, '')
  return `${formattedWhole}${significantFraction ? `,${significantFraction}` : ''} đ`
}

export function formatPeriod(value: string | null): string {
  if (!value) return 'Đợt đóng góp'
  const [year, month] = value.slice(0, 7).split('-')
  return `${month}/${year}`
}

export function formatRecordedAt(value: string): string {
  return new Date(value).toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' })
}

export function paymentStatusLabel(status: Receivable['status']): string {
  if (status === 'PAID') return 'Đã thanh toán'
  if (status === 'PARTIALLY_PAID') return 'Thanh toán một phần'
  return 'Chưa thanh toán'
}
