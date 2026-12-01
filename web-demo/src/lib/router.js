// A tiny router based on the part of the address after "#", e.g. "#/a/grade-calculator".
// Using "#" means any static host (Vercel, Netlify, GitHub Pages) can serve every page.
import { useEffect, useState } from 'react';

function parse(hash) {
  const parts = hash.replace(/^#\/?/, '').split('/').filter(Boolean).map(decodeURIComponent);
  if (parts[0] === 'a' && parts[1]) return { page: 'assignment', id: parts[1] };
  if (parts[0] === 'lecturer') return { page: 'lecturer' };
  if (parts[0] === 'compare' && parts[1]) return { page: 'compare', pair: Number(parts[1]) };
  return { page: 'home' };
}

export function useRoute() {
  const [route, setRoute] = useState(() => parse(window.location.hash));
  useEffect(() => {
    const onChange = () => {
      setRoute(parse(window.location.hash));
      window.scrollTo(0, 0);
    };
    window.addEventListener('hashchange', onChange);
    return () => window.removeEventListener('hashchange', onChange);
  }, []);
  return route;
}
