import React, { useRef } from 'react';

const TOKEN = /'(?:[^']|'')*'?|"[^"]*"?|`[^`]*`?|\s+|\d+(?:\.\d+)?|\w+|./g;
const KEYWORDS = new Set(('select from where join left right inner outer cross on and or not in between like is null as group by order '
  + 'having limit offset distinct asc desc union all case when then else end exists').split(' '));
const FUNCTIONS = new Set(['count', 'sum', 'avg', 'min', 'max', 'round', 'concat', 'coalesce', 'year', 'month']);

/** Re-arranges whitespace only: one clause per line. Strings are never touched. */
export function formatSql(sql) {
  if (/--|#|\/\*/.test(sql)) return sql; // joining lines would change the meaning of a comment
  const tokens = (sql.match(TOKEN) || []).map((t) => (/^\s+$/.test(t) ? ' ' : t));
  let out = '';
  let depth = 0;
  let inSelect = false;
  let between = false;
  let joinPrefix = false;
  const newline = (indent = '') => { out = out.trimEnd() + (out.trim() ? '\n' + indent : ''); };

  for (let i = 0; i < tokens.length; i++) {
    const t = tokens[i];
    const w = t.toLowerCase();
    if (t === ' ') { if (out && !/\s$/.test(out)) out += ' '; continue; }
    if (t === '(') depth++;
    if (t === ')') depth--;
    if (depth === 0) {
      if (w === 'select') { newline(); inSelect = true; }
      else if (['from', 'where', 'group', 'order', 'having', 'limit', 'union'].includes(w)) { newline(); inSelect = false; }
      else if (['left', 'right', 'inner', 'cross'].includes(w)) { newline(); joinPrefix = true; }
      else if (w === 'join') { if (!joinPrefix) newline(); joinPrefix = false; }
      else if (w === 'between') between = true;
      else if (w === 'and') { if (between) between = false; else newline('  '); }
      else if (w === 'or') newline('  ');
    }
    out += t;
    if (t === ',' && depth === 0 && inSelect) out += '\n      ';
    // the space that followed a comma is dropped after a line break
    if (out.endsWith('\n      ') && tokens[i + 1] === ' ') i++;
  }
  return out.trim();
}

function highlight(sql) {
  return (sql.match(TOKEN) || []).map((t, i) => {
    const w = t.toLowerCase();
    let cls = '';
    if (/^['"]/.test(t)) cls = 'tk-str';
    else if (/^\d/.test(t)) cls = 'tk-num';
    else if (KEYWORDS.has(w)) cls = 'tk-kw';
    else if (FUNCTIONS.has(w)) cls = 'tk-fn';
    return cls ? <span key={i} className={cls}>{t}</span> : t;
  });
}

/** Editable SQL box: a transparent textarea on top of a highlighted copy of the same text. */
export default function SqlEditor({ value, onChange }) {
  const paint = useRef(null);
  const gutter = useRef(null);
  const lines = Math.max(value.split('\n').length, 8);

  function sync(e) {
    paint.current.scrollTop = e.target.scrollTop;
    paint.current.scrollLeft = e.target.scrollLeft;
    gutter.current.scrollTop = e.target.scrollTop;
  }

  return (
    <div className="editor">
      <div className="gutter" ref={gutter}>
        {Array.from({ length: lines }, (_, i) => <div key={i}>{i + 1}</div>)}
      </div>
      <div className="code">
        <pre ref={paint} aria-hidden="true">{highlight(value)}{'\n'}</pre>
        <textarea
          aria-label="SQL query"
          value={value}
          onChange={(e) => onChange(e.target.value)}
          onScroll={sync}
          placeholder="Generated SQL appears here. You can edit it before running."
          spellCheck={false}
          wrap="off"
        />
      </div>
    </div>
  );
}
