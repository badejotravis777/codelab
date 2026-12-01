// A tiny router based on the part of the address after "#", e.g. "#/course/3".
// Using "#" means any static host (Vercel, Netlify, GitHub Pages) can serve every page.
import { useEffect, useState } from 'react';
import { isOnline } from './config.js';

/** The address after "#/", split into parts: "#/course/3" gives ["course", "3"]. */
export function hashParts(hash = window.location.hash) {
  return hash.replace(/^#\/?/, '').split('/').filter(Boolean).map(decodeURIComponent);
}

export function useHashParts() {
  const [parts, setParts] = useState(() => hashParts());
  useEffect(() => {
    const onChange = () => {
      setParts(hashParts());
      window.scrollTo(0, 0);
    };
    window.addEventListener('hashchange', onChange);
    return () => window.removeEventListener('hashchange', onChange);
  }, []);
  return parts;
}

export function go(path) {
  window.location.hash = path;
}

// ---- The demo -------------------------------------------------------------------------------
// When CodeLab is connected to Supabase, the demo moves to "#/demo/..." and the real app takes
// "#/". Without Supabase, the demo is the whole site.

export const DEMO_ROOT = isOnline ? '#/demo' : '#';

/** A link inside the demo, e.g. demoHref('/lecturer'). */
export function demoHref(path) {
  return `${DEMO_ROOT}${path === '/' && isOnline ? '' : path}`;
}

export function parseDemoRoute(parts) {
  const rest = parts[0] === 'demo' ? parts.slice(1) : parts;
  if (rest[0] === 'a' && rest[1]) return { page: 'assignment', id: rest[1] };
  if (rest[0] === 'lecturer') return { page: 'lecturer' };
  if (rest[0] === 'compare' && rest[1]) return { page: 'compare', pair: Number(rest[1]) };
  return { page: 'home' };
}
