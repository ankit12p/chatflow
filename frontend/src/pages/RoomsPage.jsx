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

export default function RoomsPage() {
  const [myRooms, setMyRooms] = useState([])
  const [publicRooms, setPublicRooms] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(new Set())

  const [name, setName] = useState('')
  const [description, setDescription] = useState('')
  const [isPrivate, setIsPrivate] = useState(false)
  const [creating, setCreating] = useState(false)
  const [createError, setCreateError] = useState(null)

  const navigate = useNavigate()
  const { user } = useAuth()

  async function reload() {
    setLoading(true)
    setError(null)
    try {
      const [mine, pub] = await Promise.all([listMyRooms(), listPublicRooms()])
      setMyRooms(mine)
      setPublicRooms(pub)
    } catch (err) {
      setError(err.message || 'Failed to load rooms')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { reload() }, [])

  async function onCreate(e) {
    e.preventDefault()
    setCreating(true)
    setCreateError(null)
    try {
      await createRoom({
        name: name.trim(),
        description: description.trim() || undefined,
        isPrivate,
      })
      setName(''); setDescription(''); setIsPrivate(false)
      await reload()
    } catch (err) {
      setCreateError(err.message || 'Failed to create room')
    } finally {
      setCreating(false)
    }
  }

  async function onJoin(roomId) {
    setError(null)
    try { await joinRoom(roomId); await reload() }
    catch (err) { setError(err.message || 'Failed to join room') }
  }

  async function onDelete(roomId, roomName) {
    if (!confirm(`Delete room "${roomName}"? All messages will be lost.`)) return
    setError(null)
    setBusy(prev => new Set(prev).add(roomId))
    try { await deleteRoom(roomId); await reload() }
    catch (err) { setError(err.message || 'Failed to delete room') }
    finally {
      setBusy(prev => { const n = new Set(prev); n.delete(roomId); return n })
    }
  }

  async function onLeave(roomId, roomName) {
    if (!confirm(`Leave room "${roomName}"?`)) return
    setError(null)
    setBusy(prev => new Set(prev).add(roomId))
    try { await leaveRoom(roomId); await reload() }
    catch (err) { setError(err.message || 'Failed to leave room') }
    finally {
      setBusy(prev => { const n = new Set(prev); n.delete(roomId); return n })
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
          <input type="text" placeholder="Room name" value={name}
            onChange={(e) => setName(e.target.value)} required minLength={3} maxLength={100} />
          <input type="text" placeholder="Description (optional)" value={description}
            onChange={(e) => setDescription(e.target.value)} maxLength={500} />
          <label className="checkbox-label">
            <input type="checkbox" checked={isPrivate}
              onChange={(e) => setIsPrivate(e.target.checked)} />
            Private (only owner can add members)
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
          <p className="muted">No rooms yet. Create one above or join a public room below.</p>
        )}
        <div className="room-grid">
          {myRooms.map((room) => {
            const isOwner = room.createdById === user?.id
            return (
              <div key={room.id} className="room-card">
                <div className="room-card-header">
                  <strong>{room.name}</strong>
                  {room.isPrivate && <span className="badge">Private</span>}
                </div>
                {room.description && <p className="room-desc">{room.description}</p>}
                <div className="room-meta">
                  {room.memberCount} member{room.memberCount === 1 ? '' : 's'} · created by{' '}
                  {room.createdByUsername}
                  {isOwner && <span className="owner-tag"> (you)</span>}
                </div>
                <div className="room-actions">
                  <button onClick={() => navigate(`/rooms/${room.id}`)}>Open</button>
                  {isOwner ? (
                    <button
                      className="btn-danger-outline"
                      disabled={busy.has(room.id)}
                      onClick={() => onDelete(room.id, room.name)}
                    >
                      {busy.has(room.id) ? '...' : 'Delete'}
                    </button>
                  ) : (
                    <button
                      className="btn-danger-outline"
                      disabled={busy.has(room.id)}
                      onClick={() => onLeave(room.id, room.name)}
                    >
                      {busy.has(room.id) ? '...' : 'Leave'}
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
          {joinablePublicRooms.map((room) => (
            <div key={room.id} className="room-card">
              <div className="room-card-header">
                <strong>{room.name}</strong>
              </div>
              {room.description && <p className="room-desc">{room.description}</p>}
              <div className="room-meta">
                {room.memberCount} member{room.memberCount === 1 ? '' : 's'} · created by{' '}
                {room.createdByUsername}
              </div>
              <div className="room-actions">
                <button onClick={() => onJoin(room.id)}>Join</button>
              </div>
            </div>
          ))}
        </div>
      </section>
    </main>
  )
}