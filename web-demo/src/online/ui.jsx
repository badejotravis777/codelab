// Small building blocks shared by the pages of the online app.
import { cloneElement, createContext, isValidElement, useContext, useId } from 'react';

/** The signed-in person: { session, profile, reloadProfile }. */
export const MeContext = createContext(null);
export const useMe = () => useContext(MeContext);

export function Loading({ text = 'Loading...' }) {
  return <p className="muted" role="status"><span className="spinner" aria-hidden="true" /> {text}</p>;
}

export function ErrorBox({ error, onRetry }) {
  if (!error) return null;
  return (
    <div className="alert alert-error" role="alert">
      <p>{error}</p>
      {onRetry && <button type="button" className="btn btn-small" onClick={onRetry}>Try again</button>}
    </div>
  );
}

/** A labelled form control. The hint is linked with aria-describedby, so screen readers read it after the label. */
export function Field({ label, hint, children }) {
  const id = useId();
  const hintId = hint ? `${id}-hint` : undefined;
  const control = isValidElement(children) ? cloneElement(children, { id, 'aria-describedby': hintId }) : children;
  return (
    <div className="field">
      <label className="field-label" htmlFor={id}>{label}</label>
      {control}
      {hint && <span className="field-hint" id={hintId}>{hint}</span>}
    </div>
  );
}

export function NotFound({ what = 'page' }) {
  return (
    <section className="card">
      <h1>Not found</h1>
      <p>This {what} does not exist, or you do not have access to it.</p>
      <a className="btn" href="#/">Back to my courses</a>
    </section>
  );
}

export function firstName(profile) {
  return (profile?.full_name || '').split(/\s+/)[0] || 'there';
}

export const ROLE_LABELS = { student: 'Student', lecturer: 'Lecturer', admin: 'Administrator' };
