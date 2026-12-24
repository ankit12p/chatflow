import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { Client } from '@stomp/stompjs'
import { useAuth } from '../context/AuthContext.jsx'
import { getRoom, getOnlineUsers } from '../api/rooms.js'
import { getHistory } from '../api/messages.js'
import { relativeTime } from '../utils/time.js'
import Avatar from '../components/Avatar.jsx'
import MembersModal from '../components/MembersModal.jsx'

function wsUrl() {
  const apiUrl = import.meta.env.VITE_API_URL
  if (apiUrl) {
    const ws = apiUrl.replace(/^https:/, 'wss:').replace(/^http:/, 'ws:')
    return `${ws}/ws`
  }
  const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  return `${proto}//${window.location.host}/ws`
}

function formatTyping(typingUsers) {
  const names = Object.values(typingUsers)
  if (names.length === 0) return ''
  if (names.length === 1) return `${names[0]} is typing...`
  if (names.length === 2) return `${names[0]} and ${names[1]} are typing...`
  return `${names[0]} and ${names.length - 1} others are typing...`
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
  const [typingUsers, setTypingUsers] = useState({})
  const [showMembers, setShowMembers] = useState(false)

  const stompRef = useRef(null)
  const endRef = useRef(null)
  const typingTimeoutsRef = useRef({})
  const lastTypingSentRef = useRef(0)
  const stopTypingTimerRef = useRef(null)

  async function refreshRoomMeta() {
    try {
      const [roomData, onlineData] = await Promise.all([
        getRoom(roomId),
        getOnlineUsers(roomId).catch(() => ({ count: 0 })),
      ])
      setRoom(roomData)
      setOnlineCount(onlineData?.count ?? 0)
    } catch {
      // ignore transient refresh error
    }
  }

  useEffect(() => {
    Object.values(typingTimeoutsRef.current).forEach(clearTimeout)
    typingTimeoutsRef.current = {}
    clearTimeout(stopTypingTimerRef.current)
    setTypingUsers({})
    lastTypingSentRef.current = 0
  }, [roomId])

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
        setMessages(Array.isArray(history?.content) ? [...history.content].reverse() : [])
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
        refreshRoomMeta()
        client.subscribe(`/topic/room.${roomId}`, (frame) => {
          try {
            const msg = JSON.parse(frame.body)
            setMessages((prev) => {
              if (prev.some((m) => m.id === msg.id)) return prev
              return [...prev, msg]
            })
            setTypingUsers((prev) => {
              if (prev[msg.senderUsername]) {
                const next = { ...prev }
                delete next[msg.senderUsername]
                return next
              }
              return prev
            })
          } catch (e) {
            console.error('Failed to parse STOMP message', e, frame.body)
          }
        })
        client.subscribe(`/topic/room.${roomId}.typing`, (frame) => {
          try {
            const msg = JSON.parse(frame.body)
            if (msg.username === user?.username) return
            if (msg.typing) {
              setTypingUsers((prev) => ({
                ...prev,
                [msg.username]: msg.displayName || msg.username,
              }))
              clearTimeout(typingTimeoutsRef.current[msg.username])
              typingTimeoutsRef.current[msg.username] = setTimeout(() => {
                setTypingUsers((prev) => {
                  const next = { ...prev }
                  delete next[msg.username]
                  return next
                })
              }, 3000)
            } else {
              clearTimeout(typingTimeoutsRef.current[msg.username])
              setTypingUsers((prev) => {
                const next = { ...prev }
                delete next[msg.username]
                return next
              })
            }
          } catch (e) {
            console.error('Failed to parse typing event', e, frame.body)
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
      Object.values(typingTimeoutsRef.current).forEach(clearTimeout)
      typingTimeoutsRef.current = {}
      clearTimeout(stopTypingTimerRef.current)
    }
  }, [roomId, token, user?.username])

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [messages])

  function publishTyping(isTyping) {
    const client = stompRef.current
    if (!client || !client.connected) return
    client.publish({
      destination: `/app/rooms/${roomId}/typing`,
      body: JSON.stringify({ typing: isTyping }),
      headers: { 'content-type': 'application/json' },
    })
  }

  function onDraftChange(e) {
    const value = e.target.value
    setDraft(value)
    if (!value.trim()) return

    const now = Date.now()
    if (now - lastTypingSentRef.current > 1000) {
      lastTypingSentRef.current = now
      publishTyping(true)
    }

    clearTimeout(stopTypingTimerRef.current)
    stopTypingTimerRef.current = setTimeout(() => publishTyping(false), 2000)
  }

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
      clearTimeout(stopTypingTimerRef.current)
      publishTyping(false)
      lastTypingSentRef.current = 0
    } finally {
      setSending(false)
    }
  }

  const headerMeta = useMemo(() => {
    const parts = []
    parts.push(connected ? 'Connected' : 'Disconnected')
    if (onlineCount > 0) parts.push(`${onlineCount} online`)
    if (room?.memberCount != null) parts.push(`${room.memberCount} members`)
    return parts.join(' · ')
  }, [connected, onlineCount, room?.memberCount])

  const typingText = formatTyping(typingUsers)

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
            Back to rooms
          </Link>
        </p>
      </main>
    )
  }

  return (
    <main className="chat-main">
      <header className="chat-header">
        <Link to="/rooms" className="back-link">
          Rooms
        </Link>
        <Avatar name={room?.name || 'Room'} size={36} />
        <div className="chat-title">
          <h1>{room?.name}</h1>
          <span className="chat-status">{headerMeta}</span>
        </div>
        <button type="button" className="btn-secondary" onClick={() => setShowMembers(true)}>
          Members
        </button>
      </header>

      {error && <div className="error">{error}</div>}

      <div className="chat-messages">
        {messages.length === 0 && (
          <p className="muted">No messages yet. Say hi!</p>
        )}
        {messages.map((msg) => {
          const mine = msg.senderUsername === user?.username
          const senderLabel = msg.senderDisplayName || msg.senderUsername
          return (
            <div key={msg.id} className={`message-row ${mine ? 'mine' : 'theirs'}`}>
              {!mine && <Avatar name={senderLabel} size={30} />}
              <div className={`message ${mine ? 'mine' : 'theirs'}`}>
                <div className="message-meta">
                  {!mine && <strong>{senderLabel}</strong>}
                  <span>{relativeTime(msg.sentAt)}</span>
                </div>
                <div className="message-bubble">{msg.content}</div>
              </div>
            </div>
          )
        })}
        <div ref={endRef} />
      </div>

      {typingText && <div className="typing-indicator">{typingText}</div>}

      <form className="chat-form" onSubmit={onSend}>
        <input
          type="text"
          value={draft}
          onChange={onDraftChange}
          placeholder={connected ? 'Type a message...' : 'Connecting...'}
          disabled={!connected || sending}
          maxLength={2000}
          autoFocus
        />
        <button type="submit" disabled={!connected || !draft.trim() || sending}>
          Send
        </button>
      </form>

      {showMembers && room && (
        <MembersModal
          room={room}
          currentUser={user}
          onClose={() => setShowMembers(false)}
          onMembersChanged={refreshRoomMeta}
        />
      )}
    </main>
  )
}