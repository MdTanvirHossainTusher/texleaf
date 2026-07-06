'use client';

import { useEffect, useRef, useState } from 'react';

export default function ChatDrawer({ messages, myUsername, onSend, onClose }) {
  const [text, setText] = useState('');
  const boxRef = useRef(null);

  useEffect(() => {
    if (boxRef.current) boxRef.current.scrollTop = boxRef.current.scrollHeight;
  }, [messages]);

  function submit(e) {
    e.preventDefault();
    if (text.trim()) {
      onSend(text.trim());
      setText('');
    }
  }

  return (
    <div className="drawer chat">
      <div className="drawer-head">
        <strong>💬 Chat</strong>
        <div className="spacer" />
        <button className="icon-btn" onClick={onClose}>✕</button>
      </div>
      <div className="chat-messages" ref={boxRef}>
        {messages.map((m, i) => (
          <div key={i} className={`chat-msg ${m.user === myUsername ? 'mine' : ''}`}>
            <span className="chat-user">{m.user}</span>
            {m.text}
          </div>
        ))}
      </div>
      <form className="row" onSubmit={submit}>
        <input placeholder="Message collaborators…" autoComplete="off"
               value={text} onChange={(e) => setText(e.target.value)} />
        <button className="btn primary" type="submit">Send</button>
      </form>
    </div>
  );
}
