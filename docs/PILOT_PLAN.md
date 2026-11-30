# Pilot plan: bringing CodeLab to your department

Good software gets adopted when it solves a problem people already feel, is easy to try, and
carries little risk. This plan is built around those three things.

## Who to talk to, in order

1. **The lecturer who teaches you Java.** They feel the problem every week (scripts to mark,
   copied answers), and they can say yes to a small trial on their own.
2. **The Head of Department**, with that lecturer's support and, ideally, results from the trial.
3. **The ICT unit**, when it is time to run it on a proper server.

Do not start at the top. "A lecturer in our department used it and it worked" is far more
convincing than any presentation.

## The pitch (in one paragraph)

> In our programming courses most code is written on paper and marked by hand, so students wait
> weeks for feedback and never find out why their code failed, and nobody can realistically check
> 200 scripts against each other for copying. CodeLab is a web app I built in Java. Students
> submit code in the browser and get feedback in seconds; lecturers write the tests once and get
> automatic marking, a gradebook they can export to the portal, and a report that flags copied
> code even when variables were renamed. It runs on our own server, costs nothing to license, and
> a lecturer can try it on a single assignment with no risk to grades.

## A 10-minute demonstration

Run the demo on your laptop and connect to a projector. On Windows:
`.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"`
(on macOS/Linux: `./mvnw spring-boot:run -Dspring-boot.run.profiles=demo`). Practise it twice beforehand.

1. **(1 min) The problem.** "Every week, this many scripts are marked by hand."
2. **(3 min) As a student** (`DEMO/24/CSC/010` / `student-demo`): open *Grade calculator*, write a
   slightly wrong answer (use `>` instead of `>=`), press **Run sample tests**, then **Submit**.
   Point at the feedback: the exact line and value that differ. Fix it and submit again.
3. **(3 min) As the lecturer** (`LECT001` / `lecturer-demo`): open the **Gradebook**, with score
   distribution, who has not submitted, late flags and **Download CSV**. Then open the
   **Similarity check** and **Compare** Bolaji with Adaeze: the copy had its variables renamed and
   its layout changed, and it is still found.
4. **(2 min) Creating an assignment**: show the form, sample versus hidden tests, and "check your
   tests with a model answer".
5. **(1 min) The ask**: one assignment, one class, not counted towards grades.

## The pilot in three phases

### Phase 1: one assignment, no risk (2 weeks)
- Run CodeLab on a lab computer or your laptop on the campus network (the built-in database is
  fine).
- The lecturer creates one practice assignment; students join with the code.
- **It does not count towards grades**, so nothing can go wrong for anyone.
- Collect: how many students submitted, how many attempts per student, a 3-question survey.

### Phase 2: one course, half a semester
- Move to a department machine (see [DEPLOYMENT.md](DEPLOYMENT.md), option 1 or 2).
- Use CodeLab for that course's lab exercises; marks are exported to CSV and entered in the
  portal as usual.
- Collect: hours of marking saved (ask the lecturer), the similarity cases found, student
  feedback.

### Phase 3: the department
- ICT hosts it on a server with PostgreSQL, HTTPS and container isolation
  ([SECURITY.md](SECURITY.md)).
- Lecturer accounts for every programming course.

## What the school needs to provide

| Phase | People | Machines |
| --- | --- | --- |
| 1 | one lecturer, one class | a laptop or lab PC |
| 2 | the same, plus 1 hour of a lab technician's time | one department PC or virtual machine |
| 3 | ICT for hosting and backups | a small server (4 cores, 8 GB RAM) |

## Questions you will be asked

**What does it cost?** Nothing to license. It is built on free, open-source tools (Java, Spring
Boot, PostgreSQL). The only cost is a machine to run it on.

**Where does student data go?** Nowhere outside the school. CodeLab runs on the school's own
machine and stores matric numbers, names, the code students submit and their scores. It does not
call any outside service.

**Is it safe to run students' code on our server?** Each program runs separately with strict
limits, and code that tries to touch files, the network or the system is refused before it runs.
For the department server, each program also runs in a locked-down container. The details are in
[SECURITY.md](SECURITY.md).

**What if it breaks the night before a deadline?** The lecturer can extend the deadline in
seconds (Edit → Deadline), and work that was waiting to be graded is picked up automatically when
CodeLab restarts. During the pilot, nothing counts towards grades anyway.

**Who will maintain it?** The code is documented and has automated tests, so other students can
work on it too. It could become a project for the department's computing club or a final-year
project, with a lecturer as supervisor.

**Does it replace the portal or our CBT system?** No. The portal stays the official record (CodeLab
exports grades for it), and CBT is for exams. CodeLab is for programming coursework and labs,
which neither of them handles.

**Will it accuse students unfairly?** It never accuses anyone. It shows the lecturer pairs of
submissions that share a lot of code, side by side, and states plainly that a high score is a
reason to look closer, not proof. The lecturer decides.

**Does it only work for Java?** For now, yes, because it matches what is taught first. Supporting
other languages is on the roadmap.

## How to measure success

- **Participation**: the share of the class who submitted at least once.
- **Learning**: the average number of attempts before a full score. Students who iterate are
  learning from the feedback.
- **Time**: the lecturer's estimate of marking hours saved per assignment.
- **Integrity**: the number of similarity cases the lecturer found worth following up.
- **Satisfaction**: a short survey for students and for the lecturer.

Write these up in one page after Phase 1. That page is what persuades the Head of Department.

## Roadmap ideas (after the pilot)

- More languages (Python and C are common in first-year courses).
- Course-wide grade export, and an API for direct integration with the portal.
- Students resetting their own password by email.
- Lecturer dashboards across assignments (which concepts the class struggles with).
- An offline/lab mode for exams in the computer lab.

---

*Built by [your name], [your level and department], [your university]. Questions and feedback
are welcome.*
