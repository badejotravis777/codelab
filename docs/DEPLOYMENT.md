# Deployment

Two ways to run CodeLab, depending on the stage you are at.

| | Pilot on one machine | Department server |
| --- | --- | --- |
| Good for | one lecturer, one class, a few weeks | several courses, a whole semester |
| Database | built-in H2 (a file in `./data`) | PostgreSQL |
| Student code isolation | safety scan + separate JVM | + containers (see SECURITY.md) |
| Set-up time | 10 minutes | about an hour |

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
