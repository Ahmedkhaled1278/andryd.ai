# Implementation status — v0.8.0

## Added in this increment
- Added a sequential in-app task queue. Users can submit multiple prompts without waiting for each response; one task runs at a time and the queue is capped at 20 active tasks.
- Added task states (queued, running, succeeded, failed, cancelled), queued-task cancellation, and clearing completed task entries from the UI.
- Each queued task captures its conversation context at submission time to avoid later queued prompts being duplicated into earlier model requests.
- Conversation clearing is blocked while queued or running work exists, preventing a running response from repopulating a just-cleared conversation.
- Added `workspace_compare`: bounded read-only line comparison for two UTF-8 workspace files (maximum 64 KB and 200 lines per file). It is explicitly not represented as a Git-compatible diff.
- Added `workspace_project_audit`: bounded static project inventory covering source-file counts, likely test files, common build manifests, Gradle Wrapper presence, Android manifest permissions/exported markers, and TODO/FIXME markers.
- Static audit excludes common generated/vendor directories and rejects discovered files whose canonical path escapes the private workspace.
- Added JVM tests for comparison output, identical-file detection, and static project-audit reporting.
- Updated Android version metadata to 0.8.0 / versionCode 10.

## Existing capabilities retained
- Private app-internal workspace and allowlisted local tools for notes, calculator, file listing/tree/read/write/copy/move/delete, ZIP create/extract, text search, file metadata/SHA-256, and exact single-occurrence replacement.
- Sensitive file operations continue to require explicit confirmation from the original user prompt.

## Task queue limitations
- The queue is in-memory and belongs to the current ViewModel process; pending tasks do not survive process death or force-stop.
- Tasks execute sequentially in the foreground app scope. This is not Android WorkManager background scheduling, and it does not promise execution after the app is closed.
- Cancelling is supported only before a task starts. Running network requests are not forcibly interrupted by the queue UI.

## Explicitly not implemented
- No Git client or repository network operations.
- No shell, Python/Java/Kotlin execution, Gradle build runner, Android SDK, APK inspection/signing, or arbitrary code execution.
- No web-search adapter, additional AI-provider adapter, voice/image/PDF parsing, or interactive approval dialog.
- The new project audit is static inventory only; it does not compile code, run tests, or certify security.

## Verification
- The extracted `FileWorkspace` implementation compiled with the available Kotlin compiler and passed a runtime smoke check for file comparison and project audit.
- The full Android Gradle build and repository JUnit/instrumentation suites are NOT VERIFIED: no Gradle executable/wrapper or Android SDK is available in this environment.
- No APK is claimed as built.


## تحديث الإصدار 0.8.1

### تمت إضافته في المصدر
- أدوات محلية: التحقق من JSON وتنسيقه، إحصاءات النص، SHA-256 للنص، Base64، URL encoding/decoding، الوقت المحلي، UUID v4.
- أدوار توجيه إضافية: مراجعة الكود، هندسة الاختبارات، تدقيق الأمان، تحليل البيانات، والتوثيق.
- لا تتطلب الأدوات الجديدة صلاحيات Android إضافية، وتطبق حدود حجم للمدخلات.

### ما زال غير متاح
- البحث المباشر على الويب، Git، تشغيل shell أو لغات برمجة، Gradle/Android SDK build، فحص/توقيع APK، موصلات صور/PDF/صوت، ومزودات AI متعددة مستقلة.
- لا توجد واجهة موافقة تفاعلية منفصلة قبل كل عملية حساسة؛ لا تعتبر صيغة نصية في الطلب بديلاً عن واجهة تأكيد موثوقة.
- لا يوجد تنفيذ أو اختبار Android كامل موثق لهذا التحديث حتى الآن.
