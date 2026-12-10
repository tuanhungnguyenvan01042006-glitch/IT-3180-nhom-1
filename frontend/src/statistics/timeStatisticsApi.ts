import { request } from '../api'

export type TimeStatisticsGroupBy = 'DAY' | 'MONTH' | 'YEAR'

export type TimeStatisticsReport = {
  from: string
  to: string
  groupBy: TimeStatisticsGroupBy
  points: Array<{
    bucket: string
    amountDue: string
    obligations: number
    amountCollected: string
    payments: number
  }>
  totals: {
    amountDue: string
    obligations: number
    amountCollected: string
    payments: number
  }
}

export const timeStatisticsApi = {
  report: (from: string, to: string, groupBy: TimeStatisticsGroupBy, signal?: AbortSignal) => {
    const query = new URLSearchParams({ from, to, groupBy })
    return request<TimeStatisticsReport>(`/api/statistics/time?${query}`, 'GET', undefined, signal)
  },
}
