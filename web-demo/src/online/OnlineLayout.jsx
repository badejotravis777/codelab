import { supabase } from '../lib/supabase.js';
import { REPO_URL } from '../lib/links.js';
import { useMe } from './ui.jsx';

export default function OnlineLayout({ children }) {
  const { profile } = useMe();

  async function signOut() {
    // 'local': sign out of this browser only (a lab computer), not the person's other devices.
    await supabase.auth.signOut({ scope: 'local' });
    window.location.hash = '#/';
  }

  return (
    <>
      <header className="topbar">
        <div className="topbar-inner">
          <a className="brand" href="#/">
            <span className="brand-mark" aria-hidden="true">{'{ }'}</span> CodeLab
          </a>
          <nav className="topnav" aria-label="Main">
            {profile ? (
              <>
                <a href="#/">My courses</a>
                {profile.role === 'admin' && <a href="#/admin">Accounts</a>}
                <a href="#/account" title="Your account">{profile.full_name || profile.email}</a>
                <button type="button" className="link-button" onClick={signOut}>Sign out</button>
              </>
            ) : (
              <a href="#/demo">Try the demo</a>
            )}
          </nav>
        </div>
      </header>
      <main className="container">{children}</main>
      <footer className="footer">
        <p>CodeLab: auto-grading and copy detection for programming courses. <a href={REPO_URL} target="_blank" rel="noreferrer">Open source</a>.</p>
        <p>Code is compiled and run by free public services (Compiler Explorer, Wandbox), so please don&rsquo;t put anything private in it.</p>
      </footer>
    </>
  );
}
