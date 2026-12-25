---
name: android-app-pipeline
description: Create or modify Android apps, publish them to a GitHub repository, build APKs with GitHub Actions, and optionally multipart-upload the APK to a user-provided server. Use when asked to build an Android app end to end or automate APK delivery.
---

# Android app to APK delivery

Use this skill for Android apps of any kind, including media players, utilities,
and other user-requested app types. Implement the app itself; do not limit the
work to creating a build workflow.

## Required end-to-end execution contract

Treat an Android app request using this skill as an execution task, not a request
for a plan or a suggested patch. Carry the work through the actual repository and
the remote build unless the user explicitly asks to stop earlier.

Do not claim a deliverable exists based on intended edits, a plan, or checks of
only XML/YAML. Before saying the app was created, verify its real source files
and app entry point exist in the current worktree. Before saying it was added to
GitHub, verify the intended commit is on the intended remote branch. Before
saying an APK was built, verify the exact Actions run succeeded and an APK
artifact exists. Before saying upload succeeded, verify the upload step returned
success. If any gate is blocked, report exactly what exists and what remains.

## 1. Establish the target

- Inspect the current project and working-tree changes before editing.
- Clarify the app's purpose and important behavior when they are not specified.
- Determine whether to extend an existing Android app or create a standalone one.
- Before creating a repository, establish its owner, name, and visibility. Never
  assume a repository-creation failure means the user's account lacks permission:
  distinguish the active session/App authorization from the user's permissions.
- For APK upload, use the endpoint and HTTP method the user specifies. The
  previously provided default endpoint is
  `http://204.152.198.3:18080/upload`; use it only when the user asks to reuse
  their upload destination or has not provided a replacement. The required
  multipart field is `file`.
- Ask before making a materially different choice. Do not overwrite unrelated
  files, existing applications, branches, or repositories.

## 2. Implement and validate the Android project

- Follow the project's existing language, architecture, package names, SDK, and
  dependency patterns where possible.
- For a standalone project, make it independently buildable from its repository
  root and include the Gradle settings, plugin versions, Android module, manifest,
  resources, and concise build instructions.
- Keep credentials out of source, workflow files, command output, and commits.
- Run the smallest relevant tests or checks available. Validate Android XML and
  workflow YAML when a local Android SDK/build is unavailable; report that
  limitation rather than claiming a local APK build succeeded. Lack of a local
  SDK is not a reason to skip publishing and running the remote Actions build.
- After implementation, inspect `git status --short` and the actual added or
  modified source/config/resource files. Verify the app module, launcher
  manifest/activity, requested feature implementation, and requested bundled
  assets (for example, an OBJ model under the app's assets/resources) are
  present. Run applicable tests and `git diff --check`.
- Preserve unrelated user changes; stage only files belonging to this task.

## 3. Publish to GitHub safely

- Check `gh auth status`, the current branch/remotes, and the target repository
  before any GitHub write.
- If the user asked to work in/publish to the current repository as part of this
  app-to-APK workflow, commit and push the verified implementation and workflow
  to that repository's intended branch unless the user explicitly says not to.
  Do not stop after creating untracked/local files or merely describing the
  changes.
- If the requested new repository does not exist, attempt creation only after
  the user has specified its name and visibility. If the session token or GitHub
  App is denied, stop and explain that the session lacks that authorization;
  ask the user to create/authorize the repository, then continue.
- For a newly created app repository, publish the complete standalone Android
  project, not only a nested module that depends on another repository.
- Review staged paths and secrets before committing. Use a descriptive commit
  and the required Copilot co-author trailer. Push only the intended branch and
  verify the remote commit SHA matches the local commit. If commit/push is
  blocked, state that the changes are only local and do not imply GitHub contains
  them.

## 4. Add the APK GitHub Actions workflow

- Add a workflow triggered by pushes to `main`/`master` and `workflow_dispatch`.
- Use the known-good Android toolchain: JDK 17, Gradle 8.7, Android SDK 34, and
  Build Tools 34.0.0. The `android-actions/setup-android@v3` action's `packages`
  input should only install `platform-tools`; install API/build-tools explicitly
  with `sdkmanager "platforms;android-34" "build-tools;34.0.0"`. Do not ask the
  action to install the removed `tools` package or pass multiple package names
  as a newline-delimited value.
- Run `gradle assembleDebug --stacktrace` and upload
  `app/build/outputs/apk/debug/*.apk` using `actions/upload-artifact@v4`.
- Preserve a working existing workflow unless a required change or a verified
  failure calls for an update.
- Ensure the workflow builds the actual app module and uploads a non-empty APK
  artifact. Do not treat successful YAML parsing as proof that Android builds.

## 5.  upload the APK to the user's server

keep the GitHub artifact upload and add
a later upload step. Send an HTTP POST using multipart form data, with the APK
in the `file` field.

The configured upload endpoint is:

```text
http://204.152.198.3:18080/upload
```

Use exactly this HTTP POST contract:

- Method: `POST`
- URL: `http://204.152.198.3:18080/upload`
- Content-Type: `multipart/form-data` (let `curl` generate the boundary)
- Form field name: `file`
- Field value: the generated APK file

For example:

```yaml
- name: Upload APK to provided server
  run: >-
    curl --fail-with-body --silent --show-error --max-time 120 --request POST
    --form "file=@app/build/outputs/apk/debug/app-debug.apk;type=application/vnd.android.package-archive"
    "http://204.152.198.3:18080/upload"
```

- Do not set a manual `Content-Type: multipart/form-data` header. A manual
  header omits the required multipart boundary. `--form` or `-F` creates the
  correct header and boundary, and the `-X POST`/`--request POST` explicitly
  selects the HTTP method.
- Use this exact endpoint for this upload destination unless the user gives a
  replacement endpoint for the current task.
- Do not invent authentication. If credentials are required, ask for the secret
  name/value mechanism and store credentials as GitHub Actions secrets, never
  inline in YAML. Treat plain HTTP as unencrypted and tell the user when relevant.
- Preserve the server's response in the Actions log so it can be reported. Do not
  claim upload success based only on an APK build or artifact upload.
- If the server returns no download URL, say so explicitly and provide the
  GitHub Actions artifact link instead. A response such as `{"count":1}` confirms
  an upload only if the upload step succeeded; it is not itself a download link.
- A failed upload should fail the workflow visibly after the artifact is saved.
  Inspect logs, diagnose, and retry only when safe; never report a successful
  upload without a successful response from the configured endpoint.

  The compiled APK file must use the repository name as its filename. Automatically retrieve the repository name from the GitHub Actions context and use it as the APK filename, keeping the .apk extension.

## 6. Verify and hand off

- After pushing, look up Actions runs for the exact pushed commit SHA and target
  workflow. If a push-triggered run was not created, explicitly dispatch the
  workflow on the intended branch when supported; do not assume a push started
  a build.
- Wait for that exact run to reach a terminal state (for example, with
  `gh run watch <run-id> --repo <owner>/<repo> --exit-status`). A queued or
  in-progress run is not completion.
- If build or upload fails, inspect failed-step logs, make a focused correction,
  push it, and verify a fresh run.
- On build success, inspect the run's artifacts through the Actions API/CLI and
  verify the expected APK artifact exists, is not expired, and has non-zero
  size. When practical, download the artifact and verify it contains the APK.
- Completion checklist: (1) requested app source and assets exist in the
  repository, (2) intended commit is pushed to the intended branch, (3) the
  Actions run for that commit completed successfully, and (4) the APK artifact
  exists. Also verify the upload step if server delivery was requested. Do not
  declare end-to-end completion while any applicable item is unchecked.
- Report the repository, commit, build/upload result, actual server response,
  and a verified download URL if one exists. Otherwise link the artifact in the
  successful Actions run. State clearly when GitHub or server permissions block
  completion.
