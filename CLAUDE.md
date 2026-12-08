# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A JavaFX 21 desktop app that downloads participant registrations from the RunSignUp (RSU) REST API and writes them as a CSV into a PPRRScore race directory (the race-scoring software used by PPRR). Distributed via jDeploy as native installers.

## Commands

Requires JDK 21 and Maven.

- Run the app: `mvn clean javafx:run` (this is also what NetBeans' Run action does, see `nbactions.xml`)
- Build: `mvn -B package` — produces `target/PPRRRegDownloader-1.0.jar` and the shaded `target/PPRRRegDownloader-1.0-uber.jar`. The uber jar is what jDeploy packages (`package.json` → `jdeploy.jar`).
- There are no tests (`src/test/java` is empty) and no linter configured.

Release: publishing a GitHub release triggers `.github/workflows/jdeploy.yml`, which builds with Maven and runs jDeploy to create installer bundles.

## Architecture

Almost all logic lives in one class, `src/main/java/org/pprrun/pprrregdownloader/PPRRRegDownloader.java`. `UserPrefs.java` is a singleton over `java.util.prefs` (node `PPRRRegDownloader`) that stores the last PPRRScore dir and RSU credentials: API key type (`V1`/`V2`), API key/secret, and API Caller Registration token/secret (the secrets are only hex-obfuscated). On wizard Finish it also deletes the legacy `rsuLoginType`/`rsuUsername`/`RSUPassword` prefs left over from the removed username/password login.

Flow:
1. `start()` builds the main window (registration table with regex search, "Refresh from RSU", "Save to AllReg") and immediately opens the setup wizard.
2. `showSetupWizard()` is a 5-page ControlsFX `Wizard`. State accumulates in a local `setupData` JSONObject:
   - **Page 1** – pick the PPRRScore race dir. Valid when `<dir>/config/` contains a `*FieldList.txt`, which `parsePPRRScoreFieldList()` parses (`BasicInfo`, `RegFields`, `Division` sections) and derives `EventDate` (`Year` + `RaceDay`) and `RegFile` (`<Year><Abbrev>AllRegistrations.csv`). On exit, loads any existing `<dir>/Config/rsuDownloader.json` to prefill the later pages.
   - **Page 2** – RSU API credentials: key type dropdown (V1 legacy or V2), API key/secret, plus the API Caller Registration token/secret (with a link to https://runsignup.com/API/Register). RSU removed `/Rest/login`, so there is no username/password option. Validated by listing races on the event date.
   - **Page 3** – list races on the event date, choose one; resolves `race_id` and `race_event_days_id`.
   - **Page 4** – map each RSU event on that date to a PPRRScore division (or `IGNORE`) → `event_mapping`. Also captures the race's custom questions.
   - **Page 5** – map each PPRRScore `RegFields` column to an RSU attribute, a question's text, or `BLANK` → `fieldlist_mapping`.
3. On Finish: credentials and dir go to `UserPrefs`; the mapping is saved to `<dir>/Config/rsuDownloader.json`; everything is copied into the static `mainConfig` JSONObject, which is the runtime config for the rest of the app. The city-typo map is built (hardcoded Colorado Springs variants plus `CityNames.txt` from two directories above the race dir, read as windows-1252). Then table columns are set up and `downloadReg()` runs.
4. Every RSU call is a GET built with `rsuGet(url, RsuCredentials)`, which sends the key as `api_key`/`api_secret` GET params (V1) or the `rsu_api_key` GET param + `X-RSU-API-SECRET` header (V2), plus `rsu_api_reg` and the `X-RSU-API-REG-SECRET` header, against `RSU_API_BASE` (`https://api.runsignup.com/Rest`; RSU stops serving the API from `runsignup.com` on 2027-01-01, when API caller registration also becomes mandatory). Credentials live under the keys `rsuApiKeyType`, `rsuApiKey`, `rsuApiSecret`, `rsuApiReg`, `rsuApiRegSecret` in `setupData`/`mainConfig`. All requests share one `RSU_HTTP` client (15s connect timeout, 90s per request). RSU's API contract caps callers at 2 concurrent calls; keep the app at one. The wizard caches the `/races` list fetched by Validate (reused by page 3) and the `/race/{id}` details (page 4), so Back/Next doesn't re-fetch.
5. `downloadReg()` runs on a virtual thread, pages `/Rest/race/{id}/participants` (`RSU_PAGE_SIZE` = 1000 per page) for each non-ignored event, maps each participant with `toRegistration()` (the `switch` on source names), and adds each page via one `Platform.runLater`. Requests go through `rsuSend()`: at most 3 attempts, retrying only network errors, 429 and 5xx. Any final failure aborts the whole download with an error alert; never let a failure path retry the same page unbounded. Only one download runs at a time: a generation counter stops older threads, and the Refresh/Save buttons are disabled while `downloading` is true. Names and cities go through cleanup helpers (`titleCase`, `normalizeCities`, `fixGender`, `fixDOB`).
6. `saveRegToFile()` writes `<PPRRScoreDir>/Regs/<RegFile>` as a CSV: header from `fieldlist`, commas in values replaced with spaces, accents stripped, final encoding Cp1252 (PPRRScore is a Windows tool).

To add a new built-in RSU attribute, update all three places that must agree: the default mappings in `showSetupWizard()`, the `rsuAttributesList` on page 5, and the `switch` in `toRegistration()`. Any source name not in the `switch` is treated as a question text and matched against `question_responses`.

## Gotchas

- The PPRRScore config dir is always referenced as lowercase `/config/`. Keep it that way: mixed casing works on macOS/Windows but breaks on case-sensitive filesystems (Linux).
- JavaFX + ControlsFX need `--add-opens javafx.graphics/javafx.scene=org.controlsfx.controls`. It is set in both `pom.xml` (javafx-maven-plugin) and `package.json` (jDeploy args); change both together.
- The app is a JPMS module (`module-info.java`): a new dependency needs a matching `requires`.
- Logging is logback (`src/main/resources/logback.xml`): `org.pprrun` logs at TRACE, to the console and to `${java.io.tmpdir}PPRRRegDownloader.log`.
- `dependency-reduced-pom.xml` is generated by the shade plugin; don't edit it by hand.
