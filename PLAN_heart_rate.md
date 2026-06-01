# Plan: Heart Rate Display via Samsung Health Data SDK (Option A)

Show the current heart rate (from Galaxy Watch via Samsung Health) on the controls panel.
Polling-based — reads the latest stored value every few seconds. No watch app needed.

---

## How It Works

Samsung Health continuously receives heart rate data from the Galaxy Watch and stores it locally
on the phone. This plan reads the most recent entry from that local database on a timer.
No live stream, no Wear OS companion app — just periodic polling of Samsung Health's on-device store.

---

## Prerequisites

1. **Samsung developer account** — free registration at https://developer.samsung.com
2. **Download the SDK AAR** from https://developer.samsung.com/health/data/overview.html
   - File: `samsung-health-data-x.x.x.aar` (latest as of mid-2025 is 1.5.x)
   - This is a local AAR — it is NOT on Maven Central
3. **Samsung Health app** installed and running on the phone (already is)
4. **Galaxy Watch paired and syncing** during workout (already is)
5. **Minimum Android 10 (API 29)** — the Samsung Health Data SDK requires it.
   LyricDeck currently targets minSdk 26, so `minSdk` must be bumped to 29 in `app/build.gradle.kts`

---

## Step-by-Step Implementation

### Step 1 — Add the SDK to the project

1. Create the `app/libs/` directory
2. Copy `samsung-health-data-x.x.x.aar` into `app/libs/`
3. In `app/build.gradle.kts`, add to the `dependencies` block:
   ```kotlin
   implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar"))))
   ```
4. Sync Gradle

### Step 2 — Add permissions to AndroidManifest.xml

Samsung Health uses its own permission system (not Android runtime permissions).
Declare the intent to read heart rate in the manifest:

```xml
<queries>
    <package android:name="com.sec.android.app.shealth" />
</queries>
```

No `<uses-permission>` entry needed — the SDK handles permission dialogs itself
through its own `HealthDataStore` permission API at runtime.

### Step 3 — Create HeartRateRepository

New file: `app/src/main/java/com/voidpp/lyricdeck/health/HeartRateRepository.kt`

Responsibilities:
- Connect to `HealthDataStore` (Samsung Health's local database)
- Check / request read permission for `HealthConstants.HeartRate.HEALTH_DATA_TYPE`
- On a 5-second polling coroutine, query the latest heart rate entry from the last 10 minutes
- Expose a `StateFlow<Int?>` (null = not available / no permission / no recent reading)

Skeleton:
```kotlin
class HeartRateRepository(private val context: Context) {
    private val _heartRate = MutableStateFlow<Int?>(null)
    val heartRate: StateFlow<Int?> = _heartRate

    private lateinit var store: HealthDataStore
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun connect() {
        store = HealthDataStore(context, connectionListener)
        store.connectService()
    }

    fun disconnect() {
        store.disconnectService()
        scope.cancel()
    }

    private val connectionListener = object : HealthDataStore.ConnectionListener {
        override fun onConnected() {
            requestPermissionIfNeeded()
        }
        override fun onConnectionFailed(error: HealthConnectionErrorResult) { /* handle */ }
        override fun onDisconnected() { /* handle */ }
    }

    private fun requestPermissionIfNeeded() {
        val pmsManager = HealthPermissionManager(store)
        val required = setOf(
            HealthPermissionManager.PermissionKey(
                HealthConstants.HeartRate.HEALTH_DATA_TYPE,
                HealthPermissionManager.PermissionType.READ
            )
        )
        if (!pmsManager.isPermissionAcquired(required)) {
            // Launch Samsung Health permission dialog
            // Must be triggered from an Activity context
        } else {
            startPolling()
        }
    }

    private fun startPolling() {
        scope.launch {
            while (isActive) {
                _heartRate.value = queryLatestHeartRate()
                delay(5_000)
            }
        }
    }

    private fun queryLatestHeartRate(): Int? {
        // Query HealthConstants.HeartRate.HEALTH_DATA_TYPE
        // Filter: last 10 minutes, order by time DESC, limit 1
        // Return HeartRate.HEART_RATE value as Int, or null if empty
    }
}
```

### Step 4 — Wire into MainViewModel

```kotlin
private val heartRateRepository = HeartRateRepository(application)
```

- Call `heartRateRepository.connect()` in `init {}`
- Call `heartRateRepository.disconnect()` in `onCleared()`
- Observe `heartRateRepository.heartRate` and pipe it into `UiState`:
  ```kotlin
  data class UiState(
      ...
      val heartRateBpm: Int? = null,
  )
  ```

### Step 5 — Permission request from Activity

Samsung Health's permission dialog must be triggered from an Activity.
In `MainActivity`, after the notification listener permission is granted,
call a new `viewModel.requestHealthPermission(activity)` method that
delegates to `HeartRateRepository`.

Pattern:
```kotlin
// In MainActivity.kt, after hasPermission check passes:
LaunchedEffect(hasPermission) {
    if (hasPermission) viewModel.requestHealthPermission(this@MainActivity)
}
```

### Step 6 — Display in ControlsPanel

Add a heart rate widget to `ControlsPanel.kt`.
Suggested placement: above the progress slider, centered.

```
        ♥  72 bpm
  ──────────────────
  [progress slider]
```

Show `"-- bpm"` when `heartRateBpm` is null (no data / not connected).
Animate the value change with a simple crossfade.

---

## Data Flow Summary

```
Galaxy Watch
    │  BLE / Galaxy wearable protocol
    ▼
Samsung Health app (background, always running)
    │  stores readings to local DB
    ▼
HeartRateRepository.queryLatestHeartRate()   ← polls every 5s
    │  StateFlow<Int?>
    ▼
MainViewModel  →  UiState.heartRateBpm
    │
    ▼
ControlsPanel  →  "72 bpm" display
```

---

## Files to Create / Modify

| Action | File |
|---|---|
| **Create** | `app/src/main/java/com/voidpp/lyricdeck/health/HeartRateRepository.kt` |
| **Modify** | `app/src/main/java/com/voidpp/lyricdeck/MainViewModel.kt` — add repo + UiState field |
| **Modify** | `app/src/main/java/com/voidpp/lyricdeck/MainActivity.kt` — health permission trigger |
| **Modify** | `app/src/main/java/com/voidpp/lyricdeck/ui/ControlsPanel.kt` — BPM display widget |
| **Modify** | `app/src/main/AndroidManifest.xml` — add `<queries>` block |
| **Modify** | `app/build.gradle.kts` — add AAR dependency, bump minSdk to 29 |
| **Add file** | `app/libs/samsung-health-data-x.x.x.aar` — manually downloaded |

---

## Caveats & Edge Cases

- **No workout active**: Samsung Health may not have a recent reading (>10 min old). Show `--` rather than a stale value — filter out readings older than 10 minutes.
- **Permission denied**: Samsung Health shows its own permission dialog. If denied, `heartRateBpm` stays null — show `--` silently, no crash.
- **Samsung Health not installed**: `HealthDataStore` connection will fail. Catch `HealthConnectionErrorResult` and disable the feature gracefully.
- **minSdk bump to 29**: Affects devices running Android 9 or below. Given Galaxy Watch 8 requires a fairly recent phone, this is unlikely to matter in practice.
- **SDK is not on Maven**: The AAR must be committed to the repo or documented clearly, since it can't be fetched automatically by Gradle.

---

## References

- [Samsung Health Data SDK overview](https://developer.samsung.com/health/data/overview.html)
- [Data permission guide](https://developer.samsung.com/health/data/guide/features/data-permission.html)
- [HeartRateType API reference](https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-heart-rate-type/index.html)
- [Transfer heart rate from Galaxy Watch to phone (codelab)](https://developer.samsung.com/codelab/health/heart-rate-data-transfer.html)
