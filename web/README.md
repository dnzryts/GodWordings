# Bible Wordings — web app (React + TypeScript)

One site, three parts, all on the same Firebase project and accounts as the phone app:

| Address | What it is |
|---|---|
| `#/` | Home page with today's verse and the Bible (`#/bible`), no sign-in needed |
| `#/churches` | Your churches: open one, join with a code, create a church |
| `#/app/<church>` | Members' web app: Today (verse, reflections, reading plan), Bible EN/TA, news, prayer wall & requests, testimonies, groups & chat, meetings, message the pastor |
| `#/admin/<church>` | Church admin dashboard (pastors & leaders): overview, members & roles, groups, announcements, prayer requests & replies, member chats, meetings, testimonies, church settings (details, services, verse of the day, reading plan, logo & verse cards, sermons, public page) |
| `#/c/<church>` | Public church page anyone can open (only what the pastor publishes) |

- `npm install`, then `npm run dev` (local) or `npm run build` (→ `dist/`). The Bible text is copied from the phone app's files by `scripts/copy-data.mjs`.
- Released by `.github/workflows/web.yml` to GitHub Pages, separately from the Android app (`build-apk.yml`) and the push service (`deploy-push.yml`).
- The same workflow runs the site against the Firebase emulators with a sample church (`test/seed.mjs`) and screenshots every screen (`test/screens.mjs`).
- Posts made on the web notify phones through the push service, like the app does.

Setup once the site is live:
1. **Firestore rules:** publish the latest `firestore.rules` (adds the public church page).
2. **Firebase → Authentication → Settings → Authorized domains:** add `dnzryts.github.io` for Google sign-in.

On the web, end-to-end encrypted messages show as 🔒 (they open only on the phone), and calls happen in the phone app.
