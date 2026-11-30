#!/usr/bin/env bash
# =================================================================================================
#  CodeLab one-command installer for an Ubuntu server (Oracle Cloud Always Free, or any VPS).
#
#  Run it on the server:
#    curl -fsSL https://raw.githubusercontent.com/badejotravis777/codelab/main/deploy/server/install.sh | sudo bash
#
#  Options (add them after "sudo bash -s --"):
#    --with-demo           also load the example class (its demo passwords are public!)
#    --domain NAME         your own domain name; default: <your-ip>.sslip.io (free, automatic)
#    --institution "TEXT"  the name shown in the page header, e.g. "Department of Computer Science"
#    --no-sandbox          do not run student programs in Docker containers (not recommended)
#    --no-https            serve plain HTTP on port 80 instead of HTTPS (for testing only)
#    --reset-admin-password  forgot the admin password? This prints a new one-time password
#
#  Run it again at any time to update CodeLab to the newest version; your data is kept.
#
#  What it sets up:
#    Java 21 + CodeLab (as the "codelab" service), PostgreSQL (the database), Docker (each student
#    program runs in a locked-down container), and Caddy (HTTPS with a free certificate).
# =================================================================================================
set -euo pipefail

REPO_URL="${CODELAB_REPO:-https://github.com/badejotravis777/codelab.git}"
BRANCH="${CODELAB_BRANCH:-main}"
APP_DIR=/opt/codelab
ENV_FILE=/etc/codelab.env
SANDBOX_IMAGE=eclipse-temurin:21-jre

WITH_DEMO=no
DOMAIN=""
INSTITUTION=""
SANDBOX=yes
HTTPS=yes
RESET_ADMIN=no

say()  { printf '\n\033[1;32m==> %s\033[0m\n' "$*"; }
warn() { printf '\033[1;33mNote: %s\033[0m\n' "$*"; }
die()  { printf '\n\033[1;31mError: %s\033[0m\n' "$*" >&2; exit 1; }

while [ $# -gt 0 ]; do
    case "$1" in
        --with-demo)   WITH_DEMO=yes ;;
        --domain)      DOMAIN="${2:?--domain needs a name}"; shift ;;
        --institution) INSTITUTION="${2:?--institution needs a name}"; shift ;;
        --no-sandbox)  SANDBOX=no ;;
        --no-https)    HTTPS=no ;;
        --reset-admin-password) RESET_ADMIN=yes ;;
        *) die "Unknown option: $1" ;;
    esac
    shift
done

# Choices from an earlier run (currently the web address) are remembered here, so updating does not
# change them unless asked to.
STATE_FILE="$APP_DIR/config/installer.state"
if [ -z "$DOMAIN" ] && [ -f "$STATE_FILE" ]; then
    DOMAIN=$(sed -n 's/^DOMAIN=//p' "$STATE_FILE" | head -n 1)
fi

# ---- Checks ---------------------------------------------------------------------------------------
[ "$(id -u)" -eq 0 ] || die "Please run this with sudo."
. /etc/os-release
[ "${ID:-}" = "ubuntu" ] || die "This installer supports Ubuntu (22.04 or newer) only."
MEM_MB=$(awk '/MemTotal/ {print int($2 / 1024)}' /proc/meminfo)
CPUS=$(nproc)
[ "$MEM_MB" -ge 1500 ] || die "This server has ${MEM_MB} MB of memory; CodeLab needs at least 2 GB. \
On Oracle Cloud, choose the Ampere A1 shape (e.g. 2 OCPUs, 12 GB), not the 1 GB micro shape."

# ---- Packages -------------------------------------------------------------------------------------
say "Installing Java 21, PostgreSQL and Git (this takes a few minutes)"
export DEBIAN_FRONTEND=noninteractive
apt-get update -q
apt-get install -y -q openjdk-21-jdk-headless postgresql git curl ca-certificates iptables >/dev/null
JAVA_HOME=$(dirname "$(dirname "$(readlink -f "$(ls -d /usr/lib/jvm/java-21-openjdk-*/bin/java | head -n 1)")")")
JAVA_BIN="$JAVA_HOME/bin/java"
[ -x "$JAVA_BIN" ] || die "Java 21 was not installed correctly."

if [ "$HTTPS" = yes ]; then
    say "Installing Caddy (HTTPS web server)"
    if ! command -v caddy >/dev/null; then
        if apt-cache show caddy >/dev/null 2>&1; then
            apt-get install -y -q caddy >/dev/null
        else
            apt-get install -y -q debian-keyring debian-archive-keyring apt-transport-https gnupg >/dev/null
            curl -1sLf https://dl.cloudsmith.io/public/caddy/stable/gpg.key \
                | gpg --dearmor --yes -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
            curl -1sLf https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt \
                > /etc/apt/sources.list.d/caddy-stable.list
            apt-get update -q && apt-get install -y -q caddy >/dev/null
        fi
    fi
fi

# ---- Firewall -------------------------------------------------------------------------------------
# Oracle's Ubuntu images block every port except SSH (22) with iptables rules on the server itself,
# in addition to the cloud "security list". Open 80 and 443 here; the guide covers the other one.
say "Opening ports 80 and 443 in the server's firewall"
for port in 80 443; do
    if iptables -C INPUT -p tcp --dport "$port" -j ACCEPT 2>/dev/null; then continue; fi
    iptables -I INPUT 1 -p tcp --dport "$port" -j ACCEPT 2>/dev/null || warn "could not change iptables (port $port)"
done
if command -v netfilter-persistent >/dev/null; then netfilter-persistent save >/dev/null 2>&1 || true; fi
if command -v ufw >/dev/null && ufw status 2>/dev/null | grep -q "Status: active"; then
    ufw allow 80/tcp >/dev/null; ufw allow 443/tcp >/dev/null
fi

# Docker comes after saving the firewall rules, so its own rules are not saved with ours.
if [ "$SANDBOX" = yes ]; then
    say "Installing Docker (student programs run in locked-down containers)"
    command -v docker >/dev/null || apt-get install -y -q docker.io >/dev/null
    systemctl enable --now docker >/dev/null 2>&1 || true
fi

# ---- User, folders and secrets ---------------------------------------------------------------------
say "Creating the codelab user and folders"
id codelab >/dev/null 2>&1 || useradd --system --create-home --home-dir "$APP_DIR" --shell /usr/sbin/nologin codelab
mkdir -p "$APP_DIR/config" "$APP_DIR/data" "$APP_DIR/work"
if [ "$SANDBOX" = yes ]; then usermod -aG docker codelab; fi

random_secret() { head -c 64 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 24; }
if [ ! -f "$ENV_FILE" ]; then
    printf 'CODELAB_DB_PASSWORD=%s\n' "$(random_secret)" > "$ENV_FILE"
fi
chmod 600 "$ENV_FILE"
. "$ENV_FILE"

# ---- Database ---------------------------------------------------------------------------------------
say "Setting up the PostgreSQL database"
systemctl enable --now postgresql >/dev/null 2>&1 || true
for _ in $(seq 1 30); do runuser -u postgres -- psql -qtAc 'select 1' >/dev/null 2>&1 && break; sleep 1; done
if ! runuser -u postgres -- psql -qtAc "select 1 from pg_roles where rolname = 'codelab'" | grep -q 1; then
    runuser -u postgres -- psql -q -c "create user codelab with password '${CODELAB_DB_PASSWORD}';"
fi
if ! runuser -u postgres -- psql -qtAc "select 1 from pg_database where datname = 'codelab'" | grep -q 1; then
    runuser -u postgres -- psql -q -c "create database codelab owner codelab;"
fi

# ---- Download and build CodeLab -------------------------------------------------------------------
say "Downloading and building CodeLab (the first build takes a few minutes)"
if [ -d "$APP_DIR/src/.git" ]; then
    git -c safe.directory="$APP_DIR/src" -C "$APP_DIR/src" fetch -q --depth 1 origin "$BRANCH"
    git -c safe.directory="$APP_DIR/src" -C "$APP_DIR/src" reset -q --hard FETCH_HEAD
else
    rm -rf "$APP_DIR/src"
    git clone -q --depth 1 --branch "$BRANCH" "$REPO_URL" "$APP_DIR/src"
fi
(cd "$APP_DIR/src" && chmod +x mvnw && JAVA_HOME="$JAVA_HOME" ./mvnw -q -B package -DskipTests)
install -m 644 "$APP_DIR/src/target/codelab.jar" "$APP_DIR/codelab.jar"

if [ "$SANDBOX" = yes ] && ! docker image inspect "$SANDBOX_IMAGE" >/dev/null 2>&1; then
    say "Downloading the container image for student programs"
    docker pull -q "$SANDBOX_IMAGE" >/dev/null \
        || die "Could not download $SANDBOX_IMAGE from Docker Hub (it may be busy). Wait a few minutes and run this again."
fi

# ---- Configuration ---------------------------------------------------------------------------------
say "Writing the configuration"
if [ -z "$INSTITUTION" ] && [ -f "$APP_DIR/config/application.properties" ]; then
    INSTITUTION=$(sed -n 's/^codelab\.institution=//p' "$APP_DIR/config/application.properties" | head -n 1)
fi
INSTITUTION="${INSTITUTION:-CodeLab}"
WORKERS=$(( CPUS < 2 ? 2 : CPUS ))
HEAP_MB=$(( MEM_MB / 4 > 2048 ? 2048 : MEM_MB / 4 ))
{
    echo "# Written by deploy/server/install.sh. Re-running the installer rewrites this file."
    echo "codelab.institution=${INSTITUTION}"
    echo "codelab.time-zone=Africa/Lagos"
    echo
    echo "spring.datasource.url=jdbc:postgresql://localhost:5432/codelab"
    echo "spring.datasource.username=codelab"
    echo "spring.datasource.password=\${CODELAB_DB_PASSWORD}"
    echo
    echo "# The first admin password is generated and written to the log once (see the installer's output)."
    echo "codelab.admin.password=\${CODELAB_ADMIN_PASSWORD:}"
    echo "codelab.grading.submission-cooldown=10s"
    echo "codelab.grading.workers=${WORKERS}"
    echo "codelab.grading.work-dir=${APP_DIR}/work"
    if [ "$HTTPS" = yes ]; then
        echo
        echo "# Only Caddy (on this machine) talks to CodeLab directly; visitors come in over HTTPS."
        echo "server.address=127.0.0.1"
        echo "server.forward-headers-strategy=native"
        echo "server.servlet.session.cookie.secure=true"
    else
        echo "server.port=80"
    fi
    if [ "$SANDBOX" = yes ]; then
        echo
        echo "# Each student program runs in a throw-away container: no network, read-only, unprivileged."
        echo "codelab.grading.command-prefix=docker,run,--rm,-i,--network=none,--memory=256m,--pids-limit=64,--cpus=1,--read-only,--tmpfs,/tmp:size=16m,--user,65534:65534,-v,{workdir}:/work:ro,-w,/work,${SANDBOX_IMAGE}"
        echo "codelab.grading.java-command=java"
        echo "codelab.grading.startup-allowance=3s"
    fi
} > "$APP_DIR/config/application.properties"
# The source code stays owned by root; CodeLab only needs to write its own folders.
chown codelab:codelab "$APP_DIR"
chown -R codelab:codelab "$APP_DIR/config" "$APP_DIR/data" "$APP_DIR/work"

# ---- Service ---------------------------------------------------------------------------------------
say "Starting CodeLab as a service"
PROFILE_ARG=""
[ "$WITH_DEMO" = yes ] && PROFILE_ARG="--spring.profiles.active=demo"
EXTRA_CAPS=""
[ "$HTTPS" = no ] && EXTRA_CAPS="AmbientCapabilities=CAP_NET_BIND_SERVICE"
cat > /etc/systemd/system/codelab.service <<EOF
[Unit]
Description=CodeLab
After=network-online.target postgresql.service docker.service
Wants=network-online.target

[Service]
User=codelab
WorkingDirectory=${APP_DIR}
EnvironmentFile=${ENV_FILE}
ExecStart=${JAVA_BIN} -Xmx${HEAP_MB}m -jar ${APP_DIR}/codelab.jar ${PROFILE_ARG}
Restart=on-failure
RestartSec=5
${EXTRA_CAPS}

[Install]
WantedBy=multi-user.target
EOF
systemctl daemon-reload
systemctl enable codelab >/dev/null 2>&1
STARTED_AT=$(date '+%Y-%m-%d %H:%M:%S')
# For --reset-admin-password, CodeLab starts once with codelab.admin.reset-password=true.
[ "$RESET_ADMIN" = yes ] && systemctl set-environment CODELAB_ADMIN_RESETPASSWORD=true
systemctl restart codelab

LOCAL_URL="http://127.0.0.1:8080/login"
[ "$HTTPS" = no ] && LOCAL_URL="http://127.0.0.1:80/login"
for _ in $(seq 1 120); do
    curl -fs -o /dev/null "$LOCAL_URL" && break
    sleep 2
done
[ "$RESET_ADMIN" = yes ] && systemctl unset-environment CODELAB_ADMIN_RESETPASSWORD
curl -fs -o /dev/null "$LOCAL_URL" || die "CodeLab did not start. See the log with: sudo journalctl -u codelab -n 100"

# ---- HTTPS -----------------------------------------------------------------------------------------
PUBLIC_IP=$(curl -fs --max-time 10 https://api.ipify.org || true)
if [ "$HTTPS" = yes ]; then
    if [ -z "$DOMAIN" ]; then
        [ -n "$PUBLIC_IP" ] || die "Could not find this server's public IP address; use --domain."
        DOMAIN="$(echo "$PUBLIC_IP" | tr '.' '-').sslip.io"
    fi
    say "Setting up HTTPS for ${DOMAIN}"
    cat > /etc/caddy/Caddyfile <<EOF
${DOMAIN} {
    reverse_proxy 127.0.0.1:8080
}
EOF
    systemctl enable caddy >/dev/null 2>&1
    systemctl restart caddy
    printf 'DOMAIN=%s\n' "$DOMAIN" > "$STATE_FILE"
    ADDRESS="https://${DOMAIN}"
else
    ADDRESS="http://${PUBLIC_IP:-this-server-ip}"
fi

# ---- Done ------------------------------------------------------------------------------------------
ADMIN_PASSWORD=$(journalctl -u codelab --since "$STARTED_AT" --no-pager 2>/dev/null \
    | awk '/(Created the first|Reset the) administrator/ {found=1} found && /password:/ {print $NF; exit}')

printf '\n\033[1;32m%s\033[0m\n' "================================================================="
printf '  CodeLab is running at:  %s\n' "$ADDRESS"
if [ -n "$ADMIN_PASSWORD" ]; then
    printf '  Admin sign-in:          admin  /  %s\n' "$ADMIN_PASSWORD"
    printf '                          (one-time password: you choose a new one when you sign in)\n'
else
    printf '  Admin sign-in:          admin, with the password you already chose\n'
fi
if [ "$WITH_DEMO" = yes ]; then
    printf '  Demo lecturer:          LECT001 / lecturer-demo\n'
    printf '  Demo students:          DEMO/24/CSC/001 to 012 / student-demo\n'
fi
printf '  Update later:           run this same command again\n'
printf '\033[1;32m%s\033[0m\n' "================================================================="
if [ "$HTTPS" = yes ]; then
    echo "If the address does not open within a minute, ports 80 and 443 are probably still closed in"
    echo "Oracle's Security List (see the guide), or the free certificate is still being issued."
fi
