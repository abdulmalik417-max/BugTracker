# Bug Tracker

Author: Abdulmalik Mohsen

Assignment Activity Unit 3

Application ID: `com.Abdulmalik.bugtracker`

Repository: https://github.com/abdulmalik417-max/BugTracker

## 1. Overview

Bug Tracker is a native Android application for creating, editing, and tracking
software issues. It is offline-first: every change is stored in Room before any
network call, and synchronization with a public REST backend happens in the
background through WorkManager.

## 2. Technology stack

Kotlin, Jetpack Compose, Material 3, Navigation Compose, Room with KSP,
Retrofit, OkHttp, kotlinx.serialization, Kotlin Coroutines and Flow, ViewModel
with StateFlow and `collectAsStateWithLifecycle()`, SavedStateHandle,
WorkManager, and a Gradle version catalog. No dependency-injection framework is
used. `minSdk = 26`; `compileSdk`/`targetSdk = 36`.

## 3. Features mapped to the assignment questions

- **Question 1 — Local and remote data operations:** Room schema, DAO, CRUD,
  repository pattern, Retrofit endpoints, and offline-first synchronization.
- **Question 2 — In-progress submissions and failed synchronization:**
  WorkManager with network constraints, automatic exponential-backoff retries,
  manual retry, transient/permanent error classification, connectivity monitor,
  SavedStateHandle form state, duplicate-submission protection, and unsaved-change
  confirmation.
- **Question 3 — Git version control:** Feature branches, conventional commits,
  `--no-ff` merges, a real hotfix branch, release tags, and GitHub publishing.

## 4. Package structure

```
com.Abdulmalik.bugtracker
├── BugTrackerApp.kt, MainActivity.kt
├── data.local      → IssueEntity, IssueDao, AppDatabase
├── data.remote     → ApiConfig, IssueDto, IssueApi, RetrofitProvider
├── data.repository → IssueRepository
├── sync            → SyncWorker, SyncScheduler, NetworkMonitor
├── ui.theme        → Color, Type, Theme
├── ui.components   → PriorityChip, StatusChip, SyncBadge, EmptyState,
│                      AboutDialog, SyncStatusBar
├── ui.navigation   → AppNavigation
├── ui.list         → IssueListScreen, IssueListViewModel
├── ui.detail       → IssueDetailScreen, IssueDetailViewModel
└── ui.editor       → IssueEditorScreen, IssueEditorViewModel
```

## 5. Architecture

```
UI (Compose screens)
  |
ViewModel (StateFlow / SavedStateHandle)
  |
IssueRepository
  /            \
Room            Retrofit
                  |
              Remote API
```

WorkManager (`SyncWorker`) runs `IssueRepository.sync()` in the background and
observes real `WorkInfo` state. Room remains the single source of truth.

## 6. Offline-first behavior

Create, update, status changes, and deletes are written to Room first. Local
writes never wait for the network. A new issue receives a stable UUID
(`clientIssueId`) that is preserved across edits, retries, and restarts. A
`remoteId` is stored only after the remote record is confirmed. Issues marked
`PENDING_DELETE` are hidden from the visible list until remote deletion is
confirmed.

## 7. Synchronization workflow

1. Push retry-eligible `PENDING_CREATE` records (safe POST with a persisted
   `remoteCreateMayHaveSucceeded` marker).
2. Push `PENDING_UPDATE` records with PUT; recover from HTTP 404/410 by lookup
   and reuse or recreation.
3. Push `PENDING_DELETE` records with DELETE; HTTP 404/410 means the remote
   record is already gone and the local record is removed.
4. Pull remote records, filter by workspace, and insert/update only confirmed
   `SYNCED` records with newer `updatedAt`. Pending local edits are never
   overwritten.

Each issue is processed independently; one failure never blocks another.

## 8. Duplicate recovery limitations

Before an uncertain POST, the app looks up the workspace by `clientIssueId`.
A found record recovers its `remoteId`; a complete lookup with no match allows a
retry; an incomplete or failed lookup keeps the issue pending. The public API
returns a plain array with no pagination metadata, so complete workspace lookup
cannot be guaranteed. The backend does not enforce unique `clientIssueId`
values, so absolute server-side duplicate prevention is **not** claimed.

## 9. Automatic retry rules

`SyncWorker` uses a `NetworkType.CONNECTED` constraint, exponential backoff with
a 15-second initial delay, and a 12-hour (720-minute) periodic schedule.
One-time work named `issue-sync` uses `APPEND_OR_REPLACE` so new requests are
not lost while a worker is active. Each issue has its own `syncAttempts` counter
in Room with a maximum of 5 attempts. Transient failures (IOException, HTTP 408,
429, and 5xx) remain retryable below the limit; permanent failures (other 4xx)
are excluded from automatic retry. A worker returns `Result.retry()` only while
retryable transient failures remain; `Result.success()` only means the worker
run finished, not that every ticket synced.

## 10. Manual retry

Failed issues (`pending` with `syncAttempts >= 5`) can be retried from the status
bar or an inline card action. `IssueRepository.retryFailed()` resets only their
attempt counter and error text; title, description, priority, status,
`clientIssueId`, and `remoteId` are preserved. The scheduler then replaces the
unique work chain with an explicit retry job.

## 11. Lifecycle state preservation

`SavedStateHandle` stores editor title, description, priority, status, edit mode,
existing issue ID, and a stable draft UUID for new issues. It is obtained via
`CreationExtras.createSavedStateHandle()` in the application ViewModel factory.
List search text and status filter are also restored, and `LazyListState` uses a
saveable state holder. Rotation and ordinary activity recreation are supported;
SavedStateHandle does not guarantee restoration after Force Stop, Clear Data, or
uninstall. A dirty form asks for confirmation before discarding, and Save is
disabled while a submission is in progress.

## 12. Error handling

Connectivity, pending, failed, and active-sync states come from real
`NetworkMonitor`, Room counts, and WorkManager `WorkInfo`. Snackbars use a
centralized mapping to friendly English text; stack traces, raw JSON, and
technical exception details are never shown to the user.

## 13. Backend and public-data warning

Backend: `https://api.restful-api.dev/` with workspace key
`bugtracker-unit3-abdulmalik-mohsen`. The documented public limit is 50
requests per day. The service is shared and public: the workspace key is only a
filtering identifier, not authentication, authorization, or privacy. Do not
store passwords, personal data, or sensitive information in issues.

## 14. Delete navigation behavior

Deletion is confirmed in a dialog, then `IssueDetailViewModel` writes the local
delete request through `IssueRepository` and emits a single one-shot
`DeleteEvent`. The detail screen consumes that event once and calls an
idempotent navigation action that pops to the existing `issues` list
destination (`popBackStack("issues", false)`). An issue that disappears from
observation uses the same action, guarded by a `navigatedAway` flag so only one
navigation occurs. No `finish()`, `finishAffinity()`, or launcher intent is
used: the app stays open on the main issue list and can immediately continue
with another issue. Pending remote deletion remains in Room for WorkManager;
if local persistence fails, a snackbar reports the failure and no success is
claimed.

## 15. Backend workspace migration

The active workspace key is `bugtracker-unit3-abdulmalik-mohsen`. The previous
key was `bugtracker-unit3-osama-anwar-mohsen`, but no remote records were found
under it at migration time, so no remote data was modified or deleted. Because
the public API provides no complete paginated workspace listing, full remote
migration could not be guaranteed; new records use the new key only, and any
old records remain untouched in the public workspace. A separate local
database may exist under the old `com.osama.bugtracker` application ID; it was
not uninstalled or destroyed.

## 16. Git workflow

Work was performed on `main` through feature branches and real `--no-ff` merges,
followed by hotfix and release branches. Commits use conventional prefixes
(`feat:`, `fix:`, `chore:`, `docs:`, `refactor:`).

Required branches:

```
feature/room-database
feature/retrofit-remote
feature/issue-repository
feature/issue-ui
hotfix/remote-404-stuck-sync
feature/sync-retry
feature/lifecycle-state
feature/ui-polish-and-errors
release/v1.2
```

Release tags: `v1.0` (initial offline-first release), `v1.1` (missing-remote
hotfix), `v1.2` (reliable sync, lifecycle state, polished UI).

Remote: `https://github.com/abdulmalik417-max/BugTracker.git`

## 17. Build and run

Open the project in Android Studio and run the `app` configuration, or use:

```bash
./gradlew assembleDebug
./gradlew lintDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

Launch on a connected device or emulator:

```powershell
& $Adb shell pm list packages | Select-String "Abdulmalik"
.\gradlew.bat installDebug
& $Adb shell monkey -p com.Abdulmalik.bugtracker 1
```

## 18. Essential Git commands

```bash
git status
git log --oneline --graph --all --decorate
git branch -a
git tag -n
git remote -v
git push -u origin main
git push origin --all
git push origin --tags
```
