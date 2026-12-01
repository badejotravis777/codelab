// The website's connection to Supabase (the database and the logins).
//
// The two values come from environment variables set in Vercel (see SETUP.md). Both are PUBLIC:
// the publishable key only lets people do what the rules in supabase/schema.sql allow, which is
// why it is fine for it to be inside the website's code. Without them, the site is the demo only.

import { createClient } from '@supabase/supabase-js';
import { isOnline, SUPABASE_KEY, SUPABASE_URL } from './config.js';

export { isOnline };

export const supabase = isOnline
  ? createClient(SUPABASE_URL, SUPABASE_KEY, { auth: { persistSession: true, autoRefreshToken: true, storageKey: 'codelab-auth' } })
  : null;
