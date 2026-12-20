import path from "path"
import { defineConfig, loadEnv, type Plugin } from "vite"
import react from "@vitejs/plugin-react"

/** Public URL of the deployed frontend; override with VITE_SITE_URL at build time. */
const DEFAULT_SITE_URL = "https://deepanshu954.github.io/distributed-url-shortener/"

/**
 * SEO files that need the absolute site URL: fills __SITE_URL__ in index.html
 * (canonical, Open Graph, JSON-LD) and emits robots.txt and sitemap.xml.
 * The app uses a HashRouter, so the site root is its only crawlable page.
 */
function seo(siteUrl: string): Plugin {
  return {
    name: "tinyscale-seo",
    transformIndexHtml: (html) => html.replaceAll("__SITE_URL__", siteUrl),
    generateBundle() {
      this.emitFile({
        type: "asset",
        fileName: "robots.txt",
        source: `User-agent: *\nAllow: /\n\nSitemap: ${siteUrl}sitemap.xml\n`,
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
    plugins: [react(), seo(siteUrl)],
    resolve: {
      alias: {
        "@": path.resolve(__dirname, "./src"),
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
            const reservedPaths = ['/login', '/register', '/dashboard', '/links', '/src', '/node_modules', '/@'];
            const url = req.url;
            if (url && reservedPaths.some(p => url.startsWith(p) || url === '/')) {
              return url; // Bypass proxy, let Vite handle it
            }
          }
        }
      }
    }
  }
})
