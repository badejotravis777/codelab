import { useState } from 'react';
import { supabase } from '../lib/supabase.js';
import { q } from '../lib/db.js';
import { ErrorBox, Field, ROLE_LABELS, useMe } from './ui.jsx';
import ChangePassword from './ChangePassword.jsx';

export default function AccountPage() {
  const { profile, reloadProfile } = useMe();
  const [fullName, setFullName] = useState(profile.full_name);
  const [matric, setMatric] = useState(profile.matric_number ?? '');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [saved, setSaved] = useState(false);

  async function save(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setSaved(false);
    try {
      const matricNumber = matric.trim().toUpperCase() || null;
      if (matricNumber && matricNumber !== profile.matric_number
        && await q(supabase.rpc('matric_number_taken', { p_matric_number: matricNumber }))) {
        throw new Error('That matric number is already registered to another account.');
      }
      await q(supabase.from('profiles').update({ full_name: fullName.trim(), matric_number: matricNumber }).eq('id', profile.id));
      await reloadProfile();
      setSaved(true);
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Your account</h1>
          <p className="subtitle">{profile.email} · {ROLE_LABELS[profile.role]}</p>
        </div>
      </div>
      <div className="grid grid-2">
        <section className="card">
          <h2>Your details</h2>
          <form onSubmit={save} className="form">
            <Field label="Full name">
              <input type="text" required maxLength={100} value={fullName} onChange={(e) => setFullName(e.target.value)} />
            </Field>
            <Field label="Matric number" hint={profile.role === 'student' ? 'Your lecturer uses this in the gradebook.' : 'Students only.'}>
              <input type="text" maxLength={40} value={matric} onChange={(e) => setMatric(e.target.value)} />
            </Field>
            <ErrorBox error={error} />
            {saved && <div className="alert alert-info" role="status">Saved.</div>}
            <div className="actions">
              <button className="btn btn-primary" type="submit" disabled={busy}>{busy ? 'Saving...' : 'Save'}</button>
            </div>
          </form>
        </section>
        <ChangePassword />
      </div>
    </>
  );
}
