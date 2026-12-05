import { useEffect, useRef, useState } from 'react'

type Tracking = { ticketNumber: number; status: string; version: number }
type Request = <T>(path: string) => Promise<T>

const steps = [
  { title: 'Prescription received', description: 'Medication reserved' },
  { title: 'Pharmacist approval', description: 'Prescription verified' },
  { title: 'Preparing medication', description: 'Our team is preparing your order' },
  { title: 'Ready for collection', description: 'Your order is ready at the pharmacy' },
]

const statusCopy: Record<string, string> = {
  RECEIVED: 'Prescription received',
  PENDING_APPROVAL: 'Waiting for pharmacist approval',
  APPROVED: 'Preparing your medication',
  PACKAGING: 'Preparing your medication',
  READY_FOR_PICKUP: 'Ready for collection',
  CALLED: 'Please proceed to the counter',
  DELIVERED: 'Medication collected',
  REJECTED: 'Please speak to a pharmacist',
  OUT_OF_STOCK: 'Please speak to a pharmacist',
}

const failureStatuses = new Set(['REJECTED', 'OUT_OF_STOCK'])

function currentStep(status: string): number {
  if (status === 'RECEIVED') return 0
  if (status === 'PENDING_APPROVAL') return 1
  if (status === 'APPROVED' || status === 'PACKAGING') return 2
  if (status === 'READY_FOR_PICKUP') return 3
  return 4
}

function HealthIcon() {
  return <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" className="health-icon"><path d="M20.8 8.7c0 5.2-8.8 11-8.8 11s-8.8-5.8-8.8-11A4.7 4.7 0 0 1 12 6.3a4.7 4.7 0 0 1 8.8 2.4Z" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round"/><path d="M5.5 12h3l1.5-3 2.2 6 1.7-3h4.6" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round"/></svg>
}

function CheckIcon() {
  return <svg aria-hidden="true" viewBox="0 0 20 20" fill="none"><path d="m5 10 3.2 3.2L15.5 6" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"/></svg>
}

function TrackingTimeline({ status }: { status: string }) {
  const active = currentStep(status)
  const completeCount = failureStatuses.has(status) ? 0 : active
  return <section className="tracking-progress" aria-label="Order progress">
    <div className="progress-track" role="img" aria-label={`${completeCount} of ${steps.length} order stages complete`}>
      {steps.map((step, index) => <span key={step.title} className={`progress-segment ${index < completeCount ? 'is-complete' : ''}`} />)}
    </div>
    <ol className="timeline">
      {steps.map((step, index) => {
        const done = !failureStatuses.has(status) && index < active
        const current = !failureStatuses.has(status) && index === active
        return <li key={step.title} className={`timeline-step ${done ? 'is-done' : ''} ${current ? 'is-current' : ''}`} aria-current={current ? 'step' : undefined}>
          <span className="timeline-marker">{done ? <CheckIcon /> : current ? <span className="current-dot" /> : <span className="future-dot" />}</span>
          <span className="timeline-copy"><span className="timeline-title">{step.title}</span><span className="timeline-description">{step.description}</span></span>
        </li>
      })}
    </ol>
  </section>
}

/** Displays a private, patient-safe tracking snapshot and keeps it current over SSE. */
export default function PatientTrackingPage({ token, request }: { token: string; request: Request }) {
  const [data, setData] = useState<Tracking>()
  const [connection, setConnection] = useState<'Connecting' | 'Live' | 'Reconnecting'>('Connecting')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const version = useRef(-1)

  useEffect(() => {
    let alive = true
    const snapshot = () => request<Tracking>('/tracking/' + encodeURIComponent(token))
      .then(next => {
        if (alive && next.version >= version.current) {
          version.current = next.version
          setData(next)
          setError('')
        }
      })
      .catch(() => { if (alive) setError('We could not load your order right now. Check your connection and try again.') })
      .finally(() => { if (alive) setLoading(false) })

    void snapshot()
    const stream = new EventSource('/api/tracking/' + encodeURIComponent(token) + '/events')
    stream.onopen = () => { setConnection('Live'); void snapshot() }
    stream.onerror = () => setConnection('Reconnecting')
    stream.addEventListener('status', event => {
      try {
        const next = JSON.parse((event as MessageEvent).data) as Tracking
        if (next.version >= version.current) {
          version.current = next.version
          setData(next)
          setError('')
        }
      } catch {
        setError('A live update could not be read. We are refreshing your order status.')
        void snapshot()
      }
    })
    const timer = window.setInterval(() => { void snapshot() }, 15000)
    return () => { alive = false; clearInterval(timer); stream.close() }
  }, [token, request])

  const status = data?.status ?? ''
  const ready = status === 'READY_FOR_PICKUP'
  const called = status === 'CALLED'
  const delivered = status === 'DELIVERED'
  const failed = failureStatuses.has(status)

  return <main className="patient-page">
    <article className="tracking-card" aria-live="polite">
      <header className="tracking-header">
        <HealthIcon />
        <h1>Pharmacy <span aria-hidden="true">—</span> Order Tracking</h1>
      </header>

      <div className="tracking-content">
        <div className="ticket-block">
          <p className="eyebrow">Your ticket number</p>
          {data && <p className="ticket-number">{String(data.ticketNumber).padStart(3, '0')}</p>}
          {data && <span className={`status-badge ${ready || called || delivered ? 'status-success' : failed ? 'status-error' : 'status-progress'}`}>
            <span className="badge-indicator" aria-hidden="true" />{statusCopy[status] ?? 'Order status updated'}
          </span>}
          {loading && !data && <p className="loading-copy">Loading your order…</p>}
          {error && <p className="tracking-error" role="alert">{error}</p>}
        </div>

        {data && !failed && <TrackingTimeline status={status} />}
        {ready && <p className="collection-notice"><CheckIcon />Your medication is ready for collection</p>}
        {called && <p className="collection-notice"><CheckIcon />Your number has been called. Please proceed to the counter.</p>}
        {delivered && <p className="collection-notice"><CheckIcon />Your medication has been collected. Thank you.</p>}
        {failed && <p className="exception-notice">Please speak to a pharmacist for help with your prescription.</p>}

        <div className="connection-status" aria-live="polite">
          <span className={`connection-indicator connection-${connection.toLowerCase()}`} aria-hidden="true" />
          {connection === 'Live' ? 'Live updates connected' : connection === 'Reconnecting' ? 'Connection lost — reconnecting' : 'Connecting to live updates'}
        </div>
      </div>

      <footer className="tracking-footer">Your order status updates automatically. Please wait for your number to be called.</footer>
    </article>
  </main>
}
