# TinyScale web app

React 19, TypeScript, Vite and Tailwind CSS (shadcn/ui components). TanStack Query talks to the API; pages live
behind `#`, so any static host can serve it.

```bash
npm ci
npm run dev      # http://localhost:5173, sends /api and short links to http://localhost:8080
npm test         # Vitest, Testing Library, and MSW standing in for the API
npm run lint
npm run build    # dist/
```

| Build variable | Default | What |
|---|---|---|
| `VITE_API_BASE_URL` | same origin | Address of the API, when it is hosted elsewhere |
| `VITE_SITE_URL` | `https://deepanshu954.me/` | Public address, for link previews and the sitemap |

There are no accounts. Links created in a browser are kept in its `localStorage` together with their manage
tokens, which the API needs to change or delete them (`src/hooks/use-links.ts`).

`public/learn/` is generated (a separate project's build); do not edit it here.
