import { useState } from 'react';
import { supabase } from '../lib/supabase.js';
import { friendlyError, q } from '../lib/db.js';
import { ErrorBox, Field, useMe } from './ui.jsx';

/** `forced`: shown instead of every page after signing in with a temporary password. */
export default function ChangePassword({ forced = false }) {
  const { reloadProfile } = useMe();
  const [password, setPassword] = useState('');
  const [again, setAgain] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [done, setDone] = useState(false);

  async function submit(event) {
    event.preventDefault();
    setError(null);
    setDone(false);
    if (password.length < 8) return setError('Please choose a password of at least 8 characters.');
    if (password !== again) return setError('The two passwords are different.');
    setBusy(true);
    try {
      const { error: failure } = await supabase.auth.updateUser({ password });
      if (failure) {
        throw new Error(/different from the old/i.test(failure.message) ? 'Please choose a new password, not the old one.' : friendlyError(failure));
      }
      await q(supabase.rpc('password_changed'));
      setPassword('');
      setAgain('');
      setDone(true);
      await reloadProfile();
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className={forced ? 'card auth-card' : 'card'}>
      <h2>{forced ? 'Choose a new password' : 'Change password'}</h2>
      {forced && <p>You signed in with a temporary password. Choose your own password to continue.</p>}
      <form onSubmit={submit} className="form">
        <Field label="New password" hint="At least 8 characters.">
          <input type="password" autoComplete="new-password" required minLength={8} value={password} onChange={(e) => setPassword(e.target.value)} />
        </Field>
        <Field label="New password again">
          <input type="password" autoComplete="new-password" required value={again} onChange={(e) => setAgain(e.target.value)} />
        </Field>
        <ErrorBox error={error} />
        {done && <div className="alert alert-info" role="status">Your password has been changed.</div>}
        <div className="actions">
          <button className="btn btn-primary" type="submit" disabled={busy}>{busy ? 'Saving...' : 'Save new password'}</button>
        </div>
      </form>
    </section>
  );
}
