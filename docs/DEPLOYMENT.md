# Deployment

Three ways to run CodeLab, depending on the stage you are at.

| | Online demo | Pilot on one machine | Department server |
| --- | --- | --- | --- |
| Good for | showing people, trying it out | one lecturer, one class, a few weeks | several courses, a whole semester |
| Where | a container host (e.g. Hugging Face Spaces) | a laptop or lab PC | a school server |
| Data | example class, reset on restart | built-in H2 (a file in `./data`) | PostgreSQL |
| Set-up time | 10 minutes, no installing | 10 minutes | about an hour |

> **Why not Vercel or Netlify?** Those host websites and short serverless functions. CodeLab is a
> Java server that must keep running, and it compiles and runs students' programs, so it needs a
> host that runs a full container.

## Easiest real server: one command

On any Ubuntu server (for example Oracle Cloud's free Arm server), this installs and configures
everything below (Java, PostgreSQL, Docker isolation, HTTPS, firewall, a service), and running it
again updates CodeLab. Step-by-step for Oracle Cloud: **[ORACLE_CLOUD.md](ORACLE_CLOUD.md)**.

```bash
curl -fsSL https://raw.githubusercontent.com/badejotravis777/codelab/main/deploy/server/install.sh | sudo bash
```

## Quickest: share a free link from your own laptop

Run the demo on your computer, then let a free Cloudflare "quick tunnel" give it a public https
address that anyone can open. No account is needed. The link works only while your laptop is on
and both commands are running, and it changes each time, so it suits demos and testing with
classmates, not a real class.

1. Start CodeLab: `./mvnw spring-boot:run -Dspring-boot.run.profiles=demo`
2. Download `cloudflared` from <https://github.com/cloudflare/cloudflared/releases/latest>
   (on a Mac: `cloudflared-darwin-arm64.tgz` for Apple chips, `cloudflared-darwin-amd64.tgz` for
   Intel) and unpack it.
3. In a second terminal, in the folder where you unpacked it:
   `./cloudflared tunnel --url http://localhost:8080`
4. It prints an address like `https://something-random.trycloudflare.com`. Share that.

Anyone with the link can sign in with the demo accounts, and the programs they submit run on
your laptop (with the safety checks from SECURITY.md). Stop both commands with Ctrl+C when done.

## Option 0: Online demo on Hugging Face Spaces

Hugging Face Spaces runs Docker containers with 2 CPUs and 16 GB of memory. **Note:** since 2026,
Docker Spaces on the basic CPU need a Hugging Face **PRO** subscription (creating one on a free
account fails with "requires a PRO subscription"); check their current pricing. Any other host that
runs Docker containers works too (see the end of this section).
The files are in [`deploy/huggingface/`](../deploy/huggingface). The Space downloads the code from
GitHub when it builds, so you only ever add one file to it.

1. Create an account at <https://huggingface.co/join> and subscribe to PRO.
2. Go to <https://huggingface.co/new-space>. Name it `codelab`, choose **Docker** as the SDK and the
   **Blank** template, hardware **CPU basic**, then **Create Space**.
3. In the new Space, open **Files** → **+ Add file** → **Create a new file**. Name it `Dockerfile`,
   paste the contents of [`deploy/huggingface/Dockerfile`](../deploy/huggingface/Dockerfile), and
   press **Commit**. (If the Space already has a `Dockerfile`, replace its contents.)
4. Wait while it builds: the status at the top goes from *Building* to *Running*. The first build
   takes about 5 to 10 minutes.
5. Open CodeLab at its **direct address**, `https://<your-username>-codelab.hf.space`. The Space's
   page on huggingface.co shows apps inside a frame, which CodeLab refuses for security
   (anti-clickjacking), so use the direct address. It is also shown under **⋮ → Embed this Space**.
6. Sign in with the demo accounts from the README.

Good to know:
- **Anyone with the address can sign in with the demo accounts.** To stop strangers using the
  admin account, add a secret in **Settings → Variables and secrets**: name
  `CODELAB_ADMIN_PASSWORD`, value of your choice, then restart the Space.
- The demo data resets whenever the Space restarts. Use this for demonstrations, not real classes.
- Spaces on basic hardware go to sleep after 48 hours without visitors; the next visit wakes it in about a minute.
- **To update it** after pushing to GitHub: **Settings → Factory rebuild**.
- Each program runs inside the Space's own container, which keeps it away from your accounts and
  other people's data.

The repository's main [`Dockerfile`](../Dockerfile) works the same way on other container hosts
(Render, Railway, Fly.io) or on a server with Docker:

```bash
docker build -t codelab .
```

```bash
docker run -p 8080:8080 -e CODELAB_ADMIN_PASSWORD=choose-one -e SPRING_PROFILES_ACTIVE=demo codelab
```

## Requirements

- **JDK 21 or newer**. It must be a JDK, not only a JRE: CodeLab compiles students' code with the
  JDK's built-in compiler. For example `sudo apt install openjdk-21-jdk`.
- A machine with at least 2 CPU cores and 4 GB RAM. Grading is the heavy part: each test briefly
  starts a JVM of up to 128 MB.
- For the department server: PostgreSQL 14 or newer, and ideally Docker.

Build the jar once, on any machine with JDK 21:

```bash
./mvnw package
```

This produces `target/codelab.jar`, a single file containing everything.

## Option 1: Pilot on one machine

```bash
CODELAB_ADMIN_PASSWORD='a-long-random-password' java -jar codelab.jar
```

CodeLab listens on port 8080 and stores its data in `./data/codelab.mv.db`. Students on the same
network open `http://<machine-ip>:8080`. Back up the `data` folder regularly (copy it while
CodeLab is stopped).

To set the department's name and other options, create `config/application.properties` next to
the jar:

```properties
codelab.institution=Department of Computer Science
server.port=8080
```

## Option 2: Department server (Linux)

These steps assume Ubuntu Server. Adjust paths for other systems.

### 1. A dedicated user and folder

```bash
sudo useradd --system --create-home --home-dir /opt/codelab --shell /usr/sbin/nologin codelab
sudo cp codelab.jar /opt/codelab/
sudo mkdir -p /opt/codelab/config && sudo chown -R codelab:codelab /opt/codelab
```

### 2. The database

```bash
sudo -u postgres psql -c "CREATE USER codelab WITH PASSWORD 'choose-a-database-password';"
sudo -u postgres psql -c "CREATE DATABASE codelab OWNER codelab;"
```

CodeLab creates its own tables on first start (Flyway). This has been tested with PostgreSQL 16.

### 3. Configuration: `/opt/codelab/config/application.properties`

```properties
codelab.institution=Department of Computer Science
codelab.time-zone=Africa/Lagos

spring.datasource.url=jdbc:postgresql://localhost:5432/codelab
spring.datasource.username=codelab
spring.datasource.password=${CODELAB_DB_PASSWORD}

# Behind an HTTPS reverse proxy (step 5):
server.forward-headers-strategy=native
server.servlet.session.cookie.secure=true

# Grading: about one worker per two CPU cores is a good start.
codelab.grading.workers=4
```

Passwords go in an environment file that only root can read, `/etc/codelab.env`:

```bash
CODELAB_ADMIN_PASSWORD=a-long-random-password
CODELAB_DB_PASSWORD=choose-a-database-password
```

```bash
sudo chmod 600 /etc/codelab.env
```

### 4. Run it as a service: `/etc/systemd/system/codelab.service`

```ini
[Unit]
Description=CodeLab
After=network.target postgresql.service

[Service]
User=codelab
WorkingDirectory=/opt/codelab
EnvironmentFile=/etc/codelab.env
ExecStart=/usr/bin/java -Xmx1g -jar /opt/codelab/codelab.jar
Restart=on-failure
NoNewPrivileges=true
PrivateTmp=true

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload && sudo systemctl enable --now codelab
```

Logs: `journalctl -u codelab -f`. On first start, sign in as `admin` with
`CODELAB_ADMIN_PASSWORD`, then create the lecturer accounts.

### 5. HTTPS

Put a reverse proxy in front of port 8080 so everything is encrypted. With Caddy, which gets
certificates automatically, the whole configuration is:

```
codelab.your-university.edu.ng {
    reverse_proxy localhost:8080
}
```

nginx works just as well. Then block port 8080 from outside the server with the firewall.

### 6. Isolate student programs

Follow "Recommended: run each program in a container" in [SECURITY.md](SECURITY.md). Add the
`codelab` user to the `docker` group, put the two `codelab.grading.*` lines in the configuration
file, restart, and test with a program that tries to open a network connection.

### 7. Backups

```bash
sudo -u postgres pg_dump codelab | gzip > /var/backups/codelab-$(date +%F).sql.gz
```

Run it daily (for example from cron) and copy the files to another machine. Test a restore once.

## Updating

Replace `codelab.jar` and restart the service. Database changes (new Flyway migrations) are
applied automatically on start-up. Take a backup first.

## Sizing guide

Each test of each submission starts a short-lived JVM (about 0.1 to 0.2 s without containers).
A 10-test assignment takes roughly 2 seconds of CPU per submission. With 4 workers, 200 students
submitting within the same 10 minutes are all graded within about 2 minutes.
