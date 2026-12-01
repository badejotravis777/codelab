// Is this site connected to Supabase? Kept separate from supabase.js so that the demo pages can
// ask without downloading the Supabase library (it is only loaded once someone uses the real app).
export const SUPABASE_URL = import.meta.env.VITE_SUPABASE_URL;
export const SUPABASE_KEY = import.meta.env.VITE_SUPABASE_PUBLISHABLE_KEY || import.meta.env.VITE_SUPABASE_ANON_KEY;
export const isOnline = Boolean(SUPABASE_URL && SUPABASE_KEY);
