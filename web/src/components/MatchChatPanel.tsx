import React, { useEffect, useRef, useState } from 'react';
import { PLAYER_COLORS, type PlayerId } from '../game/hardEngine';
import type { MatchChatMessage } from '../onlineService';

const QUICK_CHATS = [
  'Good move!',
  'Nice kill!',
  'Your turn!',
  'Well played!',
  'Haha!',
  'Rematch?'
];

interface MatchChatPanelProps {
  messages: MatchChatMessage[];
  myUid: string;
  proActive: boolean;
  sending: boolean;
  onSend: (text: string) => Promise<void>;
  onClose: () => void;
}

export function MatchChatPanel({
  messages,
  myUid,
  proActive,
  sending,
  onSend,
  onClose
}: MatchChatPanelProps) {
  const [draft, setDraft] = useState('');
  const [error, setError] = useState<string | null>(null);
  const endRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages.length]);

  const submitMessage = async (text: string) => {
    const cleaned = text.trim().slice(0, 200);
    if (!cleaned || sending || !proActive) return;
    setError(null);
    try {
      await onSend(cleaned);
      setDraft('');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to send message.');
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal chat-modal" onClick={(e) => e.stopPropagation()}>
        <div className="card-header-row">
          <h3>Match Chat</h3>
          <button type="button" className="chip" onClick={onClose}>
            Close
          </button>
        </div>

        {!proActive ? (
          <div className="announcement-item">
            <strong>PRO Feature</strong>
            <p className="muted-sm">
              Live Voice &amp; Text Chat is available to PRO members. All players enjoy free PRO access through January 31, 2027.
            </p>
          </div>
        ) : (
          <>
            <div className="chat-feed">
              {messages.length === 0 ? (
                <p className="muted-sm chat-empty">No messages yet. Say hello or tap a quick message below!</p>
              ) : (
                messages.map((msg) => {
                  const mine = msg.senderUid === myUid;
                  return (
                    <div key={msg.id} className={`chat-bubble ${mine ? 'chat-mine' : 'chat-other'}`}>
                      {!mine && (
                        <span
                          className="chat-sender"
                          style={{ color: PLAYER_COLORS[msg.senderSeat] || '#f2cf6c' }}
                        >
                          {msg.senderName}
                        </span>
                      )}
                      <span className="chat-text">{msg.message}</span>
                    </div>
                  );
                })
              )}
              <div ref={endRef} />
            </div>

            <div className="quick-chat-row">
              {QUICK_CHATS.map((chip) => (
                <button
                  key={chip}
                  type="button"
                  className="chip chip-sm"
                  disabled={sending}
                  onClick={() => void submitMessage(chip)}
                >
                  {chip}
                </button>
              ))}
            </div>

            <form
              className="join-row"
              onSubmit={(e) => {
                e.preventDefault();
                void submitMessage(draft);
              }}
            >
              <input
                maxLength={200}
                value={draft}
                onChange={(e) => setDraft(e.target.value)}
                placeholder="Type a message (max 200 chars)..."
                aria-label="Match chat message"
              />
              <button
                type="submit"
                className="btn btn-gold"
                disabled={sending || !draft.trim()}
              >
                Send
              </button>
            </form>
            {error && <p className="inline-error">{error}</p>}
          </>
        )}
      </div>
    </div>
  );
}
