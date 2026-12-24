import { useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { Client } from '@stomp/stompjs'
import { useAuth } from '../context/AuthContext.jsx'
import { listConversations, getHistory } from '../api/dm.js'
import { relativeTime } from '../utils/time.js'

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
  const initialWith = searchParams.get('with')

  const [conversations, setConversations] = useState([])
  const [selectedUser, setSelectedUser] = useState(null)
  const [messages, setMessages] = useState([])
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
  }, [selectedUser])

  // Load conversation list on mount
  useEffect(() => {
    listConversations()
      .then(setConversations)
      .catch((err) => setError(err.message || 'Failed to load conversations'))
  }, [])

  // STOMP connection + /user/queue/dm subscription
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

    // Append to the currently-open conversation
    if (otherUsername === selectedUserRef.current) {
      setMessages((prev) => (prev.some((m) => m.id === dm.id) ? prev : [...prev, dm]))
    }

    // Always update conversations list (move to top with new preview)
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

  // Load history when selected conversation changes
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
        setMessages([...page.content].reverse())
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
          {conversations.map((c) => (
            <li
              key={c.username}
              className={`dm-conv-item ${selectedUser === c.username ? 'active' : ''}`}
              onClick={() => setSelectedUser(c.username)}
            >
              <div className="dm-conv-name">{c.displayName || c.username}</div>
              <div className="dm-conv-preview">
                {c.iSentLastMessage ? 'You: ' : ''}
                {c.lastMessagePreview}
              </div>
            </li>
          ))}
        </ul>
      </aside>

      <section className="dm-chat">
        {!selectedUser && (
          <p className="muted">Select a conversation or start a new DM.</p>
        )}
        {selectedUser && (
          <>
            <header className="dm-header">
              <h3>{selectedUser}</h3>
              <span className="dm-status">{connected ? '🟢' : '🔴'}</span>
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
                  return (
                    <div key={msg.id} className={`message ${mine ? 'mine' : 'theirs'}`}>
                      <div className="message-meta">
                        {!mine && (
                          <strong>{msg.senderDisplayName || msg.senderUsername}</strong>
                        )}
                        <span>{relativeTime(msg.sentAt)}</span>
                      </div>
                      <div className="message-bubble">{msg.content}</div>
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