/**
 * Ai Query Assistant component/module.
 * This module has no dedicated props contract.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useState, type FormEvent } from 'react'
import { Badge, Button, Callout, Feedback, Input, SectionHeading } from '../../../components/ui'
import api from '../../../lib/axios'
import { billingErrorMessage } from '../../billing/utils'
import type { AssistantAnswer } from '../types'

const sampleQuestions = [
  'What is my outstanding balance?',
  'Show my overdue invoices',
  'What payments have I made?',
]

export function AiQueryAssistant() {
  const [question, setQuestion] = useState('')
  const [answer, setAnswer] = useState<AssistantAnswer | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  const submit = async (event?: FormEvent<HTMLFormElement>, prompt = question) => {
    event?.preventDefault()
    if (!prompt.trim()) return
    setQuestion(prompt)
    setError('')
    setLoading(true)
    try {
      const { data } = await api.post<AssistantAnswer>('/portal/assistant/query', { question: prompt })
      setAnswer(data)
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }

  return (
    <section className="space-y-4 rounded-card border border-border bg-surface p-5">
      <SectionHeading title="Ask about your account" subtitle="Answers use only invoices and payments linked to your portal." />
      <div className="flex flex-wrap gap-2">
        {sampleQuestions.map((prompt) => (
          <Button
            key={prompt}
            type="button"
            variant="secondary"
            className="h-auto min-h-[38px] px-3 py-2 text-xs"
            disabled={loading}
            onClick={() => void submit(undefined, prompt)}
          >
            {prompt}
          </Button>
        ))}
      </div>
      <form className="flex items-end gap-3" onSubmit={(event) => void submit(event)}>
        <Input
          label="Question"
          value={question}
          onChange={(event) => setQuestion(event.target.value)}
          placeholder="Ask about an invoice or payment"
          maxLength={2000}
        />
        <Button type="submit" isLoading={loading} loadingText="Thinking...">Ask</Button>
      </form>
      {error && <Feedback type="error" message={error} />}
      {answer && (
        <div className="space-y-3">
          {answer.outOfScope
            ? <Callout variant="warning" title="Outside portal scope">{answer.answer}</Callout>
            : <div className="rounded-input border border-border bg-canvas p-4 text-sm leading-6">{answer.answer}</div>}
          {answer.referencedInvoices.length > 0 && (
            <div className="flex flex-wrap items-center gap-2">
              <span className="text-xs font-semibold uppercase tracking-wide text-muted">Invoices</span>
              {answer.referencedInvoices.map((invoice) => (
                <Badge key={invoice.id} status={invoice.status === 'OVERDUE' ? 'warning' : 'neutral'}
                  label={`${invoice.invoiceNumber} · ${invoice.status}`} />
              ))}
            </div>
          )}
        </div>
      )}
    </section>
  )
}
