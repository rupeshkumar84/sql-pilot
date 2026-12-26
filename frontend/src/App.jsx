import React, { useCallback, useEffect, useRef, useState } from 'react';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { api, ApiError, clearCredentials, hasAuth, setCredentials } from './api.js';
import SqlEditor, { formatSql } from './SqlEditor.jsx';
import Icon from './icons.jsx';
import ThemeToggle from './ThemeToggle.jsx';

const EXAMPLES = [
  'Show all CSE students who scored more than 80 marks.',
  'How many students are there in each department?',
  'Show average marks of each department',
  'Top 5 students by average marks',
  'Show students with pending fees',
  'Total fees collected by department',
  'List all faculty with their departments',
  'Show subjects offered in semester 3',
];

const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;

/* ---------------------------------------------------------------- Login */
function PasswordField({ id, label, value, onChange, autoComplete }) {
  const [show, setShow] = useState(false);
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <div className="pass-box">
        <input id={id} type={show ? 'text' : 'password'} value={value} onChange={(e) => onChange(e.target.value)}
          autoComplete={autoComplete} autoCapitalize="none" spellCheck="false" />
        <button type="button" className="eye" onClick={() => setShow(!show)}
          title={show ? 'Hide password' : 'Show password'} aria-label={show ? 'Hide password' : 'Show password'} aria-pressed={show}>
          <Icon name={show ? 'eyeOff' : 'eye'} size={18} />
        </button>
      </div>
    </div>
  );
}

function Login({ onLoggedIn }) {
  const [mode, setMode] = useState('signin'); // 'signin' | 'register'
  const [user, setUser] = useState('');
  const [pass, setPass] = useState('');
  const [confirm, setConfirm] = useState('');
  const registering = mode === 'register';
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError('');
    if (registering && pass !== confirm) {
      setError('Passwords do not match');
      setBusy(false);
      return;
    }
    try {
      clearCredentials();
      if (registering) await api.register(user.trim(), pass);
      setCredentials(user.trim(), pass);
      await api.me();
      onLoggedIn();
    } catch (err) {
      clearCredentials();
      setError(err.status === 401 ? 'Invalid email/username or password' : err.details?.[0] || err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="login-wrap">
      <div className="fx" aria-hidden="true"><i className="beam" /><i className="beam thin" /><i className="wave w1" /><i className="wave w2" /><i className="wave w3" /></div>
      <ThemeToggle className="corner" />
      <div className="login-hero">
        <h1><span>Your data,</span> one question away</h1>
        <p>Type or speak in plain English. Review the SQL, then run it.</p>
      </div>
      <form className="card login" onSubmit={submit}>
        <div className="brand"><span className="logo"><Icon name="logo" size={18} /></span> SQL PILOT</div>
        <p className="muted">Ask your database in plain English</p>
        <div className="tabs">
          {[['signin', 'Sign in'], ['register', 'Register']].map(([m, label]) => (
            <button key={m} type="button" className={mode === m ? 'primary' : ''} aria-pressed={mode === m}
              onClick={() => { setMode(m); setError(''); setConfirm(''); }}>{label}</button>
          ))}
        </div>
        <label>Email or username<input value={user} onChange={(e) => setUser(e.target.value)} autoFocus autoComplete="username" autoCapitalize="none" /></label>
        <PasswordField key={`pass-${mode}`} id="password" label="Password" value={pass} onChange={setPass}
          autoComplete={registering ? 'new-password' : 'current-password'} />
        {registering && (
          <>
            <PasswordField id="confirm-password" label="Confirm password" value={confirm} onChange={setConfirm} autoComplete="new-password" />
            <p className="muted small">Use your email, or a username of 3–30 letters, numbers, _ or . — Password: at least 8 characters.</p>
          </>
        )}
        {error && <div className="alert error">{error}</div>}
        <button className="primary" disabled={busy || !user || !pass || (registering && !confirm)}>
          {busy ? 'Please wait…' : registering ? 'Create account' : 'Sign in'}
        </button>
      </form>
    </div>
  );
}

/* ---------------------------------------------------------------- Status */
function Badge({ label, status, detail }) {
  return (
    <span className={`badge ${status === 'UP' ? 'ok' : 'bad'}`} title={detail}>
      <i /> {label}: {status}
    </span>
  );
}

/* ---------------------------------------------------------------- Sidebar */
function SchemaTree({ schema }) {
  if (!schema) return <p className="muted small pad">Loading schema…</p>;
  return schema.tables.map((t) => (
    <details key={t.name} className="tree">
      <summary>
        <span className="caret"><Icon name="chevron" size={12} /></span>
        <Icon name="table" size={14} /> {t.name}
        <em>{t.columns.length}</em>
      </summary>
      <ul>
        {t.columns.map((c) => (
          <li key={c.name}>
            <span>{c.name}{c.primaryKey && <b className="pk">PK</b>}</span>
            <code>{c.type.toLowerCase()}</code>
          </li>
        ))}
      </ul>
    </details>
  ));
}

function Sidebar({ username, open, schema, history, onRestore, onDelete, onClear, onRefresh, onLogout }) {
  return (
    <aside className={`sidebar ${open ? 'open' : ''}`}>
      <div className="brand"><span className="logo"><Icon name="logo" size={18} /></span> SQL PILOT</div>

      <label className="db-select">
        <Icon name="db" />
        <select aria-label="Database" defaultValue="db">
          <option value="db">MySQL • Read-Only</option>
        </select>
      </label>

      <div className="side-scroll">
        <h4>Schema</h4>
        <SchemaTree schema={schema} />

        <h4>
          Recent queries
          <span>
            <button className="icon" title="Refresh history" onClick={onRefresh}><Icon name="refresh" size={13} /></button>
            {history.length > 0 && <button className="icon" title="Delete all history" onClick={onClear}><Icon name="trash" size={13} /></button>}
          </span>
        </h4>
        {history.length === 0 && <p className="muted small pad">No queries yet.</p>}
        {history.map((h) => (
          <div key={h.id} className="hist">
            <button className="hist-main" onClick={() => onRestore(h)} title={h.errorMessage || 'Restore this query'}>
              <span className="hist-q">{h.question}</span>
              <span className="hist-meta">
                <i className={`dot ${h.status}`} />
                {new Date(h.createdAt).toLocaleString([], { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' })}
                {h.rowCount != null && ` · ${h.rowCount} rows`}
              </span>
            </button>
            <button className="icon hist-del" title="Delete" onClick={() => onDelete(h.id)}><Icon name="trash" size={13} /></button>
          </div>
        ))}
      </div>

      <div className="user">
        <span className="avatar">{username.charAt(0).toUpperCase()}</span>
        <div className="who"><b title={username}>{username}</b><span className="muted small">Signed in</span></div>
        <button className="icon" title="Sign out" onClick={onLogout}><Icon name="logout" /></button>
      </div>
    </aside>
  );
}

/* ---------------------------------------------------------------- Results */
function ResultTable({ result }) {
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>{result.columns.map((c) => <th key={c}>{c}</th>)}</tr>
        </thead>
        <tbody>
          {result.rows.map((row, i) => (
            <tr key={i}>
              {row.map((v, j) => (
                <td key={j} className={typeof v === 'number' ? 'num' : ''}>{v === null ? <em>NULL</em> : String(v)}</td>
              ))}
            </tr>
          ))}
          {result.rows.length === 0 && (
            <tr><td colSpan={result.columns.length || 1} className="muted">No rows returned.</td></tr>
          )}
        </tbody>
      </table>
    </div>
  );
}

function ResultChart({ chart }) {
  const data = chart.labels.map((l, i) => ({ label: l, value: chart.values[i] }));
  return (
    <div className="chart">
      <h3>{chart.valueColumn} by {chart.labelColumn}</h3>
      <ResponsiveContainer width="100%" height={300}>
        <BarChart data={data} margin={{ top: 10, right: 20, left: 30, bottom: 50 }}>
          <CartesianGrid stroke="var(--line)" vertical={false} />
          <XAxis dataKey="label" tickFormatter={(l) => (String(l).length > 22 ? `${String(l).slice(0, 21)}…` : l)} interval={0} angle={-35} textAnchor="end" height={70} stroke="#64748b" fontSize={12} />
          <YAxis stroke="#64748b" fontSize={12} />
          <Tooltip cursor={{ fill: 'var(--hover)' }} contentStyle={{ background: 'var(--card)', border: '1px solid var(--line)', borderRadius: 8 }} />
          <Bar dataKey="value" name={chart.valueColumn} fill="#8b5cf6" radius={[5, 5, 0, 0]} />
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}

/* ---------------------------------------------------------------- App */
export default function App() {
  const [authed, setAuthed] = useState(hasAuth());
  const [username, setUsername] = useState('');
  const [health, setHealth] = useState(null);
  const [healthError, setHealthError] = useState('');

  const [question, setQuestion] = useState('');
  const [sql, setSql] = useState('');
  const [gen, setGen] = useState(null); // {historyId, mode, valid, errors}
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null); // ApiError
  const [busy, setBusy] = useState('');
  const [history, setHistory] = useState([]);
  const [schema, setSchema] = useState(null);
  const [menuOpen, setMenuOpen] = useState(false);
  const [copied, setCopied] = useState(false);
  const [listening, setListening] = useState(false);
  const recognition = useRef(null);

  const logout = useCallback(() => {
    clearCredentials();
    setAuthed(false);
    // Do not leave one user's work on screen for the next person.
    recognition.current?.abort();
    setUsername('');
    setQuestion('');
    setSql('');
    setGen(null);
    setResult(null);
    setError(null);
    setHistory([]);
  }, []);

  const guard = useCallback((err) => {
    if (err instanceof ApiError && err.status === 401) { logout(); return; }
    setError(err);
  }, [logout]);

  const loadHealth = useCallback(async () => {
    try {
      setHealth(await api.health());
      setHealthError('');
    } catch (e) {
      setHealth(null);
      setHealthError(e.message);
    }
  }, []);

  const loadHistory = useCallback(async () => {
    try { setHistory(await api.history()); } catch (e) { guard(e); }
  }, [guard]);

  useEffect(() => {
    loadHealth();
    const t = setInterval(loadHealth, 15000);
    return () => clearInterval(t);
  }, [loadHealth]);

  useEffect(() => {
    if (!authed) return;
    loadHistory();
    api.me().then((u) => setUsername(u.username)).catch(guard);
    api.schema().then(setSchema).catch(guard);
  }, [authed, loadHistory, guard]);

  /* ----- speech recognition: writes into the same editable question box ----- */
  function toggleMic() {
    if (!SpeechRecognition) return;
    if (listening) { recognition.current?.stop(); return; }
    const rec = new SpeechRecognition();
    rec.lang = 'en-IN';
    rec.interimResults = true;
    rec.continuous = false;
    const base = question ? question.trim() + ' ' : '';
    rec.onresult = (ev) => {
      let text = '';
      for (let i = 0; i < ev.results.length; i++) text += ev.results[i][0].transcript;
      setQuestion(base + text);
    };
    rec.onerror = (ev) => setError(new ApiError(`Speech recognition error: ${ev.error}`));
    rec.onend = () => setListening(false);
    recognition.current = rec;
    setListening(true);
    rec.start();
  }

  /* ----- Step 3-8: generate SQL ----- */
  async function generate() {
    setError(null);
    setResult(null);
    setBusy('generate');
    try {
      const r = await api.generate(question.trim());
      setSql(formatSql(r.sql));
      setGen({ historyId: r.historyId, mode: r.mode, valid: r.valid, errors: r.errors });
    } catch (e) {
      setGen(null);
      guard(e);
    } finally {
      setBusy('');
      loadHistory();
    }
  }

  /* ----- Step 9-11: run only after explicit confirmation ----- */
  async function execute() {
    if (!window.confirm(`Run this SELECT query on the MySQL database?\n\n${sql}`)) return;
    setError(null);
    setBusy('execute');
    try {
      const r = await api.execute({ historyId: gen?.historyId ?? null, question, sql, confirmed: true });
      setResult(r.result);
    } catch (e) {
      setResult(null);
      guard(e);
    } finally {
      setBusy('');
      loadHistory();
    }
  }

  async function exportAs(format) {
    setError(null);
    setBusy('export-' + format);
    try { await api.exportFile(format, question, sql); } catch (e) { guard(e); } finally { setBusy(''); }
  }

  function downloadJson() {
    const rows = result.rows.map((row) => Object.fromEntries(result.columns.map((c, i) => [c, row[i]])));
    const url = URL.createObjectURL(new Blob([JSON.stringify(rows, null, 2)], { type: 'application/json' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = 'sql-pilot-result.json';
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  }

  async function copySql() {
    try {
      await navigator.clipboard.writeText(sql);
      setCopied(true);
      setTimeout(() => setCopied(false), 1500);
    } catch {
      setError(new ApiError('Could not copy to the clipboard'));
    }
  }

  function clearWorkspace() {
    recognition.current?.abort();
    setQuestion('');
    setSql('');
    setGen(null);
    setResult(null);
    setError(null);
  }

  async function clearHistory() {
    if (!window.confirm('Delete the entire query history?')) return;
    await api.clearHistory().catch(guard);
    loadHistory();
  }

  function loadFromHistory(h) {
    setQuestion(h.question);
    setSql(formatSql(h.executedSql || h.generatedSql || ''));
    setMenuOpen(false);
    setGen({ historyId: h.id, mode: h.mode, valid: h.status !== 'REJECTED', errors: [] });
    setResult(null);
    setError(null);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  async function removeHistory(id) {
    try { await api.deleteHistory(id); loadHistory(); } catch (e) { guard(e); }
  }

  if (!authed) return <Login onLoggedIn={() => { setAuthed(true); loadHealth(); }} />;

  const canGenerate = question.trim().length > 0 && !busy;
  const canExecute = sql.trim().length > 0 && !busy && (gen ? gen.valid : true);

  return (
    <div className="app">
      <Sidebar
        username={username}
        open={menuOpen}
        schema={schema}
        history={history}
        onRestore={loadFromHistory}
        onDelete={removeHistory}
        onClear={clearHistory}
        onRefresh={loadHistory}
        onLogout={logout}
      />
      {menuOpen && <div className="scrim" onClick={() => setMenuOpen(false)} />}

      <div className="content">
        <header className="topbar">
          <button className="icon menu" title="Menu" onClick={() => setMenuOpen(true)}><Icon name="menu" size={20} /></button>
          <div className="badges">
            {health ? (
              <>
                <Badge label="Backend" status={health.backend.status} detail={health.backend.detail} />
                <Badge label="MySQL" status={health.database.status} detail={health.database.detail} />
                <Badge label="Read-only Mode" status={health.readOnlyDatabase.status} detail={health.readOnlyDatabase.detail} />
              </>
            ) : (
              <Badge label="Backend" status="DOWN" detail={healthError} />
            )}
          </div>
          <button onClick={clearWorkspace}>Clear Workspace</button>
          <ThemeToggle />
        </header>

        <main>
          <div className="hero">
            <span className="logo big"><Icon name="logo" size={24} /></span>
            <h1>What do you want to <em>know</em> today?</h1>
            <p>Ask about students, faculty, subjects, marks and fees.</p>
          </div>

          {/* ---------------- question ---------------- */}
          <section className="card glass">
            <h2><span className="step">1</span> Ask a question</h2>
            <div className="prompt">
              <textarea
                value={question}
                onChange={(e) => setQuestion(e.target.value)}
                onKeyDown={(e) => { if (e.key === 'Enter' && (e.ctrlKey || e.metaKey) && canGenerate) generate(); }}
                placeholder="e.g. Show all CSE students who scored more than 80 marks"
                rows={3}
                maxLength={500}
              />
              <div className="prompt-bar">
                <button
                  className={`mic ${listening ? 'on' : ''}`}
                  onClick={toggleMic}
                  disabled={!SpeechRecognition}
                  title={SpeechRecognition ? 'Speak your question' : 'Speech recognition needs Google Chrome or Microsoft Edge'}
                >
                  <Icon name={listening ? 'stop' : 'mic'} /> {listening ? 'Stop' : 'Speak'}
                </button>
                <span className="muted small">Ctrl + Enter</span>
                <button className="primary" disabled={!canGenerate} onClick={generate}>
                  {busy === 'generate' ? 'Generating…' : 'Generate SQL'} <Icon name="arrow" />
                </button>
              </div>
            </div>
            <div className="quick">
              {EXAMPLES.map((q) => <button key={q} className="chip-btn" onClick={() => setQuestion(q)}><span>{q}</span><Icon name="open" size={14} /></button>)}
            </div>
            {error && (
              <div className="alert error">
                <strong>{error.message}</strong>
                {error.details?.length > 0 && <ul>{error.details.map((d, i) => <li key={i}>{d}</li>)}</ul>}
              </div>
            )}
          </section>

          {/* ---------------- sql ---------------- */}
          <section className="card">
            <div className="card-head">
              <h2><span className="step">2</span> Review &amp; run SQL</h2>
              {gen?.valid && <span className="verified" title="Edited SQL is checked again on the server"><Icon name="check" size={13} /> Read-only SELECT verified</span>}
              <div className="tools">
                <button disabled={!sql} onClick={() => setSql(formatSql(sql))}>Format SQL</button>
                <button disabled={!sql} onClick={copySql}><Icon name={copied ? 'check' : 'copy'} /> {copied ? 'Copied' : 'Copy'}</button>
              </div>
            </div>
            <SqlEditor value={sql} onChange={setSql} />
            {gen && !gen.valid && (
              <div className="alert error">
                <strong>Rejected by the SQL security validator – cannot be executed:</strong>
                <ul>{gen.errors.map((e, i) => <li key={i}>{e}</li>)}</ul>
              </div>
            )}
            <div className="actions end">
              <button className="run" disabled={!canExecute} onClick={execute}>
                <Icon name="play" /> {busy === 'execute' ? 'Running…' : 'Confirm & Run Query'}
              </button>
            </div>
          </section>

          {/* ---------------- results ---------------- */}
          <section className="card">
            <div className="card-head">
              <h2><span className="step">3</span> Results</h2>
              {result && (
                <div className="tools">
                  {[['csv', 'Export CSV'], ['xlsx', 'Excel'], ['pdf', 'PDF']].map(([f, label]) => (
                    <button key={f} disabled={!!busy} onClick={() => exportAs(f)}>
                      <Icon name="download" /> {busy === 'export-' + f ? 'Preparing…' : label}
                    </button>
                  ))}
                  <button onClick={downloadJson}><Icon name="download" /> Download JSON</button>
                </div>
              )}
            </div>
            {result ? (
              <>
                <p className="summary">{result.summary}</p>
                <ResultTable result={result} />
                {result.chart && <ResultChart chart={result.chart} />}
              </>
            ) : (
              <div className="empty"><Icon name="table" size={28} /><p>Run a query to see the results here.</p></div>
            )}
          </section>
        </main>
      </div>
    </div>
  );
}
