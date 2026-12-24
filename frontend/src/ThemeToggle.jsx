import React, { useEffect, useState } from 'react';
import Icon from './icons.jsx';

/** Day / night switch. The choice is remembered in the browser. */
export default function ThemeToggle({ className = '' }) {
  const [theme, setTheme] = useState(document.documentElement.dataset.theme || 'dark');

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
    localStorage.setItem('sqlpilot-theme', theme);
  }, [theme]);

  const next = theme === 'dark' ? 'light' : 'dark';
  return (
    <button type="button" className={`theme-toggle ${className}`} onClick={() => setTheme(next)} title={`Switch to ${next} mode`}>
      <Icon name={theme === 'light' ? 'sun' : 'moon'} /> <span>{theme === 'light' ? 'Day' : 'Night'}</span>
    </button>
  );
}
