// The real CodeLab, connected to Supabase: sign-in, then the page for the current address.
import { lazy, Suspense, useCallback, useEffect, useMemo, useState } from 'react';
import { supabase } from '../lib/supabase.js';
import { q } from '../lib/db.js';
import { ErrorBox, Loading, MeContext, NotFound } from './ui.jsx';
import OnlineLayout from './OnlineLayout.jsx';
import SignIn from './SignIn.jsx';
import SignUp from './SignUp.jsx';
import ChangePassword from './ChangePassword.jsx';
import Dashboard from './Dashboard.jsx';
import CoursePage from './CoursePage.jsx';
import AccountPage from './AccountPage.jsx';
import AdminPage from './AdminPage.jsx';
import SubmissionPage from './SubmissionPage.jsx';

// Pages with the code editor are loaded only when needed (the editor is the biggest download).
const AssignmentRoute = lazy(() => import('./AssignmentRoute.jsx'));
const AssignmentEditor = lazy(() => import('./AssignmentEditor.jsx'));

function Page({ parts, profile }) {
  const [section, id, sub] = parts;
  const number = Number(id);
  if (!section) return <Dashboard />;
  if (section === 'account') return <AccountPage />;
  if (section === 'admin') return profile.role === 'admin' ? <AdminPage /> : <NotFound />;
  if (section === 'course' && Number.isSafeInteger(number)) {
    return sub === 'new' ? <AssignmentEditor courseId={number} /> : <CoursePage key={number} courseId={number} />;
  }
  if (section === 'assignment' && Number.isSafeInteger(number)) {
    return <AssignmentRoute key={number} assignmentId={number} view={parts.slice(2)} />;
  }
  if (section === 'submission' && Number.isSafeInteger(number)) return <SubmissionPage key={number} submissionId={number} />;
  return <NotFound />;
}

export default function OnlineApp({ parts }) {
  const [session, setSession] = useState(undefined); // undefined while we find out
  const [profile, setProfile] = useState(null);
  const [profileError, setProfileError] = useState(null);

  useEffect(() => {
    supabase.auth.getSession().then(({ data }) => setSession(data.session));
    // Only remember the session here: Supabase asks that no other Supabase call is made inside this callback.
    const { data } = supabase.auth.onAuthStateChange((_event, next) => setSession(next));
    return () => data.subscription.unsubscribe();
  }, []);

  const userId = session?.user?.id;
  const reloadProfile = useCallback(async () => {
    if (!userId) {
      setProfile(null);
      return;
    }
    try {
      setProfileError(null);
      setProfile(await q(supabase.from('profiles').select('*').eq('id', userId).single()));
    } catch (error) {
      setProfileError(error.message);
    }
  }, [userId]);
  useEffect(() => {
    reloadProfile();
  }, [reloadProfile]);

  const me = useMemo(() => ({ session, profile, reloadProfile }), [session, profile, reloadProfile]);

  let content;
  if (session === undefined) {
    content = <Loading />;
  } else if (!session) {
    content = parts[0] === 'signup' ? <SignUp /> : <SignIn />;
  } else if (profileError) {
    content = <ErrorBox error={profileError} onRetry={reloadProfile} />;
  } else if (!profile || profile.id !== userId) {
    content = <Loading />;
  } else if (profile.must_change_password) {
    content = <ChangePassword forced />;
  } else {
    content = (
      <Suspense fallback={<Loading text="Loading the editor..." />}>
        <Page parts={parts[0] === 'signup' ? [] : parts} profile={profile} />
      </Suspense>
    );
  }

  return (
    <MeContext.Provider value={me}>
      <OnlineLayout>{content}</OnlineLayout>
    </MeContext.Provider>
  );
}
