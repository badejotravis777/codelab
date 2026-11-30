# Put CodeLab online for free on Oracle Cloud

Oracle Cloud's **Always Free** tier includes an Arm (Ampere) server with up to 4 CPUs and 24 GB of
memory, free for as long as the account exists. That is plenty for CodeLab. This guide takes
about 30 minutes, most of it waiting. Oracle's screens change from time to time, so a button may
be worded slightly differently from what is written here.

You need: an email address, a phone number, a bank card (Oracle checks it is real; Always Free
resources are not charged), and a Mac or PC with a terminal.

---

## Part 1: Create your Oracle account (10 minutes)

1. Go to <https://signup.cloud.oracle.com> and fill in your details.
2. **Home region**: choose carefully, it cannot be changed later. Pick one close to you, for
   example **South Africa Central (Johannesburg)**, **UK South (London)** or
   **Germany Central (Frankfurt)**.
3. Verify your card. Some cards are refused; if yours is, try another card.
4. Wait for the email saying your account is ready (usually a few minutes, sometimes longer).

## Part 2: Create the server (5 minutes)

1. Sign in at <https://cloud.oracle.com>. Open the menu (☰) → **Compute** → **Instances** →
   **Create instance**.
2. **Name**: `codelab`.
3. **Image and shape** → **Edit**:
   - **Image** → **Change image** → **Ubuntu** → **Canonical Ubuntu 24.04** (not "Minimal").
   - **Shape** → **Change shape** → **Ampere** → **VM.Standard.A1.Flex** → set **2 OCPUs** and
     **12 GB** memory. It should say **Always Free-eligible**.
4. **Networking**: keep the defaults (a new virtual cloud network with a public subnet), and make
   sure **Assign a public IPv4 address** is switched on.
5. **Add SSH keys**: choose **Generate a key pair for me**, then click **Save private key**. Keep
   this file safe: it is the key to your server.
6. Click **Create**. Wait until the status turns green: **RUNNING**. Copy the
   **Public IP address** (for example `129.151.10.20`).

**"Out of capacity"?** Free Arm servers are popular. Try another **Availability domain** (in the
placement section), try 1 OCPU and 6 GB, or simply try again later in the day.

## Part 3: Open the web ports (2 minutes)

Oracle blocks web traffic until you allow it.

1. On your instance's page, find **Primary VNIC** and click the **Subnet** link.
2. Open **Security** (or **Security Lists**) → **Default Security List for ...**.
3. Click **Add Ingress Rules** and fill in:
   - **Source CIDR**: `0.0.0.0/0`
   - **IP Protocol**: `TCP`
   - **Destination Port Range**: `80,443`
4. Click **Add Ingress Rules**.

(The installer opens the same two ports on the server itself.)

## Part 4: Connect to the server (2 minutes)

On a **Mac** (Terminal app). Replace the file name with the key you downloaded and `YOUR_IP` with
the public IP address:

```bash
mkdir -p ~/.ssh && mv ~/Downloads/ssh-key-*.key ~/.ssh/codelab.key && chmod 600 ~/.ssh/codelab.key
```

```bash
ssh -i ~/.ssh/codelab.key ubuntu@YOUR_IP
```

Type `yes` when asked. When the prompt changes to something like `ubuntu@codelab:~$`, you are on
the server. (On Windows, PowerShell has the same `ssh` command; put the key in your user folder.)

## Part 5: Install CodeLab (5 to 10 minutes)

Paste this one command on the server:

```bash
curl -fsSL https://raw.githubusercontent.com/badejotravis777/codelab/main/deploy/server/install.sh | sudo bash -s -- --with-demo --institution "Department of Computer Science"
```

It installs everything and finishes with a box like this:

```
  CodeLab is running at:  https://129-151-10-20.sslip.io
  Admin sign-in:          admin  /  Xy7kQ2mPa9Rt
```

**Write down the admin password.** It is shown once, and you choose your own when you first
sign in. The address works on any phone or computer. Share it with your class.

`--with-demo` adds the example class, whose demo passwords are public. That is fine for showing
people. When you start using it for a real class, sign in as admin, open **Admin**, and reset the
password of `LECT001` so strangers cannot use the demo lecturer account.

## Everyday tasks

Connect with `ssh` first (Part 4), then:

| To... | Run |
| --- | --- |
| Update to the newest CodeLab | the same install command again (your data is kept) |
| Get a new admin password if you forgot it | the install command with `--reset-admin-password` at the end |
| See what CodeLab is doing | `sudo journalctl -u codelab -n 100` |
| Restart it | `sudo systemctl restart codelab` |

## If something goes wrong

- **The address does not open:** check Part 3 (both ports 80 and 443), then wait a minute: the
  free HTTPS certificate is requested the first time someone visits.
- **The installer stops with an error:** it says what went wrong. Most errors are temporary
  (a busy download server); running the same command again is safe.
- **"This server has ... MB of memory":** you created the small 1 GB server. Create a new
  instance with the Ampere shape (Part 2).
