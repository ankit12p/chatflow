import { useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { Client } from '@stomp/stompjs'
import { useAuth } from '../context/AuthContext.jsx'
import { listConversations, getHistory } from '../api/dm.js'
import { relativeTime } from '../utils/time.js'
import Avatar from '../components/Avatar.jsx'
import ToastBanner from '../components/ToastBanner.jsx'

function wsUrl() {
  const apiUrl = import.meta.env.VITE_API_URL
  if (apiUrl) {
    const ws = apiUrl.replace(/^https:/, 'wss:').replace(/^http:/, 'ws:')
    return `${ws}/ws`
  }
  const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  return `${proto}//${window.location.host}/ws`
}

export default function DMsPage() {
  const { token, user } = useAuth()
  const [searchParams] = useSearchParams()

  const [conversations, setConversations] = useState([])
  const [selectedUser, setSelectedUser] = useState(null)
  const [messages, setMessages] = useState([])
  const [unreadByUser, setUnreadByUser] = useState({})
  const [toasts, setToasts] = useState([])
  const [loadingHistory, setLoadingHistory] = useState(false)
  const [error, setError] = useState(null)
  const [connected, setConnected] = useState(false)
  const [draft, setDraft] = useState('')
  const [newRecipient, setNewRecipient] = useState('')

  const stompRef = useRef(null)
  const selectedUserRef = useRef(null)
  const endRef = useRef(null)

  useEffect(() => {
    selectedUserRef.current = selectedUser
    if (selectedUser) {
      setUnreadByUser((prev) => {
        if (!prev[selectedUser]) return prev
        const next = { ...prev }
        delete next[selectedUser]
        return next
      })
    }
  }, [selectedUser])

  useEffect(() => {
    const withParam = searchParams.get('with')?.trim()
    if (withParam && withParam !== user?.username) {
      setSelectedUser(withParam)
    }
  }, [searchParams, user?.username])

  useEffect(() => {
    listConversations()
      .then((list) => setConversations(Array.isArray(list) ? list : []))
      .catch((err) => setError(err.message || 'Failed to load conversations'))
  }, [])

  function pushToast(title, text) {
    const id = `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`
    setToasts((prev) => [...prev.slice(-2), { id, title, text }])
    setTimeout(() => {
      setToasts((prev) => prev.filter((item) => item.id !== id))
    }, 4000)
  }

  function dismissToast(id) {
    setToasts((prev) => prev.filter((item) => item.id !== id))
  }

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
        client.subscribe('/user/queue/dm', (frame) => {
          try {
            const dm = JSON.parse(frame.body)
            handleIncomingDm(dm)
          } catch (e) {
            console.error('Failed to parse DM frame', e, frame.body)
          }
        })
      },
      onDisconnect: () => setConnected(false),
      onWebSocketClose: () => setConnected(false),
      onStompError: (frame) => {
        console.error('DM STOMP error', frame.headers?.message, frame.body)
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
  }, [token, user?.username])

  function handleIncomingDm(dm) {
    const isFromMe = dm.senderUsername === user?.username
    const otherUsername = isFromMe ? dm.recipientUsername : dm.senderUsername
    const otherDisplayName = isFromMe ? dm.recipientDisplayName : dm.senderDisplayName
    const otherId = isFromMe ? dm.recipientId : dm.senderId

    if (otherUsername === selectedUserRef.current) {
      setMessages((prev) => (prev.some((m) => m.id === dm.id) ? prev : [...prev, dm]))
    } else if (!isFromMe) {
      setUnreadByUser((prev) => ({
        ...prev,
        [otherUsername]: (prev[otherUsername] || 0) + 1,
      }))
      pushToast(
        `New DM from ${otherDisplayName || otherUsername}`,
        dm.content
      )
    }

    setConversations((prev) => {
      const preview =
        dm.content.length > 80 ? dm.content.slice(0, 77) + '...' : dm.content
      const updated = {
        userId: otherId,
        username: otherUsername,
        displayName: otherDisplayName,
        lastMessagePreview: preview,
        lastMessageAt: dm.sentAt,
        iSentLastMessage: isFromMe,
      }
      return [updated, ...prev.filter((c) => c.username !== otherUsername)]
    })
  }

  useEffect(() => {
    if (!selectedUser) {
      setMessages([])
      return
    }
    let cancelled = false
    setLoadingHistory(true)
    setError(null)
    getHistory(selectedUser, { page: 0, size: 100 })
      .then((page) => {
        if (cancelled) return
        setMessages(Array.isArray(page?.content) ? [...page.content].reverse() : [])
        setLoadingHistory(false)
      })
      .catch((err) => {
        if (cancelled) return
        setError(err.message || 'Failed to load DM history')
        setLoadingHistory(false)
      })
    return () => {
      cancelled = true
    }
  }, [selectedUser])

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [messages])

  function onSend(e) {
    e.preventDefault()
    const client = stompRef.current
    if (!client || !client.connected || !selectedUser) return
    const text = draft.trim()
    if (!text) return
    client.publish({
      destination: `/app/dm/${selectedUser}/send`,
      body: JSON.stringify({ content: text }),
      headers: { 'content-type': 'application/json' },
    })
    setDraft('')
  }

  function onStartDm(e) {
    e.preventDefault()
    const target = newRecipient.trim()
    if (!target) return
    if (target === user?.username) {
      setError("You can't send a DM to yourself")
      return
    }
    setSelectedUser(target)
    setNewRecipient('')
    setError(null)
  }

  return (
    <main className="dm-page">
      <ToastBanner toasts={toasts} onDismiss={dismissToast} />

      <aside className="dm-sidebar">
        <h2>Direct Messages</h2>
        <form onSubmit={onStartDm} className="dm-start-form">
          <input
            type="text"
            placeholder="Username to DM"
            value={newRecipient}
            onChange={(e) => setNewRecipient(e.target.value)}
          />
          <button type="submit">Start</button>
        </form>
        {conversations.length === 0 && (
          <p className="muted">No conversations yet. Start one above.</p>
        )}
        <ul className="dm-conversations">
          {conversations.map((c) => {
            const unread = unreadByUser[c.username] || 0
            return (
              <li
                key={c.username}
                className={`dm-conv-item ${selectedUser === c.username ? 'active' : ''}`}
                onClick={() => setSelectedUser(c.username)}
                style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', justifyContent: 'space-between' }}
              >
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', minWidth: 0 }}>
                  <Avatar name={c.displayName || c.username} size={34} />
                  <div style={{ minWidth: 0 }}>
                    <div className="dm-conv-name">{c.displayName || c.username}</div>
                    <div className="dm-conv-preview">
                      {c.iSentLastMessage ? 'You: ' : ''}
                      {c.lastMessagePreview}
                    </div>
                  </div>
                </div>
                {unread > 0 && <span className="unread-pill">{unread}</span>}
              </li>
            )
          })}
        </ul>
      </aside>

      <section className="dm-chat">
        {!selectedUser && (
          <p className="muted">Select a conversation or start a new DM.</p>
        )}
        {selectedUser && (
          <>
            <header className="dm-header">
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem' }}>
                <Avatar name={selectedUser} size={34} />
                <h3>{selectedUser}</h3>
              </div>
              <span className="dm-status">{connected ? 'Online' : 'Offline'}</span>
            </header>
            {error && <div className="error">{error}</div>}
            {loadingHistory && <p className="muted">Loading history...</p>}
            {!loadingHistory && (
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
            )}
            <form className="chat-form" onSubmit={onSend}>
              <input
                type="text"
                value={draft}
                onChange={(e) => setDraft(e.target.value)}
                placeholder={connected ? 'Type a message...' : 'Connecting...'}
                disabled={!connected}
                maxLength={2000}
                autoFocus
              />
              <button type="submit" disabled={!connected || !draft.trim()}>
                Send
              </button>
            </form>
          </>
        )}
      </section>
    </main>
  )
}