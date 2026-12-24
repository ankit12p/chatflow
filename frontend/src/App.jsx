import { useState } from 'react'

export default function App() {
  const [count, setCount] = useState(0)
  return (
    <div style={{ padding: '2rem', fontFamily: 'system-ui' }}>
      <h1>ChatFlow</h1>
      <p>Frontend scaffold ready. Next stages: auth, rooms, chat, WebSocket.</p>
      <button onClick={() => setCount((c) => c + 1)}>
        Vite sanity check: {count}
      </button>
    </div>
  )
}