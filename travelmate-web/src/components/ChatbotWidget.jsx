import { useState } from 'react';
import { apiFetch } from '../api/client';

export default function ChatbotWidget() {
  const [open, setOpen] = useState(false);
  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const [messages, setMessages] = useState([
    {
      sender: 'bot',
      text: 'Xin chào! Tôi là trợ lý AI của TravelMate. Bạn cần tìm khách sạn, kiểm tra voucher hay gợi ý lịch trình du lịch?',
      quickReplies: ['Tìm khách sạn Đà Lạt', 'Voucher đang có', 'Có 3 triệu đi Đà Lạt'],
    },
  ]);

  const sendMessage = async (text) => {
    const clean = text.trim();
    if (!clean || sending) return;
    setMessages((prev) => [...prev, { sender: 'user', text: clean }]);
    setInput('');
    setSending(true);
    try {
      const res = await apiFetch('/api/chatbot/message', {
        method: 'POST',
        body: JSON.stringify({ message: clean }),
      });
      setMessages((prev) => [
        ...prev,
        {
          sender: 'bot',
          text: res?.reply || 'Xin lỗi, tôi chưa hiểu câu hỏi này.',
          quickReplies: res?.quickReplies || [],
        },
      ]);
    } catch {
      setMessages((prev) => [
        ...prev,
        { sender: 'bot', text: 'Không thể kết nối trợ lý AI lúc này.' },
      ]);
    } finally {
      setSending(false);
    }
  };

  return (
    <>
      <div className="floating-actions">
        <button
          type="button"
          className="chatbot-btn"
          title="Trợ lý AI TravelMate"
          onClick={() => setOpen((o) => !o)}
        >
          <img
            src="/assets/images/iconChatB.png"
            alt="TravelMate AI"
            onError={(e) => {
              e.currentTarget.style.display = 'none';
            }}
          />
          <i className="fa-solid fa-robot" style={{ position: 'absolute', zIndex: -1 }} />
        </button>
      </div>

      {open && (
        <div className="ai-chat-panel" style={{ display: 'flex' }}>
          <div className="acp-header">
            <div className="acp-hd-left">
              <div className="acp-avatar">
                <img src="/assets/images/iconChatB.png" alt="AI" />
              </div>
              <div>
                <div className="acp-name">Trợ lý TravelMate AI</div>
                <div className="acp-status">
                  <span className="acp-dot" /> Trực tuyến
                </div>
              </div>
            </div>
            <button type="button" className="acp-close" onClick={() => setOpen(false)}>
              <i className="fa-solid fa-xmark" />
            </button>
          </div>

          <div className="acp-messages">
            {messages.map((m, idx) => (
              <div key={idx}>
                <div className={`msg-row ${m.sender}`}>
                  {m.sender === 'bot' && (
                    <div className="msg-bot-av">
                      <img src="/assets/images/iconChatB.png" alt="bot" />
                    </div>
                  )}
                  <div className={`msg-bubble ${m.sender}`}>
                    {m.sender === 'bot' ? (
                      <div dangerouslySetInnerHTML={{ __html: m.text }} />
                    ) : (
                      m.text
                    )}
                  </div>
                </div>
                {m.sender === 'bot' && m.quickReplies?.length > 0 && (
                  <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6, marginTop: 6, paddingLeft: 32 }}>
                    {m.quickReplies.map((qr, qIdx) => (
                      <button
                        key={qIdx}
                        type="button"
                        onClick={() => sendMessage(qr)}
                        style={{
                          fontSize: '0.74rem',
                          padding: '4px 10px',
                          borderRadius: 999,
                          background: '#eff6ff',
                          color: '#1d4ed8',
                          border: '1px solid #bfdbfe',
                        }}
                      >
                        {qr}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            ))}
            {sending && (
              <div className="msg-row bot">
                <div className="msg-bubble bot">
                  <div className="acp-typing"><span /><span /><span /></div>
                </div>
              </div>
            )}
          </div>

          <form
            onSubmit={(e) => {
              e.preventDefault();
              sendMessage(input);
            }}
            style={{ display: 'flex', gap: 8, padding: 10, borderTop: '1px solid #e2e8f0', background: '#fff' }}
          >
            <input
              type="text"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder="Hỏi về phòng, voucher, du lịch..."
              style={{
                flex: 1,
                padding: '9px 12px',
                border: '1px solid #e2e8f0',
                borderRadius: 999,
                fontSize: '0.84rem',
              }}
            />
            <button
              type="submit"
              disabled={sending}
              style={{
                width: 38,
                height: 38,
                borderRadius: '50%',
                background: '#2563eb',
                color: '#fff',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
              }}
            >
              <i className="fa-solid fa-paper-plane" />
            </button>
          </form>
        </div>
      )}
    </>
  );
}
