// Helpers for talking to the database and to the grading server from React pages.

import { useCallback, useEffect, useRef, useState } from 'react';
import { supabase } from './supabase.js';

/** Turns database errors into sentences people can act on. */
export function friendlyError(error) {
  const message = error?.message ?? String(error);
  if (/JWT expired|invalid JWT|refresh token/i.test(message)) return 'Your session has ended. Please sign in again.';
  if (/permission denied|row-level security/i.test(message)) return 'You do not have permission to do that.';
  if (/Failed to fetch|NetworkError|Load failed/i.test(message)) return 'Could not reach the server. Check your internet connection and try again.';
  return message;
}

/** Awaits a Supabase query and returns its data, or throws an error with a friendly message. */
export async function q(query) {
  const { data, error } = await query;
  if (error) throw new Error(friendlyError(error));
  return data;
}

/**
 * Calls one of CodeLab's server functions (../../api), sending the signed-in person's login
 * token so the server knows who is asking.
 */
export async function callApi(path, body) {
  const { data } = await supabase.auth.getSession();
  let response;
  try {
    response = await fetch(path, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(data.session ? { Authorization: `Bearer ${data.session.access_token}` } : {}),
      },
      body: JSON.stringify(body),
    });
  } catch {
    throw new Error('Could not reach the CodeLab server. Check your internet connection and try again.');
  }
  let payload = null;
  try {
    payload = await response.json();
  } catch {
    // Not JSON: for example the hosting service's own error page.
  }
  if (!response.ok) {
    throw new Error(payload?.error ?? (response.status === 504
      ? 'The grading server took too long to answer. Please try again.'
      : `The server answered with an error (${response.status}).`));
  }
  return payload;
}

/**
 * Loads data for a page: const { data, error, loading, reload } = useLoad(() => q(...), [id]).
 * If the inputs change while a load is running, the older answer is ignored.
 */
export function useLoad(load, deps) {
  const [state, setState] = useState({ loading: true, data: null, error: null });
  const latest = useRef(0);
  const loadRef = useRef(load);
  loadRef.current = load;

  const reload = useCallback(async () => {
    const ticket = ++latest.current;
    setState((s) => ({ ...s, loading: true, error: null }));
    try {
      const data = await loadRef.current();
      if (ticket === latest.current) setState({ loading: false, data, error: null });
    } catch (error) {
      if (ticket === latest.current) setState({ loading: false, data: null, error: friendlyError(error) });
    }
  }, []);

  useEffect(() => {
    reload();
    // The page decides when to reload by listing its inputs in deps.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps);

  return { ...state, reload };
}
