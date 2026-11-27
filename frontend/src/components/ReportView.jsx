import Charts from './Charts.jsx'
import { levelClass, number, date } from './format.js'

function Stat({ label, value, note }) {
  return (
    <div className="stat">
      <span>{label}</span>
      <strong>{value}</strong>
      {note && <small>{note}</small>}
    </div>
  )
}

const orDash = (v, suffix = '') => (v === null || v === undefined ? '—' : `${v}${suffix}`)

export default function ReportView({ report, history }) {
  const { data, metrics, popularity } = report
  const level = levelClass(report.score)

  return (
    <section>
      <div className="card summary">
        <div className={`gauge ${level}`} style={{ '--value': report.score }}>
          <div><strong>{report.score}</strong><span>out of 100</span></div>
        </div>
        <div>
          <h2><a href={data.htmlUrl} target="_blank" rel="noreferrer">{data.fullName}</a></h2>
          <p className="muted">{data.description}</p>
          <p>
            <span className={`badge ${level}`}>{report.classification}</span>
            <span className="recommendation">{report.recommendation}</span>
          </p>
          <p>{report.summary}</p>
          {report.rawScore !== report.score && (
            <p className="muted">Weighted score was {report.rawScore}; a risk rule capped it at {report.score}.</p>
          )}
          <p className="muted">Analyzed {date(report.analyzedAt)}</p>
        </div>
      </div>

      <div className="card">
        <h3>Stars vs. real health</h3>
        {[['Popularity (stars only)', popularity.score, 'neutral'], ['Maturity score', report.score, level]].map(([label, value, cls]) => (
          <div className="bar-row" key={label}>
            <span>{label}</span>
            <div className="bar"><div className={cls} style={{ width: `${value}%` }} /></div>
            <b>{value}</b>
          </div>
        ))}
        <p><b>{popularity.level}</b> ({number(data.stars)} stars). {popularity.verdict}</p>
        <p className="muted">Popularity uses a logarithmic scale: 100,000 stars equals 100. Stars and forks together are only 5 of the 100 maturity points.</p>
      </div>

      <div className="stats">
        <Stat label="Stars" value={number(data.stars)} />
        <Stat label="Forks" value={number(data.forks)} />
        <Stat label="Watchers" value={number(data.watchers)} />
        <Stat label="Contributors" value={`${number(data.contributors.length)}${data.contributorsTruncated ? '+' : ''}`} note="bots excluded" />
        <Stat label="Bus factor" value={metrics.busFactor || '—'} note={metrics.concentrationBasis} />
        <Stat label="Top contributor share" value={metrics.busFactor ? `${Math.round(metrics.topContributorShare * 100)}%` : '—'} />
        <Stat label="Commits (90 days)" value={`${number(data.commits90d)}${data.commitsTruncated ? '+' : ''}`} />
        <Stat label="Last commit" value={orDash(metrics.daysSinceLastCommit, ' d ago')} />
        <Stat label="Last release" value={orDash(metrics.daysSinceLastRelease, ' d ago')} />
        <Stat label="Releases (12 months)" value={metrics.releasesLastYear} />
        <Stat label="Open issues" value={data.issues ? number(data.issues.openIssues) : '—'} note="pull requests excluded" />
        <Stat label="License" value={data.licenseId === 'NOASSERTION' ? 'Custom' : data.licenseId || 'None'} />
      </div>

      <div className="two">
        <div className="card">
          <h3>Risks</h3>
          {report.risks.length ? <ul>{report.risks.map((r) => <li key={r}>{r}</li>)}</ul> : <p>No rule-based risks triggered.</p>}
        </div>
        <div className="card">
          <h3>Strengths</h3>
          {report.strengths.length ? <ul>{report.strengths.map((s) => <li key={s}>{s}</li>)}</ul> : <p>No standout strengths.</p>}
        </div>
      </div>

      <div className="card">
        <h3>Score breakdown</h3>
        {report.categories.map((c) => (
          <details key={c.key}>
            <summary className="bar-row">
              <span>{c.name}</span>
              <div className="bar"><div className="neutral" style={{ width: `${c.available ? (c.earned / c.max) * 100 : 0}%` }} /></div>
              <b>{c.available ? `${c.earned} / ${c.max}` : 'n/a'}</b>
            </summary>
            <ul>{c.details.map((d) => <li key={d}>{d}</li>)}</ul>
          </details>
        ))}
        <p className="muted">Select a row to see how its points were awarded.</p>
      </div>

      <Charts report={report} history={history} />

      {data.warnings.length > 0 && (
        <div className="card note">
          <h3>Data notes</h3>
          <ul>{data.warnings.map((w) => <li key={w}>{w}</li>)}</ul>
        </div>
      )}
    </section>
  )
}
