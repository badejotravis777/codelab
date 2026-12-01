import { REPO_URL } from '../lib/links.js';
import { demoHref } from '../lib/router.js';
import { isOnline } from '../lib/config.js';

export default function DemoLayout({ route, children }) {
  const studentActive = route.page === 'home' || route.page === 'assignment';
  const lecturerActive = route.page === 'lecturer' || route.page === 'compare';
  return (
    <>
      <header className="topbar">
        <div className="topbar-inner">
          <a className="brand" href={demoHref('/')}>
            <span className="brand-mark" aria-hidden="true">{'{ }'}</span> CodeLab <span className="demo-pill">Demo</span>
          </a>
          <nav className="topnav" aria-label="Main">
            <a href={demoHref('/')} className={studentActive ? 'active' : ''}>Assignments</a>
            <a href={demoHref('/lecturer')} className={lecturerActive ? 'active' : ''}>Lecturer view</a>
            {isOnline ? <a href="#/">Sign in</a> : <a href={REPO_URL} target="_blank" rel="noreferrer">Source code</a>}
          </nav>
        </div>
      </header>
      <main className="container">{children}</main>
      <footer className="footer">
        <p>A demo of CodeLab, built in Java. Everything shown is an invented example class.</p>
        <p>Your code is compiled and run by free public services (<a href="https://godbolt.org" target="_blank" rel="noreferrer">Compiler
          Explorer</a> and <a href="https://wandbox.org" target="_blank" rel="noreferrer">Wandbox</a>), so please don't paste anything private.</p>
      </footer>
    </>
  );
}
