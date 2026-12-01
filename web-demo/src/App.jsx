import { lazy, Suspense } from 'react';
import { useRoute } from './lib/router.js';
import Layout from './components/Layout.jsx';
import Home from './pages/Home.jsx';
import LecturerPage from './pages/LecturerPage.jsx';
import ComparePage from './pages/ComparePage.jsx';
import demo from './data/demo.json';

// The assignment page includes the code editor, the biggest download, so it is only loaded
// when someone opens an assignment. The home page stays light on mobile data.
const AssignmentPage = lazy(() => import('./pages/AssignmentPage.jsx'));

export default function App() {
  const route = useRoute();
  let page;
  if (route.page === 'assignment') {
    const assignment = demo.assignments.find((a) => a.id === route.id);
    page = assignment
      ? (
        <Suspense fallback={<p className="muted">Loading the editor...</p>}>
          <AssignmentPage key={assignment.id} assignment={assignment} />
        </Suspense>
      )
      : <Home demo={demo} />;
  } else if (route.page === 'lecturer') {
    page = <LecturerPage demo={demo} />;
  } else if (route.page === 'compare') {
    page = <ComparePage demo={demo} pairIndex={route.pair} />;
  } else {
    page = <Home demo={demo} />;
  }
  return <Layout route={route}>{page}</Layout>;
}
