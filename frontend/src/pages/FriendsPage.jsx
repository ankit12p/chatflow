import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { listFriends, removeFriend, addFriend, getSuggestions } from '../api/friends.js'

export default function FriendsPage() {
  const [friends, setFriends] = useState([])
  const [suggestions, setSuggestions] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [busyIds, setBusyIds] = useState(new Set())
  const navigate = useNavigate()

  async function reload() {
    setLoading(true)
    setError(null)
    try {
      const [friendsData, suggestionsData] = await Promise.all([
        listFriends(),
        getSuggestions(6).catch(() => []),
      ])
      setFriends(friendsData)
      setSuggestions(suggestionsData)
    } catch (err) {
      setError(err.message || 'Failed to load')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    reload()
  }, [])

  async function onRemove(userId, username) {
    if (!confirm(`Remove ${username} from friends?`)) return
    try {
      await removeFriend(userId)
      await reload()
    } catch (err) {
      setError(err.message || 'Failed to remove friend')
    }
  }

  async function onAddFromSuggestion(s) {
    setError(null)
    setBusyIds(prev => new Set(prev).add(s.userId))
    try {
      await addFriend(s.userId)
      await reload()
    } catch (err) {
      setError(err.message || 'Could not add friend')
    } finally {
      setBusyIds(prev => {
        const next = new Set(prev)
        next.delete(s.userId)
        return next
      })
    }
  }

  return (
    <main className="friends-main">
      <div className="friends-header">
        <h1>Friends</h1>
        <button className="btn-secondary" onClick={() => navigate('/users')}>
          + Find people
        </button>
      </div>

      {error && <div className="error">{error}</div>}

      {!loading && suggestions.length > 0 && (
        <section className="suggestions-section">
          <h2>People you may know</h2>
          <ul className="suggestions-list">
            {suggestions.map((s) => (
              <li key={s.userId} className="suggestion-item">
                <div className="user-search-avatar">
                  {(s.displayName || s.username)[0].toUpperCase()}
                </div>
                <div className="user-search-info">
                  <div className="user-search-name">
                    {s.displayName || s.username}
                  </div>
                  <div className="user-search-username">
                    @{s.username} · {s.reason}
                  </div>
                </div>
                <div className="friend-actions">
                  <button
                    className="btn-primary"
                    disabled={busyIds.has(s.userId)}
                    onClick={() => onAddFromSuggestion(s)}
                  >
                    {busyIds.has(s.userId) ? 'Adding...' : 'Add friend'}
                  </button>
                </div>
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className="friends-section">
        <h2>My friends ({friends.length})</h2>
        {loading && <p className="muted">Loading...</p>}
        {!loading && friends.length === 0 && !error && (
          <p className="muted">
            No friends yet. Use <strong>Find people</strong> to add someone.
          </p>
        )}
        {!loading && friends.length > 0 && (
          <ul className="friends-list">
            {friends.map((f) => (
              <li key={f.userId} className="friend-item">
                <div className="user-search-avatar">
                  {(f.displayName || f.username)[0].toUpperCase()}
                </div>
                <div className="user-search-info">
                  <div className="user-search-name">{f.displayName || f.username}</div>
                  <div className="user-search-username">@{f.username}</div>
                </div>
                <div className="friend-actions">
                  <button
                    className="btn-primary"
                    onClick={() => navigate(`/dm?with=${encodeURIComponent(f.username)}`)}
                  >
                    Message
                  </button>
                  <button
                    className="btn-danger-outline"
                    onClick={() => onRemove(f.userId, f.username)}
                  >
                    Remove
                  </button>
                </div>
              </li>
            ))}
          </ul>
        )}
      </section>
    </main>
  )
}