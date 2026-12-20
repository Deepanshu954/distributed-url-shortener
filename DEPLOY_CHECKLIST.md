# Deployment status and checklist

## ✅ Live now (free)
| What | Where |
|---|---|
| Website (GitHub Pages) | https://deepanshu954.me (the old github.io URL redirects here) |
| API (Render free, Singapore) | https://tinyscale-api.onrender.com |
| API docs | https://tinyscale-api.onrender.com/swagger-ui/index.html |
| Health | https://tinyscale-api.onrender.com/actuator/health |
| Cache + rate limiter | Render free Key Value `tinyscale-cache` (private network) |

- **Keep-alive:** a GitHub Action pings the API every minute, around the clock (each run lasts ~6 hours and the next one is always queued), so it doesn't sleep. If it ever does, the website shows "waking up" and retries instead of failing.
- **SEO:** title, description, canonical, Open Graph/Twitter preview image, JSON-LD, `robots.txt`, `sitemap.xml` and a web manifest, all for `https://deepanshu954.me/`.
- **Free-tier limits:** one instance; links are stored in memory and reset on restart/redeploy; the free Key Value instance isn't persisted (it only holds cache and rate-limit state). 24/7 uptime uses ~744 of Render's 750 free hours a month, so keep only one always-on free service.

## Optional for you
- ☐ **Repo "About" link:** on the repo page, ⚙️ next to About → Website: `https://deepanshu954.me`.
- ☐ **Enforce HTTPS:** Settings → Pages → tick *Enforce HTTPS* once GitHub offers it (and `www.` gets its certificate).
- ☐ **Google Search Console:** add `https://deepanshu954.me`, then submit `https://deepanshu954.me/sitemap.xml`.
- ☐ **Persistent links (free):** create a free [Neon](https://neon.tech) Postgres database, then on the Render service set `DATABASE_URL` (`jdbc:postgresql://<host>/<db>?sslmode=require`), `DATABASE_USER`, `DATABASE_PASSWORD`, and the same three as `ANALYTICS_DB_URL` / `ANALYTICS_DB_USER` / `ANALYTICS_DB_PASSWORD` (Flyway creates the tables on startup). Links then survive restarts.
- ☐ **If GitHub pauses the keep-alive** (after 60 days without repo activity): Actions → *Keep Render API Awake* → *Enable workflow*.

---

# Upgrade: full cluster on one server (optional)

Runs everything (load balancer, 2 app nodes, sharded Postgres + replicas, Redis, Kafka, Prometheus, Grafana) with persistent data.
Total: about **40–60 minutes**, plus DNS propagation.

## ☐ 1. Claim GitHub Student Pack offers (15 min)
At https://education.github.com/pack (check the current amounts there):
- **DigitalOcean** credit (usually $200 for 1 year). This pays for the server.
- **A free domain**, e.g. Namecheap `.me` or `.tech` (usually free for 1 year). Pick something like `tinyscale.me`.

## ☐ 2. Create the server (5 min)
DigitalOcean → Create → Droplet:
- Image: **Ubuntu 24.04 LTS**
- Size: Basic, Regular, **4 GB RAM / 2 vCPU** (about $24/month, so the credit covers about 8 months)
- Region: closest to you / your interviewers (e.g. Bangalore `BLR1`)
- Authentication: SSH key or password
- Note the droplet's **public IPv4 address**

> 2 GB will not fit the full cluster (2 JVMs, 5 Postgres, Kafka, Redis, Grafana).

## ☐ 3. Point the domain at the server (5 min + propagation)
At your domain registrar → DNS settings, add two **A records**:

| Host | Value |
|---|---|
| `@` | droplet IP |
| `grafana` | droplet IP |

Check with: `nslookup <your-domain>` (it should return the droplet IP).

## ☐ 4. Deploy (one command, about 10 min of building)
Wait until DNS resolves, so HTTPS certificates can be issued. Then in DigitalOcean → droplet → **Console** (no SSH needed):

```bash
curl -fsSL https://raw.githubusercontent.com/Deepanshu954/distributed-url-shortener/master/scripts/deploy/server-setup.sh \
  | sudo DOMAIN=<your-domain> GRAFANA_ADMIN_PASSWORD='<choose-a-password>' bash
```

To deploy future updates, run the same command again.

## ☐ 5. (Optional) Make the GitHub Pages copy use the live API (2 min)
Repo → Settings → Secrets and variables → Actions → **Variables** → New:
`VITE_API_BASE_URL` = `https://<your-domain>`. The next push to `master` rebuilds Pages.

## ☐ 6. Smoke test (2 min)
```bash
curl https://<your-domain>/actuator/health
curl -X POST https://<your-domain>/api/links -H 'Content-Type: application/json' -d '{"longUrl":"https://kernel.org"}'
```
Or just open `https://<your-domain>` and shorten a link.

---

### Shortcut: let Claude do steps 2 and 4
Create a DigitalOcean **API token** (DigitalOcean → API → Generate, write scope). Save it in the
**distributed-url-shortener** cloud environment (session title bar → environment menu → Edit →
Network secrets, host `api.digitalocean.com`, Bearer). Never paste it in chat. Then start a new
session on that environment and ask Claude to deploy. Without a domain, Claude can use
`<server-ip>.sslip.io`, which gets real HTTPS.

### Notes for demos
- Writes are rate-limited to 10 per minute per IP (redirects: 100). That's intentional abuse protection. Don't hit it live in front of an interviewer.
- Only ports 80/443 are public. Databases, Redis and Kafka aren't reachable from the internet.
