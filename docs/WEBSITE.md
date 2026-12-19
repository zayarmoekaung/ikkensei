# The website

`site/` holds https://ikkensei.zayarmoekaung.dev. It is a static site: no server, analytics, cookies or requests to other sites.

## Run it

```
npm --prefix site install
npm --prefix site run dev
```

Then open http://localhost:4321. `npm --prefix site test` runs the tests.

## What comes from where

| On the site | From |
|---|---|
| Guides, privacy policy, credits | `docs/` |
| Themes and sounds in the app | `app/src/main` |
| Language packs | `docs/language_packs/` |
| Themes only on the site | `site/packs/themes/` |
| Texts in English, Burmese and Klingon | `site/src/data/text.js` |
| What agents are told | `site/src/data/agent-*.md`, followed by the guide |
| The Google Group for testers, and the Play page where they join | `TESTER_LINK` and `JOIN_LINK` in `site/src/data/site.js` |

`site/scripts/prepare.mjs` gathers these and makes the zips before each build.

## Put it on Vercel

1. In Vercel, choose **Add New → Project** and import `zayarmoekaung/ikkensei`.
2. Set **Root Directory** to `site`. Keep **Include files outside the root directory in the Build Step** on, because the build reads `docs/` and `app/`.
3. The framework should say Astro. Leave the other settings alone and deploy.
4. Under **Settings → Domains**, add `ikkensei.zayarmoekaung.dev`. Vercel adds the DNS record itself when it manages the domain.

Every push to `main` then updates the site.

## When it is live

- Change the privacy policy URL in the Play Console and in [LISTING.md](store/LISTING.md) to https://ikkensei.zayarmoekaung.dev/privacy/. Keep the GitHub page until that is done.
- When the app is public, replace the two tester steps on the home page with one Google Play button.
