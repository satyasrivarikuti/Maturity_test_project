import {
  Chart as ChartJS, CategoryScale, LinearScale, BarElement, LineElement, PointElement,
  ArcElement, RadialLinearScale, Filler, Tooltip, Legend
} from 'chart.js'
import { Bar, Line, Doughnut, Radar } from 'react-chartjs-2'

ChartJS.register(CategoryScale, LinearScale, BarElement, LineElement, PointElement, ArcElement, RadialLinearScale, Filler, Tooltip, Legend)

const BLUE = '#2563eb'
const ORANGE = '#d97706'
const PALETTE = ['#2563eb', '#d97706', '#0d9488', '#7c3aed', '#db2777', '#9ca3af']
const options = { maintainAspectRatio: false, scales: { y: { beginAtZero: true } } }
const noLegend = { ...options, plugins: { legend: { display: false } } }

function Panel({ title, children, empty }) {
  return (
    <div className="card">
      <h3>{title}</h3>
      {empty ? <p className="muted">No data available.</p> : <div className="chart">{children}</div>}
    </div>
  )
}

/** Top five authors plus everyone else. */
function authorShares(data) {
  const recentTotal = data.recentAuthors.reduce((s, a) => s + a.contributions, 0)
  const list = [...(recentTotal >= 20 ? data.recentAuthors : data.contributors)]
    .sort((a, b) => b.contributions - a.contributions)
  const top = list.slice(0, 5)
  const rest = list.slice(5).reduce((s, a) => s + a.contributions, 0)
  if (rest > 0) top.push({ login: 'Everyone else', contributions: rest })
  return top
}

export default function Charts({ report, history }) {
  const { data, categories } = report
  const shares = authorShares(data)
  const releases = [...data.releases].sort((a, b) => a.publishedAt.localeCompare(b.publishedAt)).slice(-20)
  const gaps = releases.slice(1).map((r, i) => ({
    tag: r.tag,
    days: Math.round(((new Date(r.publishedAt) - new Date(releases[i].publishedAt)) / 86400000) * 10) / 10
  }))
  const past = history.filter((h) => h.repoName === data.fullName).reverse()
  const scored = categories.filter((c) => c.available)

  return (
    <div className="two">
      <Panel title="Weekly commits" empty={!data.weeklyCommits.length}>
        <Bar options={noLegend} data={{
          labels: data.weeklyCommits.map((w) => w.week),
          datasets: [{ label: 'Commits', data: data.weeklyCommits.map((w) => w.commits), backgroundColor: BLUE }]
        }} />
      </Panel>

      <Panel title="Who does the work" empty={!shares.length}>
        <Doughnut options={{ maintainAspectRatio: false, plugins: { legend: { position: 'right' } } }} data={{
          labels: shares.map((s) => s.login),
          datasets: [{ data: shares.map((s) => s.contributions), backgroundColor: PALETTE }]
        }} />
      </Panel>

      <Panel title="Issues opened vs. closed" empty={!data.issues}>
        {data.issues && <Line options={options} data={{
          labels: data.issues.monthly.map((m) => m.month),
          datasets: [
            { label: 'Opened', data: data.issues.monthly.map((m) => m.opened), borderColor: ORANGE, backgroundColor: ORANGE },
            { label: 'Closed', data: data.issues.monthly.map((m) => m.closed), borderColor: BLUE, backgroundColor: BLUE }
          ]
        }} />}
      </Panel>

      <Panel title="Days between releases (recent)" empty={!gaps.length}>
        <Bar options={noLegend} data={{
          labels: gaps.map((g) => g.tag),
          datasets: [{ label: 'Days since previous release', data: gaps.map((g) => g.days), backgroundColor: BLUE }]
        }} />
      </Panel>

      <Panel title="Category profile (% of maximum)">
        <Radar options={{ maintainAspectRatio: false, plugins: { legend: { display: false } }, scales: { r: { min: 0, max: 100 } } }} data={{
          labels: scored.map((c) => c.name.replace(' (stars and forks)', '')),
          datasets: [{ label: '% of maximum', data: scored.map((c) => Math.round((c.earned / c.max) * 100)),
                       borderColor: BLUE, backgroundColor: 'rgba(37,99,235,0.2)' }]
        }} />
      </Panel>

      <Panel title="Score history for this repository" empty={!past.length}>
        <Line options={{ ...noLegend, scales: { y: { min: 0, max: 100 } } }} data={{
          labels: past.map((h) => new Date(h.analyzedAt).toLocaleString(undefined, { dateStyle: 'short', timeStyle: 'short' })),
          datasets: [{ label: 'Maturity score', data: past.map((h) => h.score), borderColor: BLUE, backgroundColor: BLUE }]
        }} />
      </Panel>
    </div>
  )
}
