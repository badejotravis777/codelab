// POST /api/submit   { assignmentId, code }   →   { submission }
//
// A student submits their code for grading. This is the only way a score gets into the database:
// the website cannot write scores itself (see supabase/schema.sql), so nobody can fake one.
//
// The same rules as the full Java app (SubmissionService.java):
//   * only students enrolled in the course, and only for published assignments;
//   * after the deadline, only if the lecturer allows late work (then it is marked late);
//   * code must not be empty or larger than 64 KB;
//   * one submission at a time, and at least 10 seconds between submissions.

import { ApiError, route } from '../server/http.js';
import { adminClient, must, signedInUser } from '../server/supabase.js';
import { gradeAndSave } from '../server/grading.js';

const MAX_CODE_BYTES = 64 * 1024;
const COOLDOWN_SECONDS = 10;
/** A submission still "being graded" after this long was cut off (for example by a timeout). */
const STALE_AFTER_MS = 3 * 60 * 1000;

export default route('POST', async ({ req, body }) => {
  const startedAt = Date.now();
  const me = await signedInUser(req);
  const db = adminClient();

  const assignmentId = Number(body.assignmentId);
  const code = typeof body.code === 'string' ? body.code.replace(/\r\n/g, '\n') : '';
  if (!Number.isSafeInteger(assignmentId)) throw new ApiError(400, 'Which assignment? The request did not say.');
  if (!code.trim()) throw new ApiError(400, 'There is no code to submit yet.');
  if (Buffer.byteLength(code, 'utf8') > MAX_CODE_BYTES) throw new ApiError(400, 'Your code is larger than the 64 KB limit.');

  const assignment = must(await db.from('assignments').select('*, courses(lecturer_id)').eq('id', assignmentId).maybeSingle());
  if (!assignment) throw new ApiError(404, 'That assignment does not exist.');
  if (assignment.courses.lecturer_id === me.id) {
    throw new ApiError(403, 'Lecturers do not submit. To try your tests, use "Check with a model answer" on the edit page.');
  }
  const enrolled = must(await db.from('enrollments').select('course_id')
    .eq('course_id', assignment.course_id).eq('student_id', me.id).maybeSingle());
  if (!enrolled || !assignment.published) throw new ApiError(403, 'Only students in this course can submit.');

  const late = assignment.deadline !== null && startedAt > Date.parse(assignment.deadline);
  if (late && !assignment.allow_late) {
    throw new ApiError(403, 'The deadline for this assignment has passed, so new submissions are closed. '
      + 'You can still use "Run sample tests" to practise.');
  }

  const tests = must(await db.from('test_cases').select('*').eq('assignment_id', assignmentId).order('position'));
  if (tests.length === 0) throw new ApiError(400, 'This assignment has no tests yet. Please tell your lecturer.');

  // A submission that has been "grading" for minutes was interrupted; say so instead of waiting forever.
  const staleBefore = new Date(startedAt - STALE_AFTER_MS).toISOString();
  must(await db.from('submissions')
    .update({ status: 'SERVICE_ERROR', message: 'Grading was interrupted. Please submit again.', graded_at: new Date().toISOString() })
    .eq('student_id', me.id).eq('status', 'GRADING').lt('submitted_at', staleBefore));

  const last = must(await db.from('submissions').select('status, submitted_at')
    .eq('student_id', me.id).order('submitted_at', { ascending: false }).limit(1).maybeSingle());
  if (last?.status === 'GRADING') throw new ApiError(429, 'Your previous submission is still being graded. Please wait for it.');
  if (last) {
    const wait = Math.ceil(COOLDOWN_SECONDS - (startedAt - Date.parse(last.submitted_at)) / 1000);
    if (wait > 0) throw new ApiError(429, `Please wait ${wait} more second${wait === 1 ? '' : 's'} before submitting again.`);
  }

  const submission = must(await db.from('submissions').insert({
    assignment_id: assignmentId,
    student_id: me.id,
    code,
    status: 'GRADING',
    late,
    tests_total: tests.length,
    max_score: tests.reduce((sum, t) => sum + t.points, 0),
  }).select().single());

  return { submission: await gradeAndSave(db, submission, assignment, tests, startedAt) };
});
