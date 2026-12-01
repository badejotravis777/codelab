import { useState } from 'react';
import { supabase } from '../lib/supabase.js';
import { friendlyError } from '../lib/db.js';
import { ErrorBox, Field } from './ui.jsx';

export default function SignIn() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    const { error: failure } = await supabase.auth.signInWithPassword({ email: email.trim(), password });
    setBusy(false);
    if (failure) {
      setError(/invalid login credentials/i.test(failure.message)
        ? 'That email and password do not match an account.'
        : /email not confirmed/i.test(failure.message)
          ? 'Please confirm your email address first: open the link Supabase sent you.'
          : friendlyError(failure));
    }
    // On success, OnlineApp notices the new session and shows the courses.
  }

  return (
    <div className="auth-wrap">
      <section className="card auth-card">
        <h1>Sign in to CodeLab</h1>
        <p className="muted">Write Java, get feedback in seconds, and submit your assignments.</p>
        <form onSubmit={submit} className="form">
          <Field label="Email">
            <input type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
          </Field>
          <Field label="Password">
            <input type="password" autoComplete="current-password" required value={password} onChange={(e) => setPassword(e.target.value)} />
          </Field>
          <ErrorBox error={error} />
          <button className="btn btn-primary btn-big" type="submit" disabled={busy}>{busy ? 'Signing in...' : 'Sign in'}</button>
        </form>
        <p className="small" style={{ marginTop: 16 }}>New here? <a href="#/signup">Create an account</a></p>
        <p className="small muted">Forgot your password? Ask your lecturer (or the administrator) for a temporary one.</p>
      </section>
      <p className="center small muted">Just looking? <a href="#/demo">Try the demo</a> without an account.</p>
    </div>
  );
}
