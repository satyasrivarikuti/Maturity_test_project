import { levelClass, number, date } from './format.js'

export default function History({ items, busy, onOpen, onDelete }) {
  return (
    <div className="card">
      <h3>Analysis history</h3>
      {!items.length ? <p className="muted">No analyses yet. Enter a repository above to create the first one.</p> : (
        <div className="scroll">
          <table>
            <thead><tr><th>Repository</th><th>Stars</th><th>Score</th><th>Classification</th><th>Date</th><th></th></tr></thead>
            <tbody>
              {items.map((h) => (
                <tr key={h.id}>
                  <td>{h.repoName}</td>
                  <td>{number(h.stars)}</td>
                  <td><b>{h.score}</b></td>
                  <td><span className={`badge ${levelClass(h.score)}`}>{h.classification}</span></td>
                  <td>{date(h.analyzedAt)}</td>
                  <td className="actions">
                    <button disabled={busy} onClick={() => onOpen(h.id)}>Open</button>
                    <button disabled={busy} onClick={() => onDelete(h.id)}>Delete</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}
