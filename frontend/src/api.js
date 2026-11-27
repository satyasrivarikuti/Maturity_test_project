async function request(path, options) {
  let res
  try {
    res = await fetch(path, options)
  } catch {
    throw new Error('Cannot reach the backend. Is Spring Boot running on port 8080?')
  }
  if (res.status === 204) return null
  const body = await res.json().catch(() => null)
  if (!res.ok || body === null) {
    throw new Error(body?.message || `Request failed (HTTP ${res.status}). Check that the backend is running and see its console.`)
  }
  return body
}

export const analyze = (url) =>
  request('/api/analyze', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ url }) })
export const getHistory = () => request('/api/history')
export const getReport = (id) => request(`/api/history/${id}`)
export const deleteEntry = (id) => request(`/api/history/${id}`, { method: 'DELETE' })
