// Checks the database rules in schema.sql against a real Supabase, with real accounts.
//
// Needs a Supabase with schema.sql applied, for example a local one (`npx supabase start`):
//   SUPABASE_URL=http://127.0.0.1:54321 SUPABASE_PUBLISHABLE_KEY=... SUPABASE_SECRET_KEY=... npm run test:db
// Every run signs up new accounts with unique emails, so it can run again and again.
// Do not point it at the school's real project: it leaves test accounts and courses behind.

import { test, before } from 'node:test';
import assert from 'node:assert/strict';
import { createClient } from '@supabase/supabase-js';

const url = process.env.SUPABASE_URL;
const publishableKey = process.env.SUPABASE_PUBLISHABLE_KEY;
const secretKey = process.env.SUPABASE_SECRET_KEY;
const configured = Boolean(url && publishableKey && secretKey);
const options = { skip: configured ? false : 'set SUPABASE_URL, SUPABASE_PUBLISHABLE_KEY and SUPABASE_SECRET_KEY' };

const run = Date.now().toString(36);
const service = configured ? createClient(url, secretKey, { auth: { persistSession: false } }) : null;
const people = {};

async function signUp(name, matric) {
  const client = createClient(url, publishableKey, { auth: { persistSession: false } });
  const { data, error } = await client.auth.signUp({
    email: `${name}-${run}@codelab.test`,
    password: 'a-long-test-password',
    options: { data: { full_name: `${name} ${run}`, matric_number: matric ?? '' } },
  });
  assert.ifError(error);
  assert.ok(data.session, 'sign-up should sign the person in (turn off "Confirm email")');
  return { client, id: data.user.id };
}

before(async () => {
  if (!configured) return;
  const { count } = await service.from('profiles').select('*', { count: 'exact', head: true }).eq('role', 'admin');
  people.admin = await signUp('admin');
  people.adminWasFirst = count === 0;
  if (!people.adminWasFirst) {
    await service.from('profiles').update({ role: 'admin' }).eq('id', people.admin.id);
  }
  people.lecturer = await signUp('lecturer');
  people.otherLecturer = await signUp('other-lecturer');
  people.student = await signUp('student', `T/${run}/001`);
  people.outsider = await signUp('outsider', `T/${run}/002`);
});

test('the first account becomes the administrator; later ones are students', options, async () => {
  const { data } = await service.from('profiles').select('role').in('id', [people.admin.id, people.student.id]);
  if (people.adminWasFirst) assert.deepEqual(data.map((p) => p.role).sort(), ['admin', 'student']);
  const { data: me } = await people.student.client.from('profiles').select('*').eq('id', people.student.id).single();
  assert.equal(me.role, 'student');
  assert.equal(me.matric_number, `T/${run}/001`.toUpperCase());
});

test('a matric number can only be registered once', options, async () => {
  const { data: taken } = await people.outsider.client.rpc('matric_number_taken', { p_matric_number: `t/${run}/001` });
  assert.equal(taken, true);
  const client = createClient(url, publishableKey, { auth: { persistSession: false } });
  const { error } = await client.auth.signUp({
    email: `copycat-${run}@codelab.test`, password: 'a-long-test-password',
    options: { data: { full_name: 'Copycat', matric_number: `T/${run}/001` } },
  });
  assert.ok(error, 'a second account with the same matric number must be refused');
});

test('people cannot change their own role, only their name', options, async () => {
  const { client, id } = people.student;
  const role = await client.from('profiles').update({ role: 'admin' }).eq('id', id);
  assert.ok(role.error, 'changing the role column must be refused');
  const name = await client.from('profiles').update({ full_name: 'New Name' }).eq('id', id).select().single();
  assert.ifError(name.error);
  assert.equal(name.data.full_name, 'New Name');
  const rpc = await client.rpc('set_role', { p_user: id, p_role: 'admin' });
  assert.match(rpc.error?.message ?? '', /Only an administrator/);
});

test('only the administrator makes lecturers', options, async () => {
  for (const who of ['lecturer', 'otherLecturer']) {
    const { error } = await people.admin.client.rpc('set_role', { p_user: people[who].id, p_role: 'lecturer' });
    assert.ifError(error);
  }
  const { error } = await people.admin.client.rpc('set_role', { p_user: people.admin.id, p_role: 'student' });
  assert.match(error?.message ?? '', /cannot remove your own/);
});

test('students cannot create courses; lecturers can, and get a join code', options, async () => {
  const refused = await people.student.client.from('courses').insert({ code: 'X 1', title: 'Nope' });
  assert.ok(refused.error);
  const { data, error } = await people.lecturer.client.from('courses')
    .insert({ code: 'CSC 201', title: `Test course ${run}`, session: '2026/2027' }).select().single();
  assert.ifError(error);
  assert.match(data.join_code, /^[A-HJ-NP-Z2-9]{6}$/);
  assert.equal(data.lecturer_id, people.lecturer.id);
  people.course = data;
  const sneaky = await people.lecturer.client.from('courses').update({ join_code: 'AAAAAA' }).eq('id', data.id);
  assert.ok(sneaky.error, 'the join code can only change through new_course_join_code');
});

test('assignments are saved with their tests in one step, by the course lecturer only', options, async () => {
  const fields = { title: 'Sum', instructions: 'Add two numbers.', starter_code: 'class Main {}', time_limit_ms: 2000,
    comparison_mode: 'IGNORE_TRAILING_SPACES', published: false };
  const tests = [
    { name: 'Sample', input: '1 2', expected_output: '3', points: 2, hidden: false },
    { name: 'Secret', input: '40 2', expected_output: '42', points: 3, hidden: true },
  ];
  const stranger = await people.otherLecturer.client.rpc('save_assignment',
    { p_course: people.course.id, p_assignment: null, p_fields: fields, p_tests: tests });
  assert.match(stranger.error?.message ?? '', /Only the lecturer/);
  const { data: id, error } = await people.lecturer.client.rpc('save_assignment',
    { p_course: people.course.id, p_assignment: null, p_fields: fields, p_tests: tests });
  assert.ifError(error);
  people.assignmentId = id;
  const { data: saved } = await people.lecturer.client.from('test_cases').select('*').eq('assignment_id', id).order('position');
  assert.deepEqual(saved.map((t) => [t.position, t.name, t.hidden]), [[1, 'Sample', false], [2, 'Secret', true]]);
});

test('students join with the code and then see only published assignments and sample tests', options, async () => {
  const { client } = people.student;
  const wrong = await client.rpc('join_course', { p_join_code: 'ZZZZZZ' });
  assert.match(wrong.error?.message ?? '', /No course has that join code/);
  const joined = await client.rpc('join_course', { p_join_code: ` ${people.course.join_code.toLowerCase()} ` });
  assert.equal(joined.data, people.course.id);

  let assignments = await client.from('assignments').select('id').eq('course_id', people.course.id);
  assert.equal(assignments.data.length, 0, 'an unpublished assignment is invisible to students');

  await people.lecturer.client.from('assignments').update({ published: true }).eq('id', people.assignmentId);
  assignments = await client.from('assignments').select('id').eq('course_id', people.course.id);
  assert.equal(assignments.data.length, 1);

  const { data: tests } = await client.from('test_cases').select('name, expected_output').eq('assignment_id', people.assignmentId);
  assert.deepEqual(tests.map((t) => t.name), ['Sample'], 'hidden tests must never reach a student');
  const { data: totals } = await client.rpc('assignment_totals', { p_course: people.course.id });
  assert.deepEqual(totals, [{ assignment_id: people.assignmentId, tests_total: 2, max_score: 5 }]);
});

test('people outside a course see nothing of it', options, async () => {
  const { client } = people.outsider;
  const courses = await client.from('courses').select('id').eq('id', people.course.id);
  assert.equal(courses.data.length, 0);
  const assignments = await client.from('assignments').select('id').eq('id', people.assignmentId);
  assert.equal(assignments.data.length, 0);
  const tests = await client.from('test_cases').select('id').eq('assignment_id', people.assignmentId);
  assert.equal(tests.data.length, 0);
  const otherLecturer = await people.otherLecturer.client.from('test_cases').select('id').eq('assignment_id', people.assignmentId);
  assert.equal(otherLecturer.data.length, 0);
  const anon = createClient(url, publishableKey, { auth: { persistSession: false } });
  const anonCourses = await anon.from('courses').select('id');
  assert.ok(anonCourses.error || anonCourses.data.length === 0, 'visitors who are not signed in see nothing');
});

test('nobody can write a submission or a score from the website', options, async () => {
  const forged = { assignment_id: people.assignmentId, student_id: people.student.id, code: 'x', status: 'COMPLETED', score: 5 };
  const insert = await people.student.client.from('submissions').insert(forged);
  assert.ok(insert.error, 'a student must not be able to insert a submission');
  const lecturerInsert = await people.lecturer.client.from('submissions').insert(forged);
  assert.ok(lecturerInsert.error, 'nor a lecturer');

  const { data: real, error } = await service.from('submissions')
    .insert({ ...forged, score: 2, max_score: 5 }).select().single();
  assert.ifError(error);
  const update = await people.student.client.from('submissions').update({ score: 5 }).eq('id', real.id).select();
  assert.ok(update.error || update.data.length === 0, 'a student must not be able to change a score');

  const own = await people.student.client.from('submissions').select('score').eq('id', real.id);
  assert.deepEqual(own.data, [{ score: 2 }]);
  const lecturer = await people.lecturer.client.from('submissions').select('score').eq('id', real.id);
  assert.equal(lecturer.data.length, 1);
  const outsider = await people.outsider.client.from('submissions').select('score').eq('id', real.id);
  assert.equal(outsider.data.length, 0);
});

test('lecturers see their students; students see their lecturer; nobody else is visible', options, async () => {
  const lecturerView = await people.lecturer.client.from('profiles').select('id').in('id', [people.student.id, people.outsider.id]);
  assert.deepEqual(lecturerView.data.map((p) => p.id), [people.student.id]);
  const studentView = await people.student.client.from('profiles').select('id')
    .in('id', [people.lecturer.id, people.otherLecturer.id, people.outsider.id]);
  assert.deepEqual(studentView.data.map((p) => p.id), [people.lecturer.id]);
  const adminView = await people.admin.client.from('profiles').select('id').in('id', [people.outsider.id]);
  assert.equal(adminView.data.length, 1);
});

test('lecturers can renew a join code; students cannot edit tests', options, async () => {
  const { data: code, error } = await people.lecturer.client.rpc('new_course_join_code', { p_course: people.course.id });
  assert.ifError(error);
  assert.notEqual(code, people.course.join_code);
  const edit = await people.student.client.from('test_cases').update({ expected_output: 'anything' })
    .eq('assignment_id', people.assignmentId).select();
  assert.ok(edit.error || edit.data.length === 0);
  const del = await people.student.client.from('assignments').delete().eq('id', people.assignmentId).select();
  assert.ok(del.error || del.data.length === 0);
});
