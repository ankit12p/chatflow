import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { listFriends, removeFriend } from '../api/friends.js'

export default function FriendsPage() {
  const [friends, setFriends] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const navigate = useNavigate()

  async function reload() {
    setLoading(true)
    setError(null)
    try {
      const data = await listFriends()
      setFriends(data)
    } catch (err) {
      setError(err.message || 'Failed to load friends')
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

  return (
    <main className="friends-main">
      <div className="friends-header">
        <h1>Friends</h1>
        <button className="btn-secondary" onClick={() => navigate('/users')}>
          + Find people
        </button>
      </div>

      {error && <div className="error">{error}</div>}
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
    </main>
  )
}