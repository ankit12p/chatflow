import { useEffect, useState } from 'react'
import { searchUsers } from '../api/users.js'

export default function SearchUsers() {
  const [query, setQuery] = useState('')
  const [results, setResults] = useState([])
  const [total, setTotal] = useState(0)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)

  useEffect(() => {
    const trimmed = query.trim()
    if (!trimmed) {
      setResults([])
      setTotal(0)
      setError(null)
      return
    }
    const timer = setTimeout(async () => {
      setLoading(true)
      setError(null)
      try {
        const data = await searchUsers(trimmed, { page: 0, size: 10 })
        setResults(data.content)
        setTotal(data.totalElements)
      } catch (err) {
        setError(err.message || 'Search failed')
        setResults([])
      } finally {
        setLoading(false)
      }
    }, 300)
    return () => clearTimeout(timer)
  }, [query])

  return (
    <main className="search-users-main">
      <h1>Find people</h1>
      <div className="search-box">
        <input
          type="text"
          placeholder="Search by username or display name"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          autoFocus
        />
      </div>

      {error && <div className="error">{error}</div>}

      {!query.trim() && (
        <p className="muted">
          Start typing to search for people. Friend requests and one-to-one
          messaging are coming in the next stages.
        </p>
      )}

      {loading && <p className="muted">Searching...</p>}

      {!loading && query.trim() && results.length === 0 && !error && (
        <p className="muted">No users match &quot;{query.trim()}&quot;.</p>
      )}

      {!loading && results.length > 0 && (
        <>
          <p className="muted">
            {total} result{total === 1 ? '' : 's'}
          </p>
          <ul className="user-search-list">
            {results.map((u) => (
              <li key={u.id} className="user-search-item">
                <div className="user-search-avatar">
                  {(u.displayName || u.username)[0].toUpperCase()}
                </div>
                <div className="user-search-info">
                  <div className="user-search-name">
                    {u.displayName || u.username}
                  </div>
                  <div className="user-search-username">@{u.username}</div>
                </div>
                <div className="user-search-actions">
                  <span className="badge-coming">Friend requests coming soon</span>
                </div>
              </li>
            ))}
          </ul>
        </>
      )}
    </main>
  )
}