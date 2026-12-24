import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  listPublicRooms,
  listMyRooms,
  createRoom,
  joinRoom,
  deleteRoom,
  leaveRoom,
} from '../api/rooms.js'
import { useAuth } from '../context/AuthContext.jsx'
import Avatar from '../components/Avatar.jsx'

export default function RoomsPage() {
  const { user } = useAuth()
  const [myRooms, setMyRooms] = useState([])
  const [publicRooms, setPublicRooms] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  const [name, setName] = useState('')
  const [description, setDescription] = useState('')
  const [isPrivate, setIsPrivate] = useState(false)
  const [creating, setCreating] = useState(false)
  const [createError, setCreateError] = useState(null)
  const [busyRoomId, setBusyRoomId] = useState(null)

  const navigate = useNavigate()

  async function reload() {
    setLoading(true)
    setError(null)
    try {
      const [mine, pub] = await Promise.all([listMyRooms(), listPublicRooms()])
      setMyRooms(Array.isArray(mine) ? mine : [])
      setPublicRooms(Array.isArray(pub) ? pub : [])
    } catch (err) {
      setError(err.message || 'Failed to load rooms')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    reload()
  }, [])

  async function onCreate(e) {
    e.preventDefault()
    setCreating(true)
    setCreateError(null)
    try {
      const payload = {
        name: name.trim(),
        description: description.trim() || undefined,
        isPrivate,
      }
      await createRoom(payload)
      setName('')
      setDescription('')
      setIsPrivate(false)
      await reload()
    } catch (err) {
      setCreateError(err.message || 'Failed to create room')
    } finally {
      setCreating(false)
    }
  }

  async function onJoin(roomId) {
    setError(null)
    setBusyRoomId(roomId)
    try {
      await joinRoom(roomId)
      await reload()
    } catch (err) {
      setError(err.message || 'Failed to join room')
    } finally {
      setBusyRoomId(null)
    }
  }

  async function onLeave(roomId) {
    setError(null)
    setBusyRoomId(roomId)
    try {
      await leaveRoom(roomId)
      await reload()
    } catch (err) {
      setError(err.message || 'Failed to leave room')
    } finally {
      setBusyRoomId(null)
    }
  }

  async function onDelete(roomId) {
    setError(null)
    setBusyRoomId(roomId)
    try {
      await deleteRoom(roomId)
      await reload()
    } catch (err) {
      setError(err.message || 'Failed to delete room')
    } finally {
      setBusyRoomId(null)
    }
  }

  const myRoomIds = new Set(myRooms.map((r) => r.id))
  const joinablePublicRooms = publicRooms.filter((r) => !myRoomIds.has(r.id))

  return (
    <main className="rooms-main">
      <h1>Rooms</h1>

      <section className="rooms-section">
        <h2>Create a room</h2>
        <form onSubmit={onCreate} className="create-room-form">
          <input
            type="text"
            placeholder="Room name"
            value={name}
            onChange={(e) => setName(e.target.value)}
            required
            minLength={3}
            maxLength={100}
          />
          <input
            type="text"
            placeholder="Description (optional)"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            maxLength={500}
          />
          <label className="checkbox-label">
            <input
              type="checkbox"
              checked={isPrivate}
              onChange={(e) => setIsPrivate(e.target.checked)}
            />
            Private (members must be added by owner)
          </label>
          {createError && <div className="error">{createError}</div>}
          <button type="submit" disabled={creating}>
            {creating ? 'Creating...' : 'Create'}
          </button>
        </form>
      </section>

      {error && <div className="error">{error}</div>}

      <section className="rooms-section">
        <h2>My rooms ({myRooms.length})</h2>
        {loading && <p className="muted">Loading...</p>}
        {!loading && myRooms.length === 0 && (
          <p className="muted">
            You&apos;re not in any rooms yet. Create one above or join a public room below.
          </p>
        )}
        <div className="room-grid">
          {myRooms.map((room) => {
            const isOwner = room.createdByUsername === user?.username
            const busy = busyRoomId === room.id
            return (
              <div key={room.id} className="room-card">
                <div className="room-card-header">
                  <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                    <Avatar name={room.name} size={28} />
                    <strong>{room.name}</strong>
                  </div>
                  {room.isPrivate && <span className="badge">Private</span>}
                </div>
                {room.description && <p className="room-desc">{room.description}</p>}
                <div className="room-meta">
                  {room.memberCount} member{room.memberCount === 1 ? '' : 's'} · created by{' '}
                  {room.createdByUsername}
                </div>
                <div className="room-actions" style={{ display: 'flex', gap: '0.45rem', flexWrap: 'wrap' }}>
                  <button type="button" onClick={() => navigate(`/rooms/${room.id}`)} disabled={busy}>
                    Open
                  </button>
                  {isOwner ? (
                    <button type="button" onClick={() => onDelete(room.id)} disabled={busy}>
                      {busy ? 'Deleting...' : 'Delete'}
                    </button>
                  ) : (
                    <button type="button" onClick={() => onLeave(room.id)} disabled={busy}>
                      {busy ? 'Leaving...' : 'Leave'}
                    </button>
                  )}
                </div>
              </div>
            )
          })}
        </div>
      </section>

      <section className="rooms-section">
        <h2>Public rooms ({joinablePublicRooms.length})</h2>
        {!loading && joinablePublicRooms.length === 0 && (
          <p className="muted">No public rooms available to join.</p>
        )}
        <div className="room-grid">
          {joinablePublicRooms.map((room) => {
            const busy = busyRoomId === room.id
            return (
              <div key={room.id} className="room-card">
                <div className="room-card-header">
                  <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                    <Avatar name={room.name} size={28} />
                    <strong>{room.name}</strong>
                  </div>
                </div>
                {room.description && <p className="room-desc">{room.description}</p>}
                <div className="room-meta">
                  {room.memberCount} member{room.memberCount === 1 ? '' : 's'} · created by{' '}
                  {room.createdByUsername}
                </div>
                <div className="room-actions">
                  <button type="button" onClick={() => onJoin(room.id)} disabled={busy}>
                    {busy ? 'Joining...' : 'Join'}
                  </button>
                </div>
              </div>
            )
          })}
        </div>
      </section>
    </main>
  )
}