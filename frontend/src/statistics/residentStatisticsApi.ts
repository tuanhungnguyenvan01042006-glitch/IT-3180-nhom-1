import { request } from '../api'

export type ResidentDistribution = {
  category: string
  label: string
  count: number
}

export type ResidentStatisticsReport = {
  asOfDate: string
  changePeriod: { fromDate: string | null; toDate: string | null }
  totals: { households: number; residents: number }
  genderDistribution: ResidentDistribution[]
  ageDistribution: ResidentDistribution[]
  residence: { temporaryStay: number; temporaryAbsence: number }
  changesByType: Array<{ type: string; label: string; count: number }>
  totalChanges: number
}

export function currentChangeTypes(items: ResidentStatisticsReport['changesByType']) {
  return items.filter(item => ['ADD', 'MOVE_IN', 'MOVE_OUT'].includes(item.type))
}

export const residentStatisticsApi = {
  report: (fromDate: string, toDate: string, signal?: AbortSignal) => {
    const query = new URLSearchParams({ fromDate, toDate })
    return request<ResidentStatisticsReport>(`/api/statistics/residents?${query}`, 'GET', undefined, signal)
  },
}
