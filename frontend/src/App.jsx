import { useEffect, useState } from 'react'
import { analyze, getHistory, getReport, deleteEntry } from './api.js'
import ReportView from './components/ReportView.jsx'
import History from './components/History.jsx'

const EXAMPLES = ['kubernetes/kubernetes', 'hashicorp/terraform', 'prometheus/prometheus', 'grafana/grafana', 'helm/helm']

export default function App() {
  const [url, setUrl] = useState('')
  const [report, setReport] = useState(null)
  const [history, setHistory] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const refresh = () => getHistory().then(setHistory)

  useEffect(() => { refresh().catch((e) => setError(e.message)) }, [])

  async function run(task) {
    setLoading(true)
    setError('')
    try {
      await task()
    } catch (e) {
      setError(e.message)
    } finally {
      setLoading(false)
    }
  }

  const submit = (event) => {
    event.preventDefault()
    if (!url.trim()) return
    run(async () => {
      setReport(null)
      setReport(await analyze(url.trim()))
      await refresh()
    })
  }

  return (
    <div className="page">
      <header>
        <h1>Infrastructure Project Maturity Assessment</h1>
        <p>Judge a GitHub project by maintenance and sustainability, not only by stars.</p>
      </header>

      <form onSubmit={submit} className="search">
        <input value={url} onChange={(e) => setUrl(e.target.value)} aria-label="Repository URL"
               placeholder="https://github.com/owner/repository" />
        <button disabled={loading}>{loading ? 'Analyzing…' : 'Analyze'}</button>
      </form>
      <div className="examples">
        Try:
        {EXAMPLES.map((x) => (
          <button key={x} type="button" onClick={() => setUrl(x)}>{x}</button>
        ))}
      </div>

      {error && <div className="error" role="alert">{error}</div>}
      {loading && <div className="card">Collecting data from GitHub. Large repositories can take up to a minute.</div>}
      {report && <ReportView report={report} history={history} />}

      <History
        items={history}
        busy={loading}
        onOpen={(id) => run(async () => { setReport(await getReport(id)); window.scrollTo(0, 0) })}
        onDelete={(id) => run(async () => { await deleteEntry(id); await refresh() })}
      />
    </div>
  )
}
