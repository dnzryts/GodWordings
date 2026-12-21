# Bible Wordings — phone screens in the browser (experiment)

The same app in the browser. It reuses all screens and data from `shared/`; this folder only holds the
browser parts (`WebPlatform.kt`, `Browser.kt`), the start page (`resources/index.html`) and `Main.kt`.

- Build: `./gradlew :web-compose:wasmJsBrowserDistribution` → `web-compose/build/dist/wasmJs/productionExecutable/`
- Try locally: `./gradlew :web-compose:wasmJsBrowserDevelopmentRun`
- Built by hand with `.github/workflows/web-compose.yml`. The real web app is the React project in `web/`.

Needs a browser with WebAssembly GC: Chrome/Edge 119+, Firefox 120+, Safari 18.2+.
Phone-only for now: calls, encrypted chats, reminders/notifications, widget, PDF export, in-app video (opens YouTube).
