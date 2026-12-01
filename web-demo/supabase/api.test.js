// Checks the server functions in ../api against a real Supabase and the real online code runner.
// Same set-up as rls.test.js (run with `npm run test:db`); it also needs internet access.

import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import http from 'node:http';
import { createClient } from '@supabase/supabase-js';
import submit from '../api/submit.js';
import regrade from '../api/regrade.js';
import resetPassword from '../api/reset-password.js';

const url = process.env.SUPABASE_URL;
const publishableKey = process.env.SUPABASE_PUBLISHABLE_KEY;
const secretKey = process.env.SUPABASE_SECRET_KEY;
const configured = Boolean(url && publishableKey && secretKey);
const options = { skip: configured ? false : 'set SUPABASE_URL, SUPABASE_PUBLISHABLE_KEY and SUPABASE_SECRET_KEY' };

const run = `api${Date.now().toString(36)}`;
const service = configured ? createClient(url, secretKey, { auth: { persistSession: false } }) : null;
const people = {};
let server;
let base;

const SOLUTION = `import java.util.Scanner;
public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        System.out.println(in.nextInt() + in.nextInt());
    }
}`;

async function signUp(name, matric) {
  const client = createClient(url, publishableKey, { auth: { persistSession: false } });
  const { data, error } = await client.auth.signUp({
    email: `${name}-${run}@codelab.test`, password: 'a-long-test-password',
    options: { data: { full_name: name, matric_number: matric ?? '' } },
  });
  assert.ifError(error);
  return { client, id: data.user.id, token: data.session.access_token };
}

async function call(path, who, body) {
  const response = await fetch(`${base}${path}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...(who ? { Authorization: `Bearer ${who.token}` } : {}) },
    body: JSON.stringify(body),
  });
  return { status: response.status, body: await response.json() };
}

/** The cooldown is 10 seconds; tests that submit twice move the previous submission back in time. */
async function forgetCooldown(who) {
  const past = new Date(Date.now() - 60_000).toISOString();
  await service.from('submissions').update({ submitted_at: past }).eq('student_id', who.id);
}

before(async () => {
  if (!configured) return;
  process.env.SUPABASE_URL = url;
  process.env.SUPABASE_SECRET_KEY = secretKey;
  const routes = { '/api/submit': submit, '/api/regrade': regrade, '/api/reset-password': resetPassword };
  server = http.createServer((req, res) => routes[req.url](req, res));
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  base = `http://127.0.0.1:${server.address().port}`;

  people.lecturer = await signUp('lecturer');
  await service.from('profiles').update({ role: 'lecturer' }).eq('id', people.lecturer.id);
  people.student = await signUp('student', `A/${run}/1`);
  people.stranger = await signUp('stranger', `A/${run}/2`);

  const { data: course } = await people.lecturer.client.from('courses')
    .insert({ code: 'CSC 201', title: `API test ${run}` }).select().single();
  people.course = course;
  const save = (fields, tests) => people.lecturer.client.rpc('save_assignment',
    { p_course: course.id, p_assignment: null, p_fields: { time_limit_ms: 2000, comparison_mode: 'IGNORE_TRAILING_SPACES', ...fields }, p_tests: tests });
  const tests = [
    { name: 'Small numbers', input: '1 2', expected_output: '3', points: 2, hidden: false },
    { name: 'Secret', input: '40 2', expected_output: '42', points: 3, hidden: true },
  ];
  people.assignmentId = (await save({ title: 'Sum', published: true }, tests)).data;
  people.closedId = (await save({ title: 'Closed', published: true, deadline: '2020-01-01T00:00:00Z' }, tests)).data;
  people.lateOkId = (await save({ title: 'Late OK', published: true, deadline: '2020-01-01T00:00:00Z', allow_late: true }, tests)).data;
  await people.student.client.rpc('join_course', { p_join_code: course.join_code });
});

after(() => server?.close());

test('a correct submission scores full marks; the hidden test keeps its secrets', options, async () => {
  const { status, body } = await call('/api/submit', people.student, { assignmentId: people.assignmentId, code: SOLUTION });
  assert.equal(status, 200, JSON.stringify(body));
  const s = body.submission;
  assert.equal(s.status, 'COMPLETED', s.message);
  assert.equal(s.score, 5);
  assert.equal(s.max_score, 5);
  assert.equal(s.tests_passed, 2);
  const [sample, hidden] = s.results;
  assert.equal(sample.verdict, 'PASSED');
  assert.equal(sample.input, '1 2');
  assert.equal(hidden.verdict, 'PASSED');
  assert.deepEqual(Object.keys(hidden).sort(), ['hidden', 'name', 'points', 'timeMs', 'verdict']);
  assert.doesNotMatch(JSON.stringify(s.results), /40 2|42/);
});

test('submitting again within 10 seconds is refused', options, async () => {
  const { status, body } = await call('/api/submit', people.student, { assignmentId: people.assignmentId, code: SOLUTION });
  assert.equal(status, 429);
  assert.match(body.error, /Please wait \d+ more second/);
});

test('a wrong answer gets the hint for the sample test only', options, async () => {
  await forgetCooldown(people.student);
  const wrong = SOLUTION.replace('in.nextInt() + in.nextInt()', 'in.nextInt() * in.nextInt()');
  const { body } = await call('/api/submit', people.student, { assignmentId: people.assignmentId, code: wrong });
  const s = body.submission;
  assert.equal(s.score, 0);
  assert.equal(s.results[0].verdict, 'WRONG_ANSWER');
  assert.equal(s.results[0].hint, 'Line 1: expected "3" but your program printed "2".');
  assert.equal(s.results[1].verdict, 'WRONG_ANSWER');
  assert.equal(s.results[1].hint, undefined);
});

test('code that does not compile is reported with the line number', options, async () => {
  await forgetCooldown(people.student);
  const { body } = await call('/api/submit', people.student,
    { assignmentId: people.assignmentId, code: SOLUTION.replace('in.nextInt());', 'in.nextInt())') });
  assert.equal(body.submission.status, 'COMPILE_ERROR');
  assert.match(body.submission.message, /Line 5: error: ';' expected/);
});

test('deadlines: closed unless late work is allowed, and then marked late', options, async () => {
  await forgetCooldown(people.student);
  const closed = await call('/api/submit', people.student, { assignmentId: people.closedId, code: SOLUTION });
  assert.equal(closed.status, 403);
  assert.match(closed.body.error, /deadline/);
  const late = await call('/api/submit', people.student, { assignmentId: people.lateOkId, code: SOLUTION });
  assert.equal(late.status, 200);
  assert.equal(late.body.submission.late, true);
});

test('only enrolled students can submit, and only when signed in', options, async () => {
  const anonymous = await call('/api/submit', null, { assignmentId: people.assignmentId, code: SOLUTION });
  assert.equal(anonymous.status, 401);
  const forged = await call('/api/submit', { token: 'not-a-real-token' }, { assignmentId: people.assignmentId, code: SOLUTION });
  assert.equal(forged.status, 401);
  const stranger = await call('/api/submit', people.stranger, { assignmentId: people.assignmentId, code: SOLUTION });
  assert.equal(stranger.status, 403);
  const lecturer = await call('/api/submit', people.lecturer, { assignmentId: people.assignmentId, code: SOLUTION });
  assert.equal(lecturer.status, 403);
  const empty = await call('/api/submit', people.student, { assignmentId: people.assignmentId, code: '   ' });
  assert.equal(empty.status, 400);
});

test('the lecturer can re-grade after fixing a test; students cannot', options, async () => {
  const { data: [latest] } = await service.from('submissions').select('id, score')
    .eq('assignment_id', people.assignmentId).eq('status', 'COMPLETED').order('submitted_at').limit(1);
  const refused = await call('/api/regrade', people.student, { submissionId: latest.id });
  assert.equal(refused.status, 403);
  await service.from('test_cases').update({ expected_output: '999' }).eq('assignment_id', people.assignmentId).eq('name', 'Secret');
  const { status, body } = await call('/api/regrade', people.lecturer, { submissionId: latest.id });
  assert.equal(status, 200);
  assert.equal(body.submission.score, 2);
});

test('a lecturer can give their student a temporary password, but not a stranger', options, async () => {
  const refused = await call('/api/reset-password', people.lecturer, { userId: people.stranger.id });
  assert.equal(refused.status, 403);
  const byStudent = await call('/api/reset-password', people.student, { userId: people.stranger.id });
  assert.equal(byStudent.status, 403);
  const { status, body } = await call('/api/reset-password', people.lecturer, { userId: people.student.id });
  assert.equal(status, 200);
  assert.match(body.password, /^[a-z2-9]{4}-[a-z2-9]{4}-[a-z2-9]{4}$/);

  const client = createClient(url, publishableKey, { auth: { persistSession: false } });
  const signIn = await client.auth.signInWithPassword({ email: `student-${run}@codelab.test`, password: body.password });
  assert.ifError(signIn.error);
  const { data: profile } = await client.from('profiles').select('must_change_password').eq('id', people.student.id).single();
  assert.equal(profile.must_change_password, true);
  await client.rpc('password_changed');
  const { data: after } = await client.from('profiles').select('must_change_password').eq('id', people.student.id).single();
  assert.equal(after.must_change_password, false);
});
