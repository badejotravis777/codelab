import { lazy, Suspense } from 'react';
import { useHashParts } from './lib/router.js';
import { isOnline } from './lib/config.js';
import DemoApp from './demo/DemoApp.jsx';

// With Supabase connected (see SETUP.md) the site is the real CodeLab: accounts, courses and
// saved grades. The demo stays available at #/demo. Without Supabase, the demo is the whole site.
const OnlineApp = lazy(() => import('./online/OnlineApp.jsx'));

export default function App() {
  const parts = useHashParts();
  if (!isOnline || parts[0] === 'demo') return <DemoApp parts={parts} />;
  return (
    <Suspense fallback={<p className="container muted">Loading CodeLab...</p>}>
      <OnlineApp parts={parts} />
    </Suspense>
  );
}
