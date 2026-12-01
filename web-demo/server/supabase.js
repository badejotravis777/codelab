// The server's connection to Supabase, with the SECRET key.
//
// The secret key bypasses every Row Level Security rule, which is exactly what grading needs (it
// reads hidden tests and writes scores). That is also why it must never reach a browser: it is only
// ever read here, from a Vercel environment variable without the VITE_ prefix (Vite only puts
// VITE_ variables into the website's code).

import { createClient } from '@supabase/supabase-js';
import { ApiError } from './http.js';

let client = null;

export function adminClient() {
  const url = process.env.SUPABASE_URL || process.env.VITE_SUPABASE_URL;
  const key = process.env.SUPABASE_SECRET_KEY || process.env.SUPABASE_SERVICE_ROLE_KEY;
  if (!url || !key) {
    throw new ApiError(500, 'The grading server is not set up yet: add VITE_SUPABASE_URL and SUPABASE_SECRET_KEY '
      + 'to the Vercel project\'s environment variables, then redeploy (see web-demo/SETUP.md).');
  }
  client ??= createClient(url, key, { auth: { persistSession: false, autoRefreshToken: false } });
  return client;
}

/** Unwraps a Supabase answer: returns the data, or throws the database error. */
export function must({ data, error }) {
  if (error) throw new Error(`Supabase: ${error.message}`);
  return data;
}

/**
 * Who is making this request? The website sends the person's login token (the "access token"
 * Supabase gave them at sign-in); Supabase checks it, so it cannot be forged.
 * Returns their profile row.
 */
export async function signedInUser(req) {
  const header = req.headers.authorization ?? '';
  const token = header.startsWith('Bearer ') ? header.slice('Bearer '.length) : '';
  if (!token) throw new ApiError(401, 'Please sign in.');
  const db = adminClient();
  const { data, error } = await db.auth.getUser(token);
  if (error || !data?.user) throw new ApiError(401, 'Your session has ended. Please sign in again.');
  const profile = must(await db.from('profiles').select('*').eq('id', data.user.id).maybeSingle());
  if (!profile) throw new ApiError(401, 'Your account has no profile. Please sign in again.');
  return profile;
}
