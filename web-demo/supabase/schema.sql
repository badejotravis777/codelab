-- =================================================================================================
-- CodeLab online: the database, for Supabase (free plan).
--
-- HOW TO USE: Supabase dashboard → SQL Editor → New query → paste this whole file → Run.
-- Running it again is safe: it only creates what is missing and replaces the rules and functions
-- with their latest version. It never deletes data.
--
-- How the security works, in one paragraph:
--   The website talks to this database directly, with the "publishable" (anon) key, which is public.
--   So every rule about who may see or change what is enforced HERE, by Postgres, using
--   Row Level Security (RLS): each table has policies such as "a student sees only their own
--   submissions". Two things are never done by the website at all:
--     * creating submissions and scores, so nobody can give themselves 100%;
--     * reading hidden tests, so their answers stay secret.
--   Only the grading function on the server (api/submit.js, using the secret key) does those.
-- =================================================================================================


-- ---------------------------------------------------------------------------------------------
-- 1. Tables
-- ---------------------------------------------------------------------------------------------

-- One row per account. Supabase keeps the login details (email, password hash) in auth.users;
-- this table holds what CodeLab needs to know about the person.
create table if not exists public.profiles (
    id                   uuid primary key references auth.users (id) on delete cascade,
    email                text,
    full_name            text not null default '' check (char_length(full_name) <= 100),
    matric_number        text check (matric_number is null or char_length(matric_number) between 1 and 40),
    role                 text not null default 'student' check (role in ('student', 'lecturer', 'admin')),
    -- Ticked "I am a lecturer" when signing up: the administrator sees the request.
    requested_lecturer   boolean not null default false,
    must_change_password boolean not null default false,
    created_at           timestamptz not null default now()
);
-- Two accounts cannot claim the same matric number (compared without regard to case).
create unique index if not exists profiles_matric_number_key on public.profiles (upper(matric_number));

create table if not exists public.courses (
    id          bigint generated always as identity primary key,
    code        text not null check (char_length(code) between 1 and 20),
    title       text not null check (char_length(title) between 1 and 120),
    session     text not null default '' check (char_length(session) <= 20),
    join_code   text not null unique,
    lecturer_id uuid not null default auth.uid() references public.profiles (id),
    created_at  timestamptz not null default now()
);
create index if not exists courses_lecturer_idx on public.courses (lecturer_id);

create table if not exists public.enrollments (
    course_id  bigint not null references public.courses (id) on delete cascade,
    student_id uuid not null references public.profiles (id) on delete cascade,
    joined_at  timestamptz not null default now(),
    primary key (course_id, student_id)
);
create index if not exists enrollments_student_idx on public.enrollments (student_id);

create table if not exists public.assignments (
    id              bigint generated always as identity primary key,
    course_id       bigint not null references public.courses (id) on delete cascade,
    title           text not null check (char_length(title) between 1 and 120),
    instructions    text not null default '' check (char_length(instructions) <= 20000),
    starter_code    text not null default '' check (char_length(starter_code) <= 20000),
    deadline        timestamptz,
    allow_late      boolean not null default false,
    -- The free code runners stop a whole run after about 20 seconds, so limits stay short.
    time_limit_ms   integer not null default 2000 check (time_limit_ms between 500 and 5000),
    -- The same three ways of comparing output as the Java app (ComparisonMode.java).
    comparison_mode text not null default 'IGNORE_TRAILING_SPACES'
                    check (comparison_mode in ('IGNORE_TRAILING_SPACES', 'EXACT', 'IGNORE_ALL_SPACING')),
    published       boolean not null default false,
    created_at      timestamptz not null default now()
);
create index if not exists assignments_course_idx on public.assignments (course_id);

create table if not exists public.test_cases (
    id              bigint generated always as identity primary key,
    assignment_id   bigint not null references public.assignments (id) on delete cascade,
    position        integer not null default 0,
    name            text not null check (char_length(name) between 1 and 80),
    input           text not null default '' check (char_length(input) <= 20000),
    expected_output text not null default '' check (char_length(expected_output) <= 20000),
    points          integer not null default 1 check (points between 0 and 1000),
    hidden          boolean not null default false
);
create index if not exists test_cases_assignment_idx on public.test_cases (assignment_id, position);

-- Written only by the grading function. "results" holds one entry per test, already stripped of
-- anything secret (a hidden test's entry has no input, expected output or program output).
create table if not exists public.submissions (
    id            bigint generated always as identity primary key,
    assignment_id bigint not null references public.assignments (id) on delete cascade,
    student_id    uuid not null references public.profiles (id) on delete cascade,
    code          text not null,
    status        text not null default 'GRADING'
                  check (status in ('GRADING', 'COMPLETED', 'COMPILE_ERROR', 'SERVICE_ERROR')),
    score         integer not null default 0,
    max_score     integer not null default 0,
    tests_passed  integer not null default 0,
    tests_total   integer not null default 0,
    message       text not null default '',
    results       jsonb not null default '[]'::jsonb,
    late          boolean not null default false,
    runner        text,
    submitted_at  timestamptz not null default now(),
    graded_at     timestamptz
);
create index if not exists submissions_assignment_idx on public.submissions (assignment_id, student_id, submitted_at desc);
create index if not exists submissions_student_idx on public.submissions (student_id, submitted_at desc);


-- ---------------------------------------------------------------------------------------------
-- 2. Helper functions used by the rules
--
-- They are "security definer": they run with the database owner's rights, so a rule can look
-- at other tables without those tables' own rules getting in the way (which would otherwise
-- loop forever). Each one only answers yes/no questions about the signed-in user.
-- ---------------------------------------------------------------------------------------------

create or replace function public.my_role() returns text
    language sql stable security definer set search_path = '' as $$
    select role from public.profiles where id = (select auth.uid())
$$;

create or replace function public.is_admin() returns boolean
    language sql stable security definer set search_path = '' as $$
    select coalesce((select role = 'admin' from public.profiles where id = (select auth.uid())), false)
$$;

create or replace function public.teaches(p_course bigint) returns boolean
    language sql stable security definer set search_path = '' as $$
    select exists (select 1 from public.courses where id = p_course and lecturer_id = (select auth.uid()))
$$;

create or replace function public.enrolled_in(p_course bigint) returns boolean
    language sql stable security definer set search_path = '' as $$
    select exists (select 1 from public.enrollments where course_id = p_course and student_id = (select auth.uid()))
$$;

create or replace function public.manages_assignment(p_assignment bigint) returns boolean
    language sql stable security definer set search_path = '' as $$
    select exists (select 1 from public.assignments a join public.courses c on c.id = a.course_id
                   where a.id = p_assignment and c.lecturer_id = (select auth.uid()))
$$;

-- A student may open an assignment once it is published in a course they joined.
create or replace function public.can_attempt(p_assignment bigint) returns boolean
    language sql stable security definer set search_path = '' as $$
    select exists (select 1 from public.assignments a join public.enrollments e on e.course_id = a.course_id
                   where a.id = p_assignment and a.published and e.student_id = (select auth.uid()))
$$;

-- Lecturers see the students in their courses; students see the lecturers of their courses.
create or replace function public.can_see_profile(p_profile uuid) returns boolean
    language sql stable security definer set search_path = '' as $$
    select p_profile = (select auth.uid())
        or exists (select 1 from public.enrollments e join public.courses c on c.id = e.course_id
                   where c.lecturer_id = (select auth.uid()) and e.student_id = p_profile)
        or exists (select 1 from public.enrollments e join public.courses c on c.id = e.course_id
                   where e.student_id = (select auth.uid()) and c.lecturer_id = p_profile)
$$;

-- Six characters that are easy to read aloud and type: no 0/O or 1/I.
create or replace function public.new_join_code() returns text
    language plpgsql volatile set search_path = '' as $$
declare
    alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
    random_bytes bytea := uuid_send(gen_random_uuid()); -- bytes 0-5 of a v4 UUID are fully random
    code text := '';
begin
    for i in 0..5 loop
        code := code || substr(alphabet, get_byte(random_bytes, i) % 32 + 1, 1);
    end loop;
    return code;
end
$$;

alter table public.courses alter column join_code set default public.new_join_code();


-- ---------------------------------------------------------------------------------------------
-- 3. New accounts
--
-- When someone signs up, Supabase adds a row to auth.users; this trigger adds their profile.
-- The very first account becomes the administrator, so whoever sets CodeLab up should sign up
-- first. Everyone after that starts as a student; the administrator makes lecturers.
-- ---------------------------------------------------------------------------------------------

create or replace function public.handle_new_user() returns trigger
    language plpgsql security definer set search_path = '' as $$
declare
    first_account boolean;
begin
    perform pg_advisory_xact_lock(20141); -- two sign-ups at the same moment cannot both be "first"
    select not exists (select 1 from public.profiles where role = 'admin') into first_account;
    insert into public.profiles (id, email, full_name, matric_number, role, requested_lecturer)
    values (new.id,
            new.email,
            left(coalesce(btrim(new.raw_user_meta_data ->> 'full_name'), ''), 100),
            nullif(upper(btrim(coalesce(new.raw_user_meta_data ->> 'matric_number', ''))), ''),
            case when first_account then 'admin' else 'student' end,
            not first_account and coalesce(new.raw_user_meta_data ->> 'requested_role', '') = 'lecturer');
    return new;
end
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
    after insert on auth.users
    for each row execute function public.handle_new_user();


-- ---------------------------------------------------------------------------------------------
-- 4. Row Level Security: the rules
-- ---------------------------------------------------------------------------------------------

alter table public.profiles    enable row level security;
alter table public.courses     enable row level security;
alter table public.enrollments enable row level security;
alter table public.assignments enable row level security;
alter table public.test_cases  enable row level security;
alter table public.submissions enable row level security;

-- profiles: see yourself, your students or your lecturers (admins see everyone);
-- change only your own name and matric number (the role column cannot be changed this way).
drop policy if exists "profiles: read" on public.profiles;
create policy "profiles: read" on public.profiles for select to authenticated
    using (public.can_see_profile(id) or public.is_admin());
drop policy if exists "profiles: edit own" on public.profiles;
create policy "profiles: edit own" on public.profiles for update to authenticated
    using (id = (select auth.uid())) with check (id = (select auth.uid()));

-- courses: lecturers (and admins) create courses and manage their own; students see the
-- courses they joined. Joining goes through join_course() below.
drop policy if exists "courses: read" on public.courses;
create policy "courses: read" on public.courses for select to authenticated
    using (lecturer_id = (select auth.uid()) or public.enrolled_in(id) or public.is_admin());
drop policy if exists "courses: create" on public.courses;
create policy "courses: create" on public.courses for insert to authenticated
    with check (lecturer_id = (select auth.uid()) and public.my_role() in ('lecturer', 'admin'));
drop policy if exists "courses: edit own" on public.courses;
create policy "courses: edit own" on public.courses for update to authenticated
    using (lecturer_id = (select auth.uid())) with check (lecturer_id = (select auth.uid()));
drop policy if exists "courses: delete own" on public.courses;
create policy "courses: delete own" on public.courses for delete to authenticated
    using (lecturer_id = (select auth.uid()));

-- enrollments: students see their own; lecturers see and can remove the students of their courses.
drop policy if exists "enrollments: read" on public.enrollments;
create policy "enrollments: read" on public.enrollments for select to authenticated
    using (student_id = (select auth.uid()) or public.teaches(course_id) or public.is_admin());
drop policy if exists "enrollments: remove" on public.enrollments;
create policy "enrollments: remove" on public.enrollments for delete to authenticated
    using (public.teaches(course_id));

-- assignments: the course's lecturer does everything; students see published ones.
drop policy if exists "assignments: read" on public.assignments;
create policy "assignments: read" on public.assignments for select to authenticated
    using (public.teaches(course_id) or (published and public.enrolled_in(course_id)) or public.is_admin());
drop policy if exists "assignments: create" on public.assignments;
create policy "assignments: create" on public.assignments for insert to authenticated
    with check (public.teaches(course_id));
drop policy if exists "assignments: edit" on public.assignments;
create policy "assignments: edit" on public.assignments for update to authenticated
    using (public.teaches(course_id)) with check (public.teaches(course_id));
drop policy if exists "assignments: delete" on public.assignments;
create policy "assignments: delete" on public.assignments for delete to authenticated
    using (public.teaches(course_id));

-- test_cases: students see ONLY the sample (not hidden) tests of assignments they can attempt.
drop policy if exists "test_cases: read" on public.test_cases;
create policy "test_cases: read" on public.test_cases for select to authenticated
    using (public.manages_assignment(assignment_id)
           or (not hidden and public.can_attempt(assignment_id))
           or public.is_admin());
drop policy if exists "test_cases: create" on public.test_cases;
create policy "test_cases: create" on public.test_cases for insert to authenticated
    with check (public.manages_assignment(assignment_id));
drop policy if exists "test_cases: edit" on public.test_cases;
create policy "test_cases: edit" on public.test_cases for update to authenticated
    using (public.manages_assignment(assignment_id)) with check (public.manages_assignment(assignment_id));
drop policy if exists "test_cases: delete" on public.test_cases;
create policy "test_cases: delete" on public.test_cases for delete to authenticated
    using (public.manages_assignment(assignment_id));

-- submissions: read-only for everyone on the website. Students see their own, lecturers their
-- courses'. There is deliberately no insert or update rule: only the grading function writes here.
drop policy if exists "submissions: read" on public.submissions;
create policy "submissions: read" on public.submissions for select to authenticated
    using (student_id = (select auth.uid()) or public.manages_assignment(assignment_id) or public.is_admin());


-- ---------------------------------------------------------------------------------------------
-- 5. Table permissions
--
-- RLS decides WHICH ROWS someone may touch; these grants decide WHICH COLUMNS and actions.
-- For example a student may update their profile row, but only the name and matric number,
-- never the role. Visitors who are not signed in (anon) get nothing.
-- ---------------------------------------------------------------------------------------------

revoke all on public.profiles, public.courses, public.enrollments, public.assignments,
              public.test_cases, public.submissions from anon, authenticated;

grant select on public.profiles, public.courses, public.enrollments, public.assignments,
                public.test_cases, public.submissions to authenticated;
grant update (full_name, matric_number) on public.profiles to authenticated;
grant insert (code, title, session) on public.courses to authenticated;
grant update (code, title, session) on public.courses to authenticated;
grant delete on public.courses to authenticated;
grant delete on public.enrollments to authenticated;
grant insert (course_id, title, instructions, starter_code, deadline, allow_late, time_limit_ms, comparison_mode, published)
    on public.assignments to authenticated;
grant update (title, instructions, starter_code, deadline, allow_late, time_limit_ms, comparison_mode, published)
    on public.assignments to authenticated;
grant delete on public.assignments to authenticated;
grant insert (assignment_id, position, name, input, expected_output, points, hidden) on public.test_cases to authenticated;
grant update (position, name, input, expected_output, points, hidden) on public.test_cases to authenticated;
grant delete on public.test_cases to authenticated;

-- The grading function uses the secret key (the service_role), which bypasses RLS.
grant all on public.profiles, public.courses, public.enrollments, public.assignments,
             public.test_cases, public.submissions to service_role;


-- ---------------------------------------------------------------------------------------------
-- 6. Functions the website calls
-- ---------------------------------------------------------------------------------------------

-- Join a course with the code the lecturer shared. Returns the course id.
create or replace function public.join_course(p_join_code text) returns bigint
    language plpgsql security definer set search_path = '' as $$
declare
    found_course public.courses;
begin
    if (select auth.uid()) is null then
        raise exception 'Please sign in first.';
    end if;
    select * into found_course from public.courses
     where join_code = upper(regexp_replace(coalesce(p_join_code, ''), '\s', '', 'g'));
    if found_course.id is null then
        raise exception 'No course has that join code. Check it with your lecturer.' using errcode = 'P0002';
    end if;
    if found_course.lecturer_id = (select auth.uid()) then
        raise exception 'You teach this course, so you cannot join it as a student.';
    end if;
    insert into public.enrollments (course_id, student_id) values (found_course.id, (select auth.uid()))
        on conflict do nothing;
    return found_course.id;
end
$$;

-- For each assignment in a course: how many tests it has and the total marks, hidden tests
-- included (students cannot count those themselves, but may know how many there are).
create or replace function public.assignment_totals(p_course bigint)
    returns table (assignment_id bigint, tests_total integer, max_score integer)
    language sql stable security definer set search_path = '' as $$
    select a.id, count(t.id)::integer, coalesce(sum(t.points), 0)::integer
      from public.assignments a
      left join public.test_cases t on t.assignment_id = a.id
     where a.course_id = p_course
       and (public.teaches(p_course) or public.is_admin() or (a.published and public.enrolled_in(p_course)))
     group by a.id
$$;

-- Saves an assignment and its tests in one step (all or nothing). Runs with the caller's own
-- rights ("security invoker"), so the RLS rules above still decide whether they may do it.
create or replace function public.save_assignment(p_course bigint, p_assignment bigint, p_fields jsonb, p_tests jsonb)
    returns bigint
    language plpgsql security invoker set search_path = '' as $$
declare
    saved_id bigint;
    test jsonb;
    position_counter integer := 0;
begin
    if not public.teaches(p_course) then
        raise exception 'Only the lecturer of this course can change its assignments.';
    end if;
    if jsonb_array_length(coalesce(p_tests, '[]'::jsonb)) > 50 then
        raise exception 'An assignment can have at most 50 tests.';
    end if;
    if p_assignment is null then
        insert into public.assignments (course_id, title, instructions, starter_code, deadline, allow_late,
                                        time_limit_ms, comparison_mode, published)
        values (p_course,
                btrim(p_fields ->> 'title'),
                coalesce(p_fields ->> 'instructions', ''),
                coalesce(p_fields ->> 'starter_code', ''),
                nullif(p_fields ->> 'deadline', '')::timestamptz,
                coalesce((p_fields ->> 'allow_late')::boolean, false),
                coalesce((p_fields ->> 'time_limit_ms')::integer, 2000),
                coalesce(p_fields ->> 'comparison_mode', 'IGNORE_TRAILING_SPACES'),
                coalesce((p_fields ->> 'published')::boolean, false))
        returning id into saved_id;
    else
        update public.assignments
           set title           = btrim(p_fields ->> 'title'),
               instructions    = coalesce(p_fields ->> 'instructions', ''),
               starter_code    = coalesce(p_fields ->> 'starter_code', ''),
               deadline        = nullif(p_fields ->> 'deadline', '')::timestamptz,
               allow_late      = coalesce((p_fields ->> 'allow_late')::boolean, false),
               time_limit_ms   = coalesce((p_fields ->> 'time_limit_ms')::integer, 2000),
               comparison_mode = coalesce(p_fields ->> 'comparison_mode', 'IGNORE_TRAILING_SPACES'),
               published       = coalesce((p_fields ->> 'published')::boolean, false)
         where id = p_assignment and course_id = p_course
        returning id into saved_id;
        if saved_id is null then
            raise exception 'That assignment does not exist.';
        end if;
        delete from public.test_cases where assignment_id = saved_id;
    end if;

    for test in select * from jsonb_array_elements(coalesce(p_tests, '[]'::jsonb)) loop
        position_counter := position_counter + 1;
        insert into public.test_cases (assignment_id, position, name, input, expected_output, points, hidden)
        values (saved_id,
                position_counter,
                coalesce(nullif(btrim(test ->> 'name'), ''), 'Test ' || position_counter),
                coalesce(test ->> 'input', ''),
                coalesce(test ->> 'expected_output', ''),
                coalesce((test ->> 'points')::integer, 1),
                coalesce((test ->> 'hidden')::boolean, false));
    end loop;
    return saved_id;
end
$$;

-- Lets the sign-up page say "that matric number is already registered" before trying.
create or replace function public.matric_number_taken(p_matric_number text) returns boolean
    language sql stable security definer set search_path = '' as $$
    select exists (select 1 from public.profiles where upper(matric_number) = upper(btrim(p_matric_number)))
$$;

-- Administrators make lecturers (and other administrators).
create or replace function public.set_role(p_user uuid, p_role text) returns void
    language plpgsql security definer set search_path = '' as $$
begin
    if not public.is_admin() then
        raise exception 'Only an administrator can change roles.';
    end if;
    if p_role not in ('student', 'lecturer', 'admin') then
        raise exception 'Unknown role: %', p_role;
    end if;
    if p_user = (select auth.uid()) and p_role <> 'admin' then
        raise exception 'You cannot remove your own administrator role.';
    end if;
    update public.profiles set role = p_role, requested_lecturer = false where id = p_user;
end
$$;

-- Administrators can correct a name or matric number.
create or replace function public.admin_update_profile(p_user uuid, p_full_name text, p_matric_number text) returns void
    language plpgsql security definer set search_path = '' as $$
begin
    if not public.is_admin() then
        raise exception 'Only an administrator can edit other people''s details.';
    end if;
    update public.profiles
       set full_name = left(btrim(coalesce(p_full_name, '')), 100),
           matric_number = nullif(upper(btrim(coalesce(p_matric_number, ''))), '')
     where id = p_user;
end
$$;

-- Called after someone with a temporary password has chosen a new one.
create or replace function public.password_changed() returns void
    language sql security definer set search_path = '' as $$
    update public.profiles set must_change_password = false where id = (select auth.uid())
$$;

-- Lecturers can give a course a new join code (for example if it was shared too widely).
create or replace function public.new_course_join_code(p_course bigint) returns text
    language plpgsql security definer set search_path = '' as $$
declare
    code text;
begin
    if not public.teaches(p_course) then
        raise exception 'Only the lecturer of this course can change its join code.';
    end if;
    update public.courses set join_code = public.new_join_code() where id = p_course returning join_code into code;
    return code;
end
$$;


-- Who may call which function. Postgres lets everyone call functions by default, so start from
-- nothing and allow only what the website needs.
revoke all on function public.my_role(), public.is_admin(), public.teaches(bigint), public.enrolled_in(bigint),
    public.manages_assignment(bigint), public.can_attempt(bigint), public.can_see_profile(uuid),
    public.new_join_code(), public.handle_new_user(), public.join_course(text), public.assignment_totals(bigint),
    public.save_assignment(bigint, bigint, jsonb, jsonb), public.matric_number_taken(text),
    public.set_role(uuid, text), public.admin_update_profile(uuid, text, text), public.password_changed(),
    public.new_course_join_code(bigint)
    from public, anon, authenticated;

grant execute on function public.my_role(), public.is_admin(), public.teaches(bigint), public.enrolled_in(bigint),
    public.manages_assignment(bigint), public.can_attempt(bigint), public.can_see_profile(uuid),
    public.new_join_code(), public.join_course(text), public.assignment_totals(bigint),
    public.save_assignment(bigint, bigint, jsonb, jsonb), public.set_role(uuid, text),
    public.admin_update_profile(uuid, text, text), public.password_changed(), public.new_course_join_code(bigint)
    to authenticated;
grant execute on function public.matric_number_taken(text) to anon, authenticated;
grant execute on all functions in schema public to service_role;
