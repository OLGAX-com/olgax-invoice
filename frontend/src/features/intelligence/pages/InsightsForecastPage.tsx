/**
 * Insights Forecast Page component/module.
 * This module has no dedicated props contract.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useEffect, useState } from 'react'
import { Badge, Button, Callout, DataTable, EmptyState, Feedback, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../../billing/utils'
import type { CashFlowForecast } from '../types'

export function InsightsForecastPage() {
  const { user } = useAuth()
  const currency = user?.currency ?? 'USD'
  const [forecast, setForecast] = useState<CashFlowForecast | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    api.get<CashFlowForecast>('/intelligence/forecast')
      .then(({ data }) => setForecast(data))
      .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
  }, [])

  const refresh = async () => {
    setError('')
    setLoading(true)
    try {
      const { data } = await api.post<CashFlowForecast>('/intelligence/forecast/refresh')
      setForecast(data)
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeading title="Cash-flow forecast" subtitle="A 90-day projection with historical trend confidence bands."
        action={<Button onClick={() => void refresh()} isLoading={loading} loadingText="Recalculating...">Recalculate forecast</Button>} />
      {error && <Feedback type="error" message={error} />}
      {!forecast && !error && <p className="text-sm text-muted">Calculating forecast...</p>}
      {forecast && (
        <>
          <Callout title="Projected net cash flow">
            {money(forecast.projectedNetCashFlow, currency)} for the next 90 days. Forecast refreshed {new Date(forecast.forecastRunDate).toLocaleString()}.
          </Callout>
          <section className="space-y-3">
            <h2 className="font-semibold text-text">Projection periods</h2>
            {forecast.projections.length
              ? <DataTable headers={['Target date', 'Projected inflow', 'Projected outflow', 'Net confidence range']}>
                {forecast.projections.map((projection) => (
                  <tr key={projection.targetDate}>
                    <td className="px-4 py-3">{projection.targetDate}</td>
                    <td className="px-4 py-3">{money(projection.projectedInflow, currency)}</td>
                    <td className="px-4 py-3">{money(projection.projectedOutflow, currency)}</td>
                    <td className="px-4 py-3">{money(projection.confidenceLower, currency)} – {money(projection.confidenceUpper, currency)}</td>
                  </tr>
                ))}
              </DataTable>
              : <EmptyState title="No forecast periods" description="A forecast will be available after recalculation." />}
          </section>
          <section className="space-y-3">
            <h2 className="font-semibold text-text">Business anomaly alerts</h2>
            {forecast.anomalies.length
              ? forecast.anomalies.map((anomaly) => (
                <div key={anomaly} className="flex items-start gap-3 rounded-input border border-border bg-surface p-4">
                  <Badge status="warning" label="Review" />
                  <p className="text-sm text-text">{anomaly}</p>
                </div>
              ))
              : <EmptyState title="No anomalies detected" description="The latest 12-week revenue and expense patterns are within the expected range." />}
          </section>
        </>
      )}
    </div>
  )
}
