# Bible Wordings — web app

The same app in the browser. It reuses all screens and data from `shared/`; this folder only holds the
browser parts (`WebPlatform.kt`, `Browser.kt`), the start page (`resources/index.html`) and `Main.kt`.

- Build: `./gradlew :web:wasmJsBrowserDistribution` → `web/build/dist/wasmJs/productionExecutable/`
- Try locally: `./gradlew :web:wasmJsBrowserDevelopmentRun`
- Released by `.github/workflows/web.yml` (GitHub Pages), separately from the Android app and the push service.

Needs a browser with WebAssembly GC: Chrome/Edge 119+, Firefox 120+, Safari 18.2+.
Phone-only for now: calls, encrypted chats, reminders/notifications, widget, PDF export, in-app video (opens YouTube).
