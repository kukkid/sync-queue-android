# sync-queue-android

An offline-first sync queue for Room-backed Android apps.

## What it does

`sync-queue-android` gives you a durable FIFO queue stored in Room. You enqueue work while the
device is offline, then call `flush()` whenever connectivity returns or a background worker runs.
Every operation is:

- persisted before dispatch, so process death does not drop pending work;
- replayed in creation order in bounded batches;
- retried with a pluggable backoff policy, up to a configurable attempt limit;
- marked `COMPLETED` or `FAILED` so you can inspect or prune it later.

## Why

Most apps hand-roll an offline queue with an in-memory list and a `SharedPreferences` flag. This
module keeps the queue atomic, observable, and testable: a single `pending_operations` table, a
`PendingOperationDao`, and a small `SyncQueue` coordinator with injected clock, dispatcher, and
backoff policy.

## Install

The module targets Android `minSdk 23` (Room 2.6.1, Kotlin 2.0, Java 17). Copy the `syncqueue`
module into your project, include it in `settings.gradle.kts`:

```kotlin
include(":syncqueue")
```

then depend on it from your app module:

```kotlin
implementation(project(":syncqueue"))
```

### minSdk notes

- `minSdk 23` is required for the Room version used here; lower API levels need an older Room and
  Java 8 desugaring.
- Operations are persisted with `suspend` DAO calls, so call `enqueue` and `flush` from a
  coroutine scope tied to your sync worker.

## Usage

```kotlin
val queue = SyncQueue(
    dao = database.pendingOperationDao(),
    config = SyncQueueConfig(
        batchSize = 20,
        maxAttempts = 5,
    ),
    dispatch = { operation ->
        api.replay(operation.type, operation.payload)
    },
    backoffPolicy = ExponentialBackoffPolicy(
        baseDelayMillis = 2_000L,
        maxDelayMillis = 15 * 60_000L,
        jitterRatio = 0.2,
    ),
)

// While offline:
queue.enqueue(type = "note:create", payload = noteJson)

// On connectivity change or from a WorkManager worker:
val attempted = queue.flush()
```

`SyncQueue` accepts any `BackoffPolicy`: return a delay in milliseconds for a one-based attempt
number. `ExponentialBackoffPolicy` doubles the base delay per attempt, caps it at
`maxDelayMillis`, and applies symmetric jitter clipped so retries never exceed the cap.

## Layout

```
syncqueue/
  build.gradle.kts
  src/main/kotlin/dev/kukkid/syncqueue/
    PendingOperation.kt          Room entity, enum converters, and DAO
    SyncQueueConfig.kt           batch size and attempt limit
    SyncQueue.kt                 enqueue and batch flush coordinator
    backoff/BackoffPolicy.kt     policy interface and exponential jittered policy
  src/test/kotlin/               JVM unit tests for pure-Kotlin logic
settings.gradle.kts
LICENSE
```

## Screenshots

This module is headless and ships no UI, so there are no screenshots to include. The sample
above is the complete integration surface; any debug screen belongs to the host app.

## License

MIT
