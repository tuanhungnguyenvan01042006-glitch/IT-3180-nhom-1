import { request } from '../api'

export type FeeStatisticsItem = {
  feeTypeId: string
  feeTypeName: string
  mandatory: boolean
  feeId: string
  feeName: string
  collectionPeriodId: string
  periodMonth: string | null
  startsOn: string | null
  endsOn: string | null
  amountDue: string
  amountCollected: string | null
  amountOutstanding: string
  householdObligations: number | null
  householdsPaid: number | null
  householdsPartiallyPaid: number | null
  householdsUnpaid: number | null
  collectionTrackingStatus: 'TRACKED' | 'NOT_TRACKED'
}

export type FeeStatisticsReport = {
  items: FeeStatisticsItem[]
  totals: {
    amountDue: string
    amountCollected: string
    amountOutstanding: string
    householdObligations: number
    householdsPaid: number
    householdsPartiallyPaid: number
    householdsUnpaid: number
    voluntaryFeesNotTracked: number
  }
}

export type FeeStatisticsOptions = {
  feeTypes: Array<{ id: string; name: string; mandatory: boolean }>
  collectionPeriods: Array<{
    id: string
    periodMonth: string | null
    startsOn: string | null
    endsOn: string | null
  }>
}

export type FeeStatisticsFilters = {
  feeTypeId: string
  collectionPeriodId: string
  mandatory: '' | 'true' | 'false'
}

export const feeStatisticsApi = {
  report: (filters: FeeStatisticsFilters, signal?: AbortSignal) => {
    const query = new URLSearchParams()
    for (const [key, value] of Object.entries(filters)) if (value) query.set(key, value)
    const suffix = query.size > 0 ? `?${query}` : ''
    return request<FeeStatisticsReport>(`/api/statistics/fees${suffix}`, 'GET', undefined, signal)
  },
  options: (signal?: AbortSignal) =>
    request<FeeStatisticsOptions>('/api/statistics/fees/options', 'GET', undefined, signal),
}
