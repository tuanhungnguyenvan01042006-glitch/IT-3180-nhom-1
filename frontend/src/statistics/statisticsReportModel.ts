import type { FeeStatisticsItem, FeeStatisticsReport } from './feeStatisticsApi'
import type { HouseholdStatisticsReport } from './householdStatisticsApi'

type Transaction = { id: string; amount: string; recordedAt: string; status: string }
type Obligation = HouseholdStatisticsReport['items'][number]
export type ReportRow = { fee: FeeStatisticsItem; received: string | null; obligation?: Obligation; transactions?: Transaction[] }

export function minorUnits(value: string) {
  const [whole, fraction = ''] = value.split('.')
  return BigInt(whole) * 100n + BigInt(fraction.padEnd(2, '0'))
}

export function sumMoney(amounts: string[]) {
  const sum = amounts.reduce((total, amount) => total + minorUnits(amount), 0n)
  return `${sum / 100n}.${String(sum % 100n).padStart(2, '0')}`
}

export function getReportRows(report: FeeStatisticsReport, household: HouseholdStatisticsReport | null, mandatory: boolean): ReportRow[] {
  if (!household) return report.items.map(fee => ({ fee, received: fee.amountCollected }))
  const fees = new Map(report.items.map(fee => [fee.feeId, fee]))
  if (mandatory) {
    return household.items.flatMap(obligation => {
      const fee = fees.get(obligation.feeId)
      if (!fee) return []
      return [{ fee, received: obligation.amountCollected, obligation, transactions: obligation.payments }]
    })
  }
  const byCampaign = new Map<string, Transaction[]>()
  for (const contribution of household.contributions) {
    if (!fees.has(contribution.feeId)) continue
    const transactions = byCampaign.get(contribution.feeId) ?? []
    transactions.push(contribution)
    byCampaign.set(contribution.feeId, transactions)
  }
  return report.items.flatMap(fee => {
    const transactions = byCampaign.get(fee.feeId)
    if (!transactions) return []
    const received = sumMoney(transactions.filter(item => item.status !== 'CANCELLED').map(item => item.amount))
    return [{ fee, received, transactions }]
  })
}

export function outstanding(row: ReportRow) {
  return row.obligation?.amountOutstanding ?? row.fee.amountOutstanding
}
