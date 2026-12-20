# Deployment status and checklist

## ✅ Live now (free)
| What | Where |
|---|---|
| Website (GitHub Pages) | https://deepanshu954.me (also https://deepanshu954.github.io/distributed-url-shortener/, which redirects there once the domain is set) |
| API (Render free, Singapore) | https://tinyscale-api.onrender.com |
| API docs | https://tinyscale-api.onrender.com/swagger-ui/index.html |
| Health | https://tinyscale-api.onrender.com/actuator/health |

- **Keep-alive:** a GitHub Action pings the API every minute, around the clock (each run lasts ~6 hours and the next one is always queued), so it doesn't sleep. If it ever does, the website shows "waking up" and retries instead of failing.
- **SEO:** title, description, canonical, Open Graph/Twitter preview image, JSON-LD, `robots.txt`, `sitemap.xml` and a web manifest, all generated for the site URL.
- **Free-tier limits:** one instance, links stored in memory (reset on restart/redeploy), and a cold start of about 2 minutes if it ever does sleep.

## Optional for you
- ☐ **Move `deepanshu954.me` to this repo (2 minutes).** The domain is still claimed by an old repo, `Deepanshu9548/distributed-url-shortener-v2`, which serves a July 2026 build with no backend.
  1. Signed in as **Deepanshu9548**: that repo → Settings → Pages → Custom domain → **Remove** (or set Source to *None* to unpublish it). If the account's Settings → Pages lists `deepanshu954.me` as a verified domain, remove it there too.
  2. Signed in as **Deepanshu954**: this repo → Settings → Pages → Custom domain → `deepanshu954.me` → **Save**, then tick **Enforce HTTPS** once the certificate is issued (a few minutes up to an hour).
  DNS needs no change: it already points at GitHub Pages. The build already uses `https://deepanshu954.me/` for SEO tags, `robots.txt` and `sitemap.xml`.
- ☐ **Google Search Console:** add the site, then submit `<site>/sitemap.xml`.
- ☐ **Belt-and-braces uptime:** a free UptimeRobot monitor on `https://tinyscale-api.onrender.com/actuator/health/liveness` every 5 minutes.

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
