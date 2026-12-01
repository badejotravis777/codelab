// POST /api/regrade   { submissionId }   →   { submission }
//
// The lecturer re-grades one submission with the assignment's CURRENT tests, for example after
// fixing a wrong expected output. The gradebook's "Re-grade everyone" button calls this once per
// student, one after the other, so each call stays well inside the server's time limit.

import { ApiError, route } from '../server/http.js';
import { adminClient, must, signedInUser } from '../server/supabase.js';
import { gradeAndSave } from '../server/grading.js';

export default route('POST', async ({ req, body }) => {
  const startedAt = Date.now();
  const me = await signedInUser(req);
  const db = adminClient();

  const submissionId = Number(body.submissionId);
  if (!Number.isSafeInteger(submissionId)) throw new ApiError(400, 'Which submission? The request did not say.');
  const submission = must(await db.from('submissions').select('*').eq('id', submissionId).maybeSingle());
  if (!submission) throw new ApiError(404, 'That submission does not exist.');
  const assignment = must(await db.from('assignments').select('*, courses(lecturer_id)').eq('id', submission.assignment_id).single());
  if (assignment.courses.lecturer_id !== me.id) throw new ApiError(403, 'Only the lecturer of this course can re-grade.');

  const tests = must(await db.from('test_cases').select('*').eq('assignment_id', assignment.id).order('position'));
  if (tests.length === 0) throw new ApiError(400, 'This assignment has no tests.');
  return { submission: await gradeAndSave(db, submission, assignment, tests, startedAt) };
});
