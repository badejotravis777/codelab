import { useState } from 'react';
import { supabase } from '../lib/supabase.js';
import { friendlyError, q } from '../lib/db.js';
import { ErrorBox, Field } from './ui.jsx';

export default function SignUp() {
  const [form, setForm] = useState({ fullName: '', matric: '', email: '', password: '', role: 'student' });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [checkEmail, setCheckEmail] = useState(false);
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });
  const student = form.role === 'student';

  async function submit(event) {
    event.preventDefault();
    setError(null);
    if (form.password.length < 8) {
      setError('Please choose a password of at least 8 characters.');
      return;
    }
    setBusy(true);
    try {
      const matric = student ? form.matric.trim().toUpperCase() : '';
      if (matric && await q(supabase.rpc('matric_number_taken', { p_matric_number: matric }))) {
        throw new Error('That matric number is already registered. If it is yours, ask your lecturer to check.');
      }
      const { data, error: failure } = await supabase.auth.signUp({
        email: form.email.trim(),
        password: form.password,
        options: { data: { full_name: form.fullName.trim(), matric_number: matric, requested_role: form.role } },
      });
      if (failure) {
        throw new Error(/already registered|already exists/i.test(failure.message)
          ? 'An account with this email already exists. Sign in instead.'
          : /database error saving new user/i.test(failure.message)
            ? 'The account could not be created. That matric number may already be registered.'
            : friendlyError(failure));
      }
      // With "Confirm email" turned off in Supabase (see SETUP.md) the person is signed in now.
      if (!data.session) setCheckEmail(true);
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }

  if (checkEmail) {
    return (
      <section className="card auth-card">
        <h1>Check your email</h1>
        <p>We sent a confirmation link to <strong>{form.email}</strong>. Open it, then <a href="#/">sign in</a>.</p>
      </section>
    );
  }

  return (
    <div className="auth-wrap">
      <section className="card auth-card">
        <h1>Create your CodeLab account</h1>
        <form onSubmit={submit} className="form">
          <fieldset className="choice">
            <legend className="field-label">I am a</legend>
            <label><input type="radio" name="role" value="student" checked={student} onChange={set('role')} /> Student</label>
            <label><input type="radio" name="role" value="lecturer" checked={!student} onChange={set('role')} /> Lecturer</label>
          </fieldset>
          <Field label="Full name" hint="As it should appear in your lecturer's gradebook.">
            <input type="text" autoComplete="name" required maxLength={100} value={form.fullName} onChange={set('fullName')} />
          </Field>
          {student && (
            <Field label="Matric number" hint="For example 24/1234 or CU/24/CSC/001.">
              <input type="text" required maxLength={40} value={form.matric} onChange={set('matric')} />
            </Field>
          )}
          <Field label="Email">
            <input type="email" autoComplete="email" required value={form.email} onChange={set('email')} />
          </Field>
          <Field label="Password" hint="At least 8 characters.">
            <input type="password" autoComplete="new-password" required minLength={8} value={form.password} onChange={set('password')} />
          </Field>
          {!student && (
            <p className="small alert alert-info">Lecturer accounts start as student accounts. The CodeLab administrator then
              gives you lecturer access, so you can create courses.</p>
          )}
          <ErrorBox error={error} />
          <button className="btn btn-primary btn-big" type="submit" disabled={busy}>{busy ? 'Creating your account...' : 'Create account'}</button>
        </form>
        <p className="small" style={{ marginTop: 16 }}>Already have an account? <a href="#/">Sign in</a></p>
      </section>
    </div>
  );
}
