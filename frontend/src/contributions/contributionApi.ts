import { request } from '../api'
import type { PaymentHistoryOptions, PaymentHistoryPage } from '../payments/paymentApi'

export type Campaign = { id: string; name: string; startsOn: string; endsOn: string; amountCollected: string }
export type ContributionOptions = {
  campaigns: Campaign[]
  households: Array<{ id: string; code: string; apartmentNumber: string | null }>
}
export const contributionApi = {
  create: (name: string, endsOn: string, description: string) => request<{ id: string | number }>('/api/fees', 'POST', { voluntary: true, name, endsOn, description }),
  options: (signal?: AbortSignal) => request<ContributionOptions>('/api/payments/contributions/options', 'GET', undefined, signal),
  historyOptions: (signal?: AbortSignal) => request<PaymentHistoryOptions>('/api/payments/history/options?source=VOLUNTARY', 'GET', undefined, signal),
  history: (page: number, feeId: string, householdId: string, signal?: AbortSignal) => {
    const query = new URLSearchParams({ source: 'VOLUNTARY', page: String(page), size: '20' })
    if (feeId) query.set('feeId', feeId)
    if (householdId) query.set('householdId', householdId)
    return request<PaymentHistoryPage>(`/api/payments/history?${query}`, 'GET', undefined, signal)
  },
  record: (feeId: string, householdId: string, amount: string, key: string) =>
    request('/api/payments/contributions', 'POST', { feeId, householdId, amount }, undefined, { 'Idempotency-Key': key }),
}
