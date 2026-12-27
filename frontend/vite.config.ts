import { readFileSync } from "node:fs"
import path from "path"
import { defineConfig, loadEnv, type Plugin } from "vite"
import react from "@vitejs/plugin-react"
import tailwindcss from "@tailwindcss/vite"

/** Public URL of the deployed frontend; override with VITE_SITE_URL at build time. */
const DEFAULT_SITE_URL = "https://deepanshu954.me/"

/**
 * The files around the app that depend on where it is hosted. Fills __SITE_URL__ in index.html
 * (canonical, Open Graph, JSON-LD) and emits robots.txt and sitemap.xml; the app uses a HashRouter,
 * so the site root is its only crawlable page. Also emits 404.html, for short links that do not exist.
 */
function siteFiles(siteUrl: string, apiUrl: string): Plugin {
  return {
    name: "tinyscale-site-files",
    transformIndexHtml: (html) => html.replaceAll("__SITE_URL__", siteUrl),
    generateBundle() {
      this.emitFile({
        type: "asset",
        fileName: "robots.txt",
        // The API may share this address. Short links are redirects and may be followed.
        source: `User-agent: *\nDisallow: /api/\nDisallow: /actuator/\nDisallow: /swagger-ui/\nDisallow: /v3/api-docs\nAllow: /\n\n` +
          `Sitemap: ${siteUrl}sitemap.xml\n`,
      })
      this.emitFile({
        type: "asset",
        fileName: "404.html",
        source: readFileSync(path.resolve(import.meta.dirname, "404.html"), "utf8").replaceAll("__API_URL__", apiUrl),
      })
      this.emitFile({
        type: "asset",
        fileName: "sitemap.xml",
        source:
          `<?xml version="1.0" encoding="UTF-8"?>\n` +
          `<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n` +
          `  <url>\n    <loc>${siteUrl}</loc>\n    <lastmod>${new Date().toISOString().slice(0, 10)}</lastmod>\n` +
          `    <changefreq>monthly</changefreq>\n    <priority>1.0</priority>\n  </url>\n</urlset>\n`,
      })
    },
  }
}

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), "")
  const siteUrl = (env.VITE_SITE_URL || DEFAULT_SITE_URL).replace(/\/*$/, "/")

  return {
    base: './',
    plugins: [react(), tailwindcss(), siteFiles(siteUrl, (env.VITE_API_BASE_URL ?? "").replace(/\/+$/, ""))],
    resolve: {
      alias: {
        "@": path.resolve(import.meta.dirname, "./src"),
      },
    },
    server: {
      port: 5173,
      proxy: {
        '/api': {
          target: 'http://localhost:8080',
          changeOrigin: true,
        },
        // Short code redirect proxy, match 1-32 chars alphanumeric+dash+underscore (no slash)
        '^/[0-9a-zA-Z_-]{1,32}$': {
          target: 'http://localhost:8080',
          changeOrigin: true,
          bypass: (req) => {
            // The app itself: "/" and what Vite serves in development.
            if (['/', '/src', '/node_modules', '/learn', '/study'].includes(req.url ?? '')) return req.url;
          }
        }
      }
    }
  }
})
