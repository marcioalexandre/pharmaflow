import React, { useCallback, useEffect, useRef, useState } from 'react'
import { createRoot } from 'react-dom/client'
import PatientTrackingPage from './PatientTrackingPage'
import './style.css'

type Medication = { id: number; name: string; availableStock: number }
type Item = { medicationId: number; name: string; quantity: number }
type Prescription = { id: string; ticketNumber: number; status: string; version: number; items: Item[] }
type Task = { id: string; type: string; prescription: Prescription }
async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch('/api' + path, init)
  if (!response.ok) { const body = await response.json().catch(() => ({})); throw new Error(body.detail || body.message || 'The request could not be completed.') }
  return response.json()
}
function Layout({ children }: { children: React.ReactNode }) { return <main className="app-shell"><header className="app-header"><a className="brand" href="/">Pharmacy Flow</a><nav aria-label="Main navigation"><a href="/">Staff</a><a href="/waiting-room">Waiting room</a><a href="/track">Order Tracking</a></nav></header>{children}</main> }
function TrackingLookup() {
  const showInterviewTickets = ['localhost', '127.0.0.1'].includes(window.location.hostname)
  const [value, setValue] = useState('')
  const [error, setError] = useState('')
  const [openTickets, setOpenTickets] = useState<Array<{ ticketNumber: number; status: string }>>([])
  const [ticketError, setTicketError] = useState('')
  const [loadingTickets, setLoadingTickets] = useState(true)

  useEffect(() => {
    if (!showInterviewTickets) return
    const load = () => Promise.all(['APPROVAL', 'PACKAGING', 'DELIVERY'].map(type => request<Task[]>(`/staff/tasks?type=${type}`)))
      .then(queues => {
        const tickets = new Map<number, string>()
        queues.flat().forEach(task => tickets.set(task.prescription.ticketNumber, task.prescription.status))
        setOpenTickets([...tickets].map(([ticketNumber, status]) => ({ ticketNumber, status })).sort((a, b) => a.ticketNumber - b.ticketNumber))
        setTicketError('')
      })
      .catch(() => setTicketError('Unable to load interview demo tickets right now.'))
      .finally(() => setLoadingTickets(false))
    void load()
    const timer = window.setInterval(load, 5000)
    return () => window.clearInterval(timer)
  }, [showInterviewTickets])

  function submit(event: React.FormEvent) {
    event.preventDefault()
    const enteredValue = value.trim()
    const uuid = '[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}'
    const directToken = enteredValue.match(new RegExp(`^${uuid}$`, 'i'))?.[0]
    let linkedToken: string | undefined
    try {
      linkedToken = new URL(enteredValue, window.location.origin).pathname.match(new RegExp(`/track/(${uuid})/?$`, 'i'))?.[1]
    } catch {
      linkedToken = undefined
    }
    const token = directToken ?? linkedToken
    if (!token) {
      setError('Enter the private tracking token or link provided when the prescription was created.')
      return
    }
    window.location.assign('/track/' + encodeURIComponent(token))
  }

  const statusLabels: Record<string, string> = {
    PENDING_APPROVAL: 'Waiting for pharmacist approval',
    APPROVED: 'Approved · awaiting preparation',
    PACKAGING: 'Preparing medication',
    READY_FOR_PICKUP: 'Ready for collection',
    CALLED: 'Called to the counter',
  }
  return <Layout>
    <section className="lookup-card">
      <p className="eyebrow">Patient order lookup</p>
      <h1 className="lookup-title">Order Tracking</h1>
      <p className="lookup-copy">Enter the private tracking token or paste the tracking link from the prescription confirmation.</p>
      <form className="lookup-form" onSubmit={submit}>
        <label htmlFor="tracking-token">Private tracking token or link</label>
        <input id="tracking-token" type="text" autoComplete="off" required value={value} onChange={event => { setValue(event.target.value); setError('') }} placeholder="Paste your tracking link or token" />
        {error && <p className="tracking-error" role="alert">{error}</p>}
        <button type="submit">View order status</button>
      </form>
    </section>
    {showInterviewTickets && <section className="open-tickets-section" aria-labelledby="open-tickets-title">
      <div className="open-tickets-heading"><div><p className="eyebrow">Interview demo</p><h2 id="open-tickets-title">Open tickets</h2></div><span className="refresh-note">Refreshes automatically</span></div>
      <p className="lookup-copy">A live overview of active orders. For a patient's private tracking view, use the token or link above.</p>
      {ticketError && <p className="tracking-error" role="alert">{ticketError}</p>}
      {loadingTickets && <p className="open-tickets-empty">Loading open tickets…</p>}
      {!loadingTickets && !ticketError && openTickets.length === 0 && <p className="open-tickets-empty">No open tickets right now.</p>}
      {openTickets.length > 0 && <ul className="open-ticket-list" aria-live="polite">{openTickets.map(ticket => <li key={ticket.ticketNumber}><strong>Ticket {String(ticket.ticketNumber).padStart(3, '0')}</strong><span>{statusLabels[ticket.status] ?? ticket.status.replaceAll('_', ' ')}</span></li>)}</ul>}
    </section>}
  </Layout>
}
function WaitingRoom() {
  const [tickets, setTickets] = useState<number[]>([])
  const [selectedTicket, setSelectedTicket] = useState<number | ''>('')
  const [error, setError] = useState('')

  useEffect(() => {
    const load = () => request<{ tickets: number[] }>('/waiting-room')
      .then(result => {
        setTickets(result.tickets)
        setSelectedTicket(current => current !== '' && result.tickets.includes(current) ? current : '')
        setError('')
      })
      .catch(() => setError('Unable to update called tickets.'))
    void load()
    const timer = window.setInterval(load, 5000)
    return () => window.clearInterval(timer)
  }, [])

  return <Layout>
    <section className="panel rounded-xl p-6">
      <h2 className="text-2xl font-semibold">Waiting room</h2>
      <label className="mt-5 flex max-w-sm flex-col gap-2" htmlFor="called-ticket">
        <span className="text-sm text-slate-600">Choose your ticket</span>
        <select id="called-ticket" value={selectedTicket} disabled={tickets.length === 0} onChange={event => setSelectedTicket(event.target.value ? Number(event.target.value) : '')}>
          <option value="">{tickets.length ? 'Select a ticket' : 'No tickets called yet'}</option>
          {tickets.map(ticket => <option key={ticket} value={ticket}>Ticket {ticket}</option>)}
        </select>
      </label>
      {error && <p role="alert" className="mt-4 text-red-700">{error}</p>}
      {selectedTicket !== '' && <p className="mt-6 text-sm text-slate-600">Please proceed to the counter</p>}
      <p className="mt-1 text-4xl font-bold" aria-live="polite">{selectedTicket !== '' ? `Ticket ${selectedTicket}` : 'Called tickets'}</p>
      <div className="mt-5 border-t border-slate-200 pt-4" aria-live="polite">
        <h3 className="text-sm font-medium text-slate-600">Currently called</h3>
        <p className="mt-2 text-xl font-semibold">{tickets.length ? tickets.map(ticket => ticket === selectedTicket ? <strong key={ticket} className="mr-3 text-green-400">{ticket}</strong> : <span key={ticket} className="mr-3">{ticket}</span>) : 'No tickets called yet.'}</p>
      </div>
    </section>
  </Layout>
}
function Staff() {
  const [catalog, setCatalog] = useState<Medication[]>([]); const [tasks, setTasks] = useState<Task[]>([]); const [type, setType] = useState('APPROVAL'); const [lines, setLines] = useState([{ medicationId: '', quantity: '1' }]); const [error, setError] = useState(''); const [result, setResult] = useState<{ticketNumber:number;trackingToken:string;status:string}>(); const [busy, setBusy] = useState(false)
  const key = useRef(crypto.randomUUID()); const signature = useRef('')
  const loadTasks = useCallback(() => request<Task[]>('/staff/tasks?type=' + type).then(setTasks).catch(e => setError(e.message)), [type])
  useEffect(() => { request<Medication[]>('/medications').then(setCatalog).catch(e => setError(e.message)) }, [])
  useEffect(() => { void loadTasks(); const t = setInterval(loadTasks, 5000); return () => clearInterval(t) }, [loadTasks])
  async function submit(event: React.FormEvent) {
    event.preventDefault(); const items = lines.map(x => ({ medicationId: Number(x.medicationId), quantity: Number(x.quantity) })); const body = JSON.stringify({items})
    if (signature.current && signature.current !== body) key.current = crypto.randomUUID(); signature.current = body
    setBusy(true); setError('')
    try { const data = await request<{ticketNumber:number;trackingToken:string;status:string}>('/prescriptions', { method:'POST', headers:{ 'Content-Type':'application/json', 'Idempotency-Key':key.current }, body }); setResult(data) } catch (e) { setError((e as Error).message) } finally { setBusy(false) }
  }
  async function action(id: string, name: string) { if ((name === 'reject' || name === 'deliver') && !confirm('Confirm this action?')) return; setBusy(true); setError(''); try { await request('/prescriptions/' + id + '/' + name, {method:'POST'}); await loadTasks() } catch (e) { setError((e as Error).message) } finally { setBusy(false) } }
  const buttons: Record<string, [string,string][]> = { APPROVAL:[['Approve','approve'],['Reject','reject']], PACKAGING:[['Start','start-packaging'],['Complete','complete-packaging']], DELIVERY:[['Call','call'],['Confirm delivery','deliver']] }
  return <Layout><aside className="interview-callout"><div><strong>Interview demo</strong><p>Create a prescription, then follow its live patient journey using the private tracking link from the confirmation.</p></div><a href="/track">Open Order Tracking</a></aside><p className="mb-4 text-sm text-slate-600">Demonstration staff access is unauthenticated. Use synthetic data only.</p>{error && <p role="alert" className="mb-4 text-red-700">{error}</p>}<section className="rounded-xl bg-white p-6 shadow-sm"><h2 className="text-xl font-semibold">Register prescription</h2><form onSubmit={submit} className="mt-4 space-y-3">{lines.map((line, i) => <div key={i} className="flex flex-wrap gap-3"><label>Medication <select required value={line.medicationId} onChange={e => setLines(lines.map((x,j)=>j===i?{...x,medicationId:e.target.value}:x))}><option value="">Select</option>{catalog.map(m => <option key={m.id} value={m.id}>{m.name} ({m.availableStock} available)</option>)}</select></label><label>Quantity <input required type="number" min="1" value={line.quantity} onChange={e => setLines(lines.map((x,j)=>j===i?{...x,quantity:e.target.value}:x))} /></label>{lines.length > 1 && <button type="button" onClick={() => setLines(lines.filter((_,j)=>j!==i))}>Remove</button>}</div>)}<button type="button" onClick={() => setLines([...lines,{medicationId:'',quantity:'1'}])}>Add medication</button> <button disabled={busy} type="submit">Submit prescription</button></form>{result && <div className="mt-4" role="status"><p>Ticket {result.ticketNumber}: {result.status.replaceAll('_',' ')}</p><a className="text-blue-800 underline" href={'/track/' + result.trackingToken}>Open private tracking link</a><p><button onClick={() => {setResult(undefined); key.current=crypto.randomUUID(); signature.current=''; setLines([{medicationId:'',quantity:'1'}])}}>Start a new prescription</button></p></div>}</section><section className="mt-6 rounded-xl bg-white p-6 shadow-sm"><h2 className="text-xl font-semibold">Staff tasks</h2><label>Queue <select value={type} onChange={e => setType(e.target.value)}><option>APPROVAL</option><option>PACKAGING</option><option>DELIVERY</option></select></label>{tasks.length === 0 && <p className="mt-4">No open tasks. New tasks may take a moment to appear.</p>}{tasks.map(t => <article key={t.id} className="mt-4 border-t border-slate-200 pt-4"><h3 className="font-semibold">Ticket {t.prescription.ticketNumber} — {t.prescription.status.replaceAll('_',' ')}</h3><ul>{t.prescription.items.map(i => <li key={i.medicationId}>{i.name}: {i.quantity}</li>)}</ul><div className="mt-2 flex gap-2">{buttons[type].filter(([,name]) => type !== 'PACKAGING' || (t.prescription.status === 'APPROVED' ? name === 'start-packaging' : name === 'complete-packaging')).filter(([,name]) => type !== 'DELIVERY' || (t.prescription.status === 'READY_FOR_PICKUP' ? name === 'call' : name === 'deliver')).map(([label,name]) => <button key={name} disabled={busy} onClick={() => action(t.prescription.id,name)}>{label}</button>)}</div></article>)}</section></Layout>
}
const path = window.location.pathname
createRoot(document.getElementById('root')!).render(<React.StrictMode>{path.startsWith('/track/') ? <PatientTrackingPage token={path.slice('/track/'.length)} request={request} /> : path === '/track' ? <TrackingLookup /> : path === '/waiting-room' ? <WaitingRoom /> : <Staff />}</React.StrictMode>)
