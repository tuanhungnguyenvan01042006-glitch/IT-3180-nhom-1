import { request } from '../api'

export type HouseholdStatisticsOptions = {
  households: Array<{ id: string; code: string; apartmentNumber: string | null }>
  fees: Array<{
    id: string
    name: string
    feeTypeName: string
    mandatory: boolean
    periodLabel: string
  }>
}

export type HouseholdStatisticsReport = {
  household: { id: string; code: string; apartmentNumber: string | null }
  items: Array<{
    householdFeeId: string
    feeId: string
    feeName: string
    feeTypeName: string
    periodLabel: string
    amountDue: string
    amountCollected: string
    amountOutstanding: string
    paymentStatus: 'PAID' | 'PARTIALLY_PAID' | 'UNPAID'
    payments: Array<{
      id: string
      amount: string
      recordedAt: string
      status: 'ACTIVE' | 'ADJUSTED' | 'CANCELLED'
    }>
  }>
  totals: {
    amountDue: string
    amountCollected: string
    amountOutstanding: string
    obligations: number
    paid: number
    partiallyPaid: number
    unpaid: number
  }
  voluntaryFeesNotTracked: number
  contributionTotal: string
  contributions: Array<{ id: string; feeId: string; feeName: string; amount: string; recordedAt: string; status: string }>
}

export const householdStatisticsApi = {
  options: (signal?: AbortSignal) =>
    request<HouseholdStatisticsOptions>('/api/statistics/households/options', 'GET', undefined, signal),
  report: (householdId: string, feeId: string, signal?: AbortSignal) => {
    const query = new URLSearchParams({ householdId })
    if (feeId) query.set('feeId', feeId)
    return request<HouseholdStatisticsReport>(
      `/api/statistics/households?${query}`,
      'GET',
      undefined,
      signal,
    )
  },
}
