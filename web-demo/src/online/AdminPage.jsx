// For the administrator: every account, with lecturer requests, roles and password resets.
import { useState } from 'react';
import { supabase } from '../lib/supabase.js';
import { callApi, q, useLoad } from '../lib/db.js';
import { formatDate } from '../lib/format.js';
import { ErrorBox, Loading, ROLE_LABELS, useMe } from './ui.jsx';

export default function AdminPage() {
  const { profile: me } = useMe();
  const [filter, setFilter] = useState('');
  const [error, setError] = useState(null);
  const [message, setMessage] = useState(null);
  const { data, error: loadError, loading, reload } = useLoad(
    () => q(supabase.from('profiles').select('*').order('created_at', { ascending: false })), []);

  async function run(action) {
    setError(null);
    try {
      await action();
      await reload();
    } catch (failure) {
      setError(failure.message);
    }
  }

  const setRole = (person, role) => run(() => q(supabase.rpc('set_role', { p_user: person.id, p_role: role })));

  const editDetails = (person) => {
    const fullName = window.prompt('Full name', person.full_name);
    if (fullName === null) return;
    const matric = window.prompt('Matric number (empty for none)', person.matric_number ?? '');
    if (matric === null) return;
    run(() => q(supabase.rpc('admin_update_profile', { p_user: person.id, p_full_name: fullName, p_matric_number: matric })));
  };

  async function resetPassword(person) {
    if (!window.confirm(`Give ${person.full_name || person.email} a temporary password? Their current password will stop working.`)) return;
    setError(null);
    try {
      const { password } = await callApi('/api/reset-password', { userId: person.id });
      setMessage({ name: person.full_name || person.email, password });
    } catch (failure) {
      setError(failure.message);
    }
  }

  if (loading && !data) return <Loading />;
  if (loadError) return <ErrorBox error={loadError} onRetry={reload} />;

  const needle = filter.trim().toLowerCase();
  const people = data.filter((p) => !needle || [p.full_name, p.email, p.matric_number].some((v) => v?.toLowerCase().includes(needle)));
  const requests = data.filter((p) => p.requested_lecturer && p.role === 'student');

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Accounts</h1>
          <p className="subtitle">{data.length} account{data.length === 1 ? '' : 's'} · you are the administrator</p>
        </div>
      </div>
      {message && (
        <div className="alert alert-warn" role="status">
          <p>Temporary password for <strong>{message.name}</strong>: <span className="mono big-code">{message.password}</span></p>
          <p className="small">Give it to them privately. They will choose a new password when they sign in.</p>
          <button type="button" className="btn btn-small" onClick={() => setMessage(null)}>Done</button>
        </div>
      )}
      <ErrorBox error={error} />

      {requests.length > 0 && (
        <section className="card">
          <h2>Asking for lecturer access</h2>
          <ul className="plain-list">
            {requests.map((p) => (
              <li key={p.id} className="actions">
                <span><strong>{p.full_name}</strong> <span className="small muted">{p.email}</span></span>
                <button type="button" className="btn btn-small btn-primary" onClick={() => setRole(p, 'lecturer')}>Make lecturer</button>
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className="card">
        <div className="card-header">
          <h2>All accounts</h2>
          <input type="search" placeholder="Search by name, email or matric number" aria-label="Search accounts"
            className="search" value={filter} onChange={(e) => setFilter(e.target.value)} />
        </div>
        <div className="table-wrap">
          <table className="data">
            <thead><tr><th>Name</th><th>Email</th><th>Matric number</th><th>Role</th><th>Joined</th><th /></tr></thead>
            <tbody>
              {people.map((p) => (
                <tr key={p.id}>
                  <td>{p.full_name}</td>
                  <td className="small">{p.email}</td>
                  <td className="mono">{p.matric_number}</td>
                  <td>
                    {p.id === me.id ? <span className="badge badge-info">{ROLE_LABELS[p.role]}</span> : (
                      <select aria-label={`Role of ${p.full_name}`} value={p.role} onChange={(e) => setRole(p, e.target.value)}>
                        {Object.entries(ROLE_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                      </select>
                    )}
                  </td>
                  <td className="small muted">{formatDate(p.created_at)}</td>
                  <td className="right">
                    <div className="actions" style={{ justifyContent: 'flex-end' }}>
                      <button type="button" className="btn btn-small" onClick={() => editDetails(p)}>Edit</button>
                      {p.id !== me.id && <button type="button" className="btn btn-small" onClick={() => resetPassword(p)}>Reset password</button>}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </>
  );
}
