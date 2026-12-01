export const REPO_URL = 'https://github.com/badejotravis777/codelab';

export default function Layout({ route, children }) {
  const studentActive = route.page === 'home' || route.page === 'assignment';
  const lecturerActive = route.page === 'lecturer' || route.page === 'compare';
  return (
    <>
      <header className="topbar">
        <div className="topbar-inner">
          <a className="brand" href="#/">
            <span className="brand-mark" aria-hidden="true">{'{ }'}</span> CodeLab <span className="demo-pill">Demo</span>
          </a>
          <nav className="topnav" aria-label="Main">
            <a href="#/" className={studentActive ? 'active' : ''}>Assignments</a>
            <a href="#/lecturer" className={lecturerActive ? 'active' : ''}>Lecturer view</a>
            <a href={REPO_URL} target="_blank" rel="noreferrer">Source code</a>
          </nav>
        </div>
      </header>
      <main className="container">{children}</main>
      <footer className="footer">
        <p>A demo of CodeLab, built in Java. Everything shown is an invented example class.</p>
        <p>Your code is compiled and run by <a href="https://wandbox.org" target="_blank" rel="noreferrer">Wandbox</a>, a free
          public service, so please don't paste anything private.</p>
      </footer>
    </>
  );
}
