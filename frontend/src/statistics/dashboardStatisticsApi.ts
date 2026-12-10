import { request } from '../api'
import type { ResidentStatisticsReport } from './residentStatisticsApi'
import type { TimeStatisticsGroupBy } from './timeStatisticsApi'

export type DashboardTrendPoint = {
  bucket: string
  amountDue: string
  obligations: number
  amountCollected: string
  payments: number
}

export type DashboardStatisticsReport = {
  from: string
  to: string
  groupBy: TimeStatisticsGroupBy
  financial: {
    amountDue: string
    amountCollected: string
    amountOutstanding: string
  }
  paymentStatus: {
    obligations: number
    paid: number
    partiallyPaid: number
    unpaid: number
  }
  collectionTrend: DashboardTrendPoint[]
  residents: ResidentStatisticsReport
}

export const dashboardStatisticsApi = {
  report: (from: string, to: string, groupBy: TimeStatisticsGroupBy, signal?: AbortSignal) => {
    const query = new URLSearchParams({ from, to, groupBy })
    return request<DashboardStatisticsReport>(`/api/statistics/dashboard?${query}`, 'GET', undefined, signal)
  },
}
