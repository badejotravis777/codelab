// The no-account demo: an invented class, with grading done in the browser.
import { lazy, Suspense } from 'react';
import { parseDemoRoute } from '../lib/router.js';
import DemoLayout from './DemoLayout.jsx';
import Home from './Home.jsx';
import LecturerPage from './LecturerPage.jsx';
import ComparePage from './ComparePage.jsx';
import demo from '../data/demo.json';

// The assignment page includes the code editor, the biggest download, so it is only loaded
// when someone opens an assignment. The home page stays light on mobile data.
const AssignmentPage = lazy(() => import('./AssignmentPage.jsx'));

export default function DemoApp({ parts }) {
  const route = parseDemoRoute(parts);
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
  return <DemoLayout route={route}>{page}</DemoLayout>;
}
