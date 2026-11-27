export const levelClass = (score) => (score >= 75 ? 'high' : score >= 50 ? 'mid' : 'low')
export const number = (n) => n.toLocaleString('en-US')
export const date = (iso) => (iso ? new Date(iso).toLocaleDateString(undefined, { dateStyle: 'medium' }) : '—')
