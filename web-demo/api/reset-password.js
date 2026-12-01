// POST /api/reset-password   { userId }   →   { password }
//
// Gives someone who forgot their password a one-time temporary password, which they must change
// after signing in. Administrators can reset anyone; lecturers can reset students in their courses.
// (Supabase can also send reset emails, but its free email service only sends a few per hour.)

import { randomInt } from 'node:crypto';
import { ApiError, route } from '../server/http.js';
import { adminClient, must, signedInUser } from '../server/supabase.js';

const ALPHABET = 'abcdefghjkmnpqrstuvwxyz23456789'; // no l/1 or o/0 to misread

/** Like "k7mq-x3vd-9tpe": easy to read out, and 12 random characters (about 59 bits). */
function temporaryPassword() {
  const group = () => Array.from({ length: 4 }, () => ALPHABET[randomInt(ALPHABET.length)]).join('');
  return `${group()}-${group()}-${group()}`;
}

export default route('POST', async ({ req, body }) => {
  const me = await signedInUser(req);
  const db = adminClient();

  const target = typeof body.userId === 'string'
    ? must(await db.from('profiles').select('id, role').eq('id', body.userId).maybeSingle())
    : null;
  if (!target) throw new ApiError(404, 'That account does not exist.');
  if (target.id === me.id) throw new ApiError(400, 'To change your own password, use "Change password".');

  let allowed = me.role === 'admin';
  if (!allowed && me.role === 'lecturer' && target.role === 'student') {
    const shared = must(await db.from('enrollments').select('course_id, courses!inner(lecturer_id)')
      .eq('student_id', target.id).eq('courses.lecturer_id', me.id).limit(1));
    allowed = shared.length > 0;
  }
  if (!allowed) throw new ApiError(403, 'You can only reset the passwords of students in your own courses.');

  const password = temporaryPassword();
  must(await db.auth.admin.updateUserById(target.id, { password }));
  must(await db.from('profiles').update({ must_change_password: true }).eq('id', target.id));
  return { password };
});
