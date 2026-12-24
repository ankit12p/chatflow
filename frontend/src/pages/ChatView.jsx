import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { Client } from '@stomp/stompjs'
import { useAuth } from '../context/AuthContext.jsx'
import { getRoom, getOnlineUsers } from '../api/rooms.js'
import { getHistory } from '../api/messages.js'

function wsUrl() {
  const apiUrl = import.meta.env.VITE_API_URL
  if (apiUrl) {
    const ws = apiUrl.replace(/^https:/, 'wss:').replace(/^http:/, 'ws:')
    return `${ws}/ws`
  }
  const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  return `${proto}//${window.location.host}/ws`
}

export default function ChatView() {
  const { roomId } = useParams()
  const { token, user } = useAuth()

  const [room, setRoom] = useState(null)
  const [messages, setMessages] = useState([])
  const [onlineCount, setOnlineCount] = useState(0)
  const [connected, setConnected] = useState(false)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [draft, setDraft] = useState('')
  const [sending, setSending] = useState(false)

  const stompRef = useRef(null)
  const endRef = useRef(null)

  // --- Load room + history + online count on mount ---
  useEffect(() => {
    let cancelled = false
    setLoading(true)
    setError(null)
    setMessages([])
    setRoom(null)

    Promise.all([
      getRoom(roomId),
      getHistory(roomId, { page: 0, size: 100 }),
      getOnlineUsers(roomId).catch(() => ({ count: 0 })),
    ])
      .then(([roomData, history, onlineData]) => {
        if (cancelled) return
        setRoom(roomData)
        // Backend returns DESC (newest first); reverse for display order.
        setMessages([...history.content].reverse())
        setOnlineCount(onlineData?.count ?? 0)
        setLoading(false)
      })
      .catch((err) => {
        if (cancelled) return
        setError(err.message || 'Failed to load room')
        setLoading(false)
      })

    return () => {
      cancelled = true
    }
  }, [roomId])

  // --- STOMP connection lifecycle ---
  useEffect(() => {
    if (!token) return

    const client = new Client({
      brokerURL: wsUrl(),
      connectHeaders: { Authorization: `Bearer ${token}` },
      reconnectDelay: 3000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      onConnect: () => {
        setConnected(true)
        client.subscribe(`/topic/room.${roomId}`, (frame) => {
          try {
            const msg = JSON.parse(frame.body)
            setMessages((prev) => {
              if (prev.some((m) => m.id === msg.id)) return prev
              return [...prev, msg]
            })
          } catch (e) {
            console.error('Failed to parse STOMP message', e, frame.body)
          }
        })
      },
      onDisconnect: () => setConnected(false),
      onWebSocketClose: () => setConnected(false),
      onStompError: (frame) => {
        console.error('STOMP error', frame.headers?.message, frame.body)
        setError(frame.headers?.message || 'WebSocket error')
      },
    })

    client.activate()
    stompRef.current = client

    return () => {
      try {
        client.deactivate()
      } catch {
        // ignore
      }
      stompRef.current = null
    }
  }, [roomId, token])

  // --- Auto-scroll on new message ---
  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [messages])

  // --- Send ---
  function onSend(e) {
    e.preventDefault()
    const client = stompRef.current
    if (!client || !client.connected) return
    const text = draft.trim()
    if (!text) return
    setSending(true)
    try {
      client.publish({
        destination: `/app/rooms/${roomId}/send`,
        body: JSON.stringify({ content: text }),
        headers: { 'content-type': 'application/json' },
      })
      setDraft('')
    } finally {
      setSending(false)
    }
  }

  const headerMeta = useMemo(() => {
    const parts = []
    parts.push(connected ? '🟢 Connected' : '🔴 Disconnected')
    if (onlineCount > 0) parts.push(`${onlineCount} online`)
    return parts.join(' · ')
  }, [connected, onlineCount])

  if (loading) {
    return (
      <main className="chat-main">
        <p className="muted">Loading room...</p>
      </main>
    )
  }

  if (error && !room) {
    return (
      <main className="chat-main">
        <div className="error">{error}</div>
        <p>
          <Link to="/rooms" className="back-link">
            ← Back to rooms
          </Link>
        </p>
      </main>
    )
  }

  return (
    <main className="chat-main">
      <header className="chat-header">
        <Link to="/rooms" className="back-link">
          ← Rooms
        </Link>
        <div className="chat-title">
          <h1>{room?.name}</h1>
          <span className="chat-status">{headerMeta}</span>
        </div>
      </header>

      {error && <div className="error">{error}</div>}

      <div className="chat-messages">
        {messages.length === 0 && (
          <p className="muted">No messages yet. Say hi!</p>
        )}
        {messages.map((msg) => {
          const mine = msg.senderUsername === user?.username
          return (
            <div key={msg.id} className={`message ${mine ? 'mine' : 'theirs'}`}>
              <div className="message-meta">
                {!mine && (
                  <strong>{msg.senderDisplayName || msg.senderUsername}</strong>
                )}
                <span>{new Date(msg.sentAt).toLocaleTimeString()}</span>
              </div>
              <div className="message-bubble">{msg.content}</div>
            </div>
          )
        })}
        <div ref={endRef} />
      </div>

      <form className="chat-form" onSubmit={onSend}>
        <input
          type="text"
          value={draft}
          onChange={(e) => setDraft(e.target.value)}
          placeholder={connected ? 'Type a message...' : 'Connecting...'}
          disabled={!connected || sending}
          maxLength={2000}
          autoFocus
        />
        <button type="submit" disabled={!connected || !draft.trim() || sending}>
          Send
        </button>
      </form>
    </main>
  )
}