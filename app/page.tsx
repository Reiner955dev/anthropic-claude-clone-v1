"use client";

import { useChat } from "ai/react";
import { FormEvent, useEffect, useRef, useState } from "react";
import {
  ArrowUp, Plus, MagnifyingGlass, ChatCircleDots, CaretDown,
  Paperclip, SlidersHorizontal, GearSix, UserCircle, SidebarSimple,
  Sparkle, X, Globe, Code, BookOpen, ClockCounterClockwise
} from "@phosphor-icons/react";

const suggestions = [
  { icon: BookOpen, title: "Explícame algo complejo", prompt: "Explícame un tema complejo de forma sencilla, con ejemplos." },
  { icon: Code, title: "Ayúdame con código", prompt: "Ayúdame a revisar y mejorar este código: " },
  { icon: Globe, title: "Investiga un tema", prompt: "Ayúdame a investigar este tema y separar hechos de opiniones: " },
  { icon: Sparkle, title: "Dame ideas creativas", prompt: "Dame ideas originales para un proyecto nuevo." },
];

export default function Home() {
  const [sidebarOpen, setSidebarOpen] = useState(true);
  const [modelMenuOpen, setModelMenuOpen] = useState(false);
  const [selectedModel, setSelectedModel] = useState("orbit-preview");
  const [files, setFiles] = useState<any[]>([]);
  const [showTools, setShowTools] = useState(false);
  const [functions, setFunctions] = useState([
    { name: "wikipediaQuery", label: "Búsqueda en Wikipedia", active: false },
    { name: "fetchCryptoPrice", label: "Precio de criptomonedas", active: false },
  ]);
  const fileRef = useRef<HTMLInputElement>(null);
  const inputRef = useRef<HTMLTextAreaElement>(null);
  const { messages, input, handleInputChange, handleSubmit, isLoading, setMessages, setInput } = useChat();

  // En móvil, el panel lateral empieza cerrado y el viewport sigue al teclado.
  useEffect(() => {
    const mobile = window.matchMedia("(max-width: 760px)");
    if (mobile.matches) setSidebarOpen(false);
    const syncViewport = () => {
      const height = window.visualViewport?.height ?? window.innerHeight;
      document.documentElement.style.setProperty("--orbit-viewport-height", `${Math.round(height)}px`);
    };
    syncViewport();
    window.visualViewport?.addEventListener("resize", syncViewport);
    window.visualViewport?.addEventListener("scroll", syncViewport);
    window.addEventListener("resize", syncViewport);
    return () => {
      window.visualViewport?.removeEventListener("resize", syncViewport);
      window.visualViewport?.removeEventListener("scroll", syncViewport);
      window.removeEventListener("resize", syncViewport);
      document.documentElement.style.removeProperty("--orbit-viewport-height");
    };
  }, []);

  useEffect(() => {
    if (inputRef.current) {
      inputRef.current.style.height = "auto";
      inputRef.current.style.height = Math.min(inputRef.current.scrollHeight, 180) + "px";
    }
  }, [input]);

  const startNewChat = () => {
    setMessages([]);
    setFiles([]);
    setShowTools(false);
    setSidebarOpen(false);
    inputRef.current?.focus();
  };

  const addFile = (event: React.ChangeEvent<HTMLInputElement>) => {
    const chosen = Array.from(event.target.files || []).slice(0, 5);
    Promise.all(chosen.map(file => new Promise(resolve => {
      const reader = new FileReader();
      reader.onload = () => resolve({
        base64: String(reader.result || ""),
        title: file.name,
        filetype: file.type,
        size: file.size
      });
      reader.readAsDataURL(file);
    }))).then(items => setFiles(items as any[]));
    event.target.value = "";
  };

  const sendSuggestion = (prompt: string) => {
    setInput(prompt);
    inputRef.current?.focus();
  };

  const onSubmit = (event: FormEvent<HTMLFormElement>) => {
    handleSubmit(event, {
      options: { body: { selectedModel, selectedVectorStorage: "Supabase", files, functions } }
    });
    setFiles([]);
  };

  const toggleFunction = (name: string) => {
    setFunctions(current => current.map(item => item.name === name ? { ...item, active: !item.active } : item));
  };

  return (
    <main className="orbit-app">
      {sidebarOpen && <button className="mobile-scrim" aria-label="Cerrar menú" onClick={() => setSidebarOpen(false)} />}
      <aside className={`sidebar ${sidebarOpen ? "sidebar-open" : "sidebar-closed"}`}>
        <div className="sidebar-top">
          <a className="brand" href="/" aria-label="Orbit AI inicio">
            <img src="/orbit-mark.svg" alt="" />
            <span>orbit<span className="brand-ai"> AI</span></span>
          </a>
          <button className="icon-button sidebar-collapse" aria-label="Cerrar panel" aria-expanded={sidebarOpen} onClick={() => setSidebarOpen(false)}><SidebarSimple size={20} /></button>
        </div>
        <button className="new-chat-button" onClick={startNewChat}><Plus size={18} weight="bold" /> Nueva conversación</button>
        <button className="side-link"><MagnifyingGlass size={18} /> Buscar conversaciones</button>
        <div className="side-section-label">ESPACIO DE TRABAJO</div>
        <button className="side-link"><ChatCircleDots size={18} /> Conversaciones</button>
        <button className="side-link"><ClockCounterClockwise size={18} /> Recientes</button>
        <div className="side-section-label side-section-lower">TUS ESPACIOS</div>
        <div className="empty-space">Tus conversaciones aparecerán aquí.</div>
        <div className="sidebar-bottom">
          <button className="side-link"><GearSix size={18} /> Configuración</button>
          <div className="profile-row">
            <div className="profile-avatar">O</div>
            <div className="profile-copy"><strong>Orbit AI</strong><span>Espacio personal</span></div>
            <CaretDown size={16} />
          </div>
        </div>
      </aside>

      <section className="main-panel">
        <header className="topbar">
          <div className="topbar-left">
            {!sidebarOpen && <button className="icon-button" aria-label="Abrir menú" aria-expanded={sidebarOpen} onClick={() => setSidebarOpen(true)}><SidebarSimple size={20} /></button>}
            <span className="topbar-title">Orbit AI</span>
            <span className="preview-label">VISTA PREVIA</span>
          </div>
          <div className="topbar-right">
            <button className="model-button" onClick={() => setModelMenuOpen(v => !v)}>
              <span className="model-dot" /> Orbit Preview <CaretDown size={15} />
            </button>
            {modelMenuOpen && <div className="model-menu">
              <div className="model-menu-title">Modelo de conversación</div>
              <button className="model-choice selected" onClick={() => { setSelectedModel("orbit-preview"); setModelMenuOpen(false); }}>
                <span className="model-dot" /><span><strong>Orbit Preview</strong><small>Interfaz en modo demostración</small></span>
              </button>
              <p>La conexión con el modelo neuronal se configura en el servidor.</p>
            </div>}
            <button className="icon-button user-button" aria-label="Cuenta"><UserCircle size={21} /></button>
          </div>
        </header>

        <div className="chat-scroll" id="chat-scroll">
          {messages.length === 0 ? (
            <div className="welcome">
              <div className="welcome-mark"><img src="/orbit-mark.svg" alt="" /></div>
              <div className="welcome-eyebrow">TU ESPACIO DE INTELIGENCIA</div>
              <h1>¿En qué puedo<br className="mobile-break" /> ayudarte hoy?</h1>
              <p>Piensa, crea, aprende y explora nuevas posibilidades con Orbit.</p>
              <div className="suggestion-grid">
                {suggestions.map(({ icon: Icon, title, prompt }) => (
                  <button className="suggestion-card" key={title} onClick={() => sendSuggestion(prompt)}>
                    <Icon size={21} weight="regular" />
                    <span>{title}</span>
                    <small>Comienza con una idea</small>
                  </button>
                ))}
              </div>
            </div>
          ) : (
            <div className="conversation">
              {messages.map(message => (
                <article className={`message-row ${message.role === "user" ? "message-user" : "message-assistant"}`} key={message.id}>
                  {message.role !== "user" && <div className="assistant-mark"><img src="/orbit-mark.svg" alt="Orbit" /></div>}
                  <div className="message-content">
                    <div className="message-author">{message.role === "user" ? "Tú" : "Orbit"}</div>
                    <div className="message-text">{message.content}</div>
                  </div>
                </article>
              ))}
              {isLoading && <div className="thinking"><span /><span /><span /> Orbit está preparando una respuesta…</div>}
            </div>
          )}
        </div>

        <div className="composer-area">
          <form className="composer" onSubmit={onSubmit}>
            {showTools && <div className="tools-popover">
              <div className="tools-heading">Herramientas</div>
              {functions.map(item => <label className="tool-option" key={item.name}>
                <input type="checkbox" checked={item.active} onChange={() => toggleFunction(item.name)} />
                <span>{item.label}</span>
              </label>)}
            </div>}
            {files.length > 0 && <div className="attached-files">{files.map((file, i) => <div className="file-chip" key={i}><Paperclip size={14} />{file.title}<button type="button" onClick={() => setFiles(current => current.filter((_, n) => n !== i))}><X size={14} /></button></div>)}</div>}
            <textarea ref={inputRef} value={input} onChange={handleInputChange} onFocus={() => window.requestAnimationFrame(() => inputRef.current?.scrollIntoView({ block: "nearest" }))} onKeyDown={e => { if (e.key === "Enter" && !e.shiftKey) { e.preventDefault(); (e.currentTarget.form as HTMLFormElement)?.requestSubmit(); } }} placeholder="Escribe tu mensaje a Orbit..." rows={1} />
            <div className="composer-toolbar">
              <div className="composer-actions">
                <button type="button" className="composer-icon" aria-label="Adjuntar archivo" onClick={() => fileRef.current?.click()}><Paperclip size={19} /></button>
                <input ref={fileRef} type="file" accept=".txt,.md,.csv" multiple hidden onChange={addFile} />
                <button type="button" className={`composer-tool ${showTools ? "active" : ""}`} onClick={() => setShowTools(v => !v)}><SlidersHorizontal size={16} /> Herramientas</button>
              </div>
              <div className="composer-submit-area">
                <span className="enter-hint">Intro para enviar</span>
                <button className="send-button" type="submit" disabled={!input.trim() || isLoading} aria-label="Enviar mensaje"><ArrowUp size={19} weight="bold" /></button>
              </div>
            </div>
          </form>
          <div className="composer-disclaimer">Orbit puede cometer errores. Verifica la información importante.</div>
        </div>
      </section>
    </main>
  );
}
