# Putting CodeLab online for free (Supabase + Vercel)

This guide turns the Vercel website into the **real CodeLab**: people create accounts, lecturers
create courses and assignments, students submit, and grades are saved. It takes about
**15 minutes** and costs nothing. You need:

- the Vercel project that already hosts the website (root directory `web-demo`);
- a free [Supabase](https://supabase.com) account. The free plan allows two active projects; if you
  already have two (for example Stratos and another one), pause or delete one first.

You will copy three values from Supabase into Vercel. Two of them are public. **One is secret**,
and it is marked 🔒 below. Never paste it into a chat, WhatsApp, an email or a file in the repository.

---

## Part A: Supabase (about 7 minutes)

### 1. Create the project

1. Open <https://supabase.com/dashboard> and click **New project**.
2. Name: `codelab`. Database password: click **Generate a password** and save it somewhere safe
   (CodeLab does not need it, but you will if you ever manage the database directly).
3. Region: choose the one closest to your students (for Nigeria, a European region such as London
   or Frankfurt is usually closest).
4. Click **Create new project** and wait a minute or two until it is ready.

### 2. Create the tables and the security rules

1. In the left menu, open **SQL Editor** and click **New query**.
2. Open [`supabase/schema.sql`](supabase/schema.sql) on GitHub, click the **Copy raw file** button,
   and paste everything into the query box.
3. Click **Run**. You should see *"Success. No rows returned"*.

Running it again later is safe: it never deletes data. When CodeLab is updated and `schema.sql`
changes, run the new version the same way.

### 3. Let people sign up without an email confirmation

Supabase's free plan can only send a few emails per hour, which is not enough for a class signing up
at once. So CodeLab does not use confirmation emails; lecturers reset forgotten passwords instead.

1. Open **Authentication** → **Sign In / Providers** (on older dashboards: **Providers**) → **Email**.
2. Turn **off** "Confirm email", and click **Save**.

### 4. Copy the three values

Open **Project Settings** (the gear icon) → **API Keys**. (Supabase sometimes moves things around: the
**Connect** button at the top of the dashboard shows the same values.)

| What | Where | Looks like |
| --- | --- | --- |
| Project URL | Project Settings → **Data API** (or the **Connect** button) | `https://abcdefgh.supabase.co` |
| Publishable key | API Keys → **Publishable key** (older projects: **anon public**) | `sb_publishable_...` (or a long `eyJ...`) |
| 🔒 Secret key | API Keys → **Secret keys** → **Add new secret key** if there is none, then reveal and copy it (older projects: **service_role**) | `sb_secret_...` (or a long `eyJ...`) |

---

## Part B: Vercel (about 3 minutes)

### 5. Add the values as environment variables

1. Open your CodeLab project on <https://vercel.com> → **Settings** → **Environment Variables**.
2. Add these three, one at a time (for each: tick **Production** and **Preview**):

   | Name (copy exactly) | Value |
   | --- | --- |
   | `VITE_SUPABASE_URL` | the Project URL |
   | `VITE_SUPABASE_PUBLISHABLE_KEY` | the publishable key |
   | `SUPABASE_SECRET_KEY` | 🔒 the secret key; also tick **Sensitive** |

   The `VITE_` at the start means "put this into the website". That is right for the first two, which
   are public, and exactly why the secret key's name must **not** start with `VITE_`: it is only
   given to the grading functions on Vercel's servers.

### 6. Redeploy

The website reads the `VITE_` values when it is built, so build it again: open **Deployments**,
click the **⋯** next to the latest one, and choose **Redeploy**. After about a minute, open your
site. You should now see **"Sign in to CodeLab"** instead of the demo.

---

## Part C: First use (about 5 minutes)

### 7. Create your account first

Open the site and click **Create an account**. **The very first account becomes the
administrator**, so do this before you share the link. As administrator you can create courses, make
other people lecturers (**Accounts** in the top bar) and reset anyone's password.

### 8. Try the whole thing

1. On your home page, **Create a course** (for example `COS 201`, *Computer Programming I*).
2. On the course page, open **Add a ready-made example assignment** and pick one. It opens in the
   editor as a draft: tick **Published**, and **Save changes**.
3. Share the **join code** (six characters, shown at the top of the course page) with your group.
   They create accounts as **students** (with their matric numbers), enter the join code on their
   home page, open the assignment, and submit.
4. Open the assignment's **Gradebook**, **Download CSV**, and the **Copy check**.

Lecturers sign up choosing **"I am a lecturer"**; their request appears on your **Accounts** page,
where you click **Make lecturer**.

---

## Troubleshooting

| What you see | What to do |
| --- | --- |
| The site still shows the demo | The `VITE_` variables are missing or misspelt, or you did not redeploy (step 6). |
| *"The grading server is not set up yet"* when submitting | `SUPABASE_SECRET_KEY` is missing in Vercel. Add it (step 5) and redeploy. |
| *"Check your email"* after signing up | "Confirm email" is still on (step 3). Turn it off; then, under Authentication → Users, confirm or delete that account. |
| *"Invalid API key"* or *"Invalid JWT"* | A key was copied incompletely or into the wrong variable. Copy it again. |
| *"relation ... does not exist"* or *"Could not find the function"* | `schema.sql` was not run, or only part of it was. Run the whole file again (step 2). |
| Nothing loads after a quiet week | Free Supabase projects pause after about a week without use. Open the Supabase dashboard and click **Restore project**. |
| A student forgot their password | Their lecturer (course page → **Reset password**) or the administrator (**Accounts**) gives them a temporary one. |
| *"The free code runners could not be reached"* | Compiler Explorer and Wandbox (the free services that run the Java) are busy or down. Wait a minute and try again. |

**If the secret key ever leaks** (pasted somewhere public, committed by mistake): in Supabase, open
API Keys, create a new secret key, delete the old one, put the new one in Vercel, and redeploy.

## Running it on your own computer

You need Node.js 20 or newer. In the `web-demo` folder, copy `.env.example` to `.env.local` and fill
in the three values (`.env.local` is never committed). Then, in two terminals:

```bash
npm install
```

```bash
npm run dev:api
```

```bash
npm run dev
```

and open the address that `npm run dev` prints.
