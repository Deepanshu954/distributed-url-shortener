# Go-live checklist: your steps

Everything in the code is ready and tested. These steps need **your** accounts, so only you can do them.
Total: about **40–60 minutes**, plus DNS propagation (usually 5–60 minutes).

Final result:
- `https://<your-domain>`: dashboard, plus short links like `https://<your-domain>/aB3xK9q`
- `https://<your-domain>/swagger-ui/index.html`: API docs
- `https://grafana.<your-domain>`: live metrics (read-only for visitors)

---

## ☐ 1. Give Claude GitHub access (5 min). Do this first.
The fixes are committed in the cloud session but couldn't be pushed (HTTP 403).
1. Open https://claude.ai/connect-github and connect your GitHub account.
2. On the same page, install the **Claude GitHub App** on `Deepanshu954/distributed-url-shortener`.
3. Tell Claude "access fixed". Claude pushes branch `claude/inspiring-pascal-610uwp`.
4. Merge that branch into `master` on GitHub (the server setup deploys from `master`).

## ☐ 2. Claim GitHub Student Pack offers (15 min)
At https://education.github.com/pack (check the current amounts there):
- **DigitalOcean** credit (usually $200 for 1 year). This pays for the server.
- **A free domain**, e.g. Namecheap `.me` or `.tech` (usually free for 1 year). Pick something like `tinyscale.me`.

## ☐ 3. Create the server (5 min)
DigitalOcean → Create → Droplet:
- Image: **Ubuntu 24.04 LTS**
- Size: Basic, Regular, **4 GB RAM / 2 vCPU** (about $24/month, so the credit covers about 8 months)
- Region: closest to you / your interviewers (e.g. Bangalore `BLR1`)
- Authentication: SSH key or password
- Note the droplet's **public IPv4 address**

> 2 GB will not fit the full cluster (2 JVMs, 5 Postgres, Kafka, Redis, Grafana).

## ☐ 4. Point the domain at the server (5 min + propagation)
At your domain registrar → DNS settings, add two **A records**:

| Host | Value |
|---|---|
| `@` | droplet IP |
| `grafana` | droplet IP |

Check with: `nslookup <your-domain>` (it should return the droplet IP).

## ☐ 5. Deploy (one command, about 10 min of building)
Wait until DNS resolves, so HTTPS certificates can be issued. Then in DigitalOcean → droplet → **Console** (no SSH needed):

```bash
curl -fsSL https://raw.githubusercontent.com/Deepanshu954/distributed-url-shortener/master/scripts/deploy/server-setup.sh \
  | sudo DOMAIN=<your-domain> GRAFANA_ADMIN_PASSWORD='<choose-a-password>' bash
```

To deploy future updates, run the same command again.

## ☐ 6. (Optional) Make the GitHub Pages copy use the live API (2 min)
Repo → Settings → Secrets and variables → Actions → **Variables** → New:
`VITE_API_BASE_URL` = `https://<your-domain>`. The next push to `master` rebuilds Pages.

## ☐ 7. Smoke test (2 min)
```bash
curl https://<your-domain>/actuator/health
curl -X POST https://<your-domain>/api/links -H 'Content-Type: application/json' -d '{"longUrl":"https://kernel.org"}'
```
Or just open `https://<your-domain>` and shorten a link.

---

### Shortcut: let Claude do steps 3 and 5
After step 1, create a DigitalOcean **API token** (DigitalOcean → API → Generate, write scope) and tell Claude.
Claude will ask for it through a secure form (never paste it in chat), then create the droplet and deploy.
You'd still do step 4 (DNS) yourself, unless you move the domain's nameservers to DigitalOcean.

### Notes for demos
- Writes are rate-limited to 10 per minute per IP (redirects: 100). That's intentional abuse protection. Don't hit it live in front of an interviewer.
- Only ports 80/443 are public. Databases, Redis and Kafka aren't reachable from the internet.
