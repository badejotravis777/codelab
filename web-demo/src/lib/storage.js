// Remembers each visitor's code and best score in their own browser. Storage can be unavailable
// (private windows, blocked cookies), so every access is wrapped and the site works without it.
const PREFIX = 'codelab-demo:';

export function load(key, fallback) {
  try {
    const value = window.localStorage.getItem(PREFIX + key);
    return value === null ? fallback : JSON.parse(value);
  } catch {
    return fallback;
  }
}

export function save(key, value) {
  try {
    window.localStorage.setItem(PREFIX + key, JSON.stringify(value));
  } catch {
    // Not saved; nothing else to do.
  }
}
