[![](https://jitpack.io/v/AyanTech/versioncontrol.svg)](https://jitpack.io/#AyanTech/versioncontrol)

# AyanTech Version Control SDK for Android

An Android SDK for managing application version checking, automatic/manual updates, direct APK downloading and installation, market store redirection, and app sharing across Android applications.

---

## 📦 Adding the SDK to Your Project

### 1. Configure Repositories

Add JitPack in your `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

### 2. Add Dependency

Add the SDK dependency to your app module's `build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.github.ayantech:versioncontrol:LAST_VERSION")
}
```

### 3. Permissions

Ensure internet permission is declared in your `AndroidManifest.xml`:

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

---

## 🚀 How to Use

### 1. Check for New Version

```kotlin
VersionControlCore.getInstance("BASE_URL", lifecycleScope)
    .setApplicationName("myApplicationName")
    .setCategoryName("market")
    .checkForNewVersion(activity)
```

### 2. Custom Typeface (Optional)

Apply a custom font to the version control update dialog:

```kotlin
val customTypeface = Typeface.createFromAsset(assets, "fonts/my_custom_font.ttf")

VersionControlCore.getInstance("BASE_URL", lifecycleScope)
    .setApplicationName("myApplicationName")
    .setCategoryName("market")
    .setTypeface(customTypeface)
    .checkForNewVersion(this)
```

### 3. Share Application

Launch the native sharing intent with the application store link:

```kotlin
VersionControlCore.getInstance("BASE_URL", lifecycleScope)
    .setApplicationName("myApplicationName")
    .setCategoryName("market")
    .shareApp(context)
```

### 4. Resolve Colocation Endpoints

The host application must provide both colocation service URLs and must explicitly select the
first service with `colocationPriority: ColocationLane`:

| Priority | First request | Fallback request |
| --- | --- | --- |
| `ColocationLane.IRAN` | Iran (`ColocationType = "Iran1"`) | International |
| `ColocationLane.INTERNATIONAL` | International (`ColocationType = "International"`) | Iran |

There is no default priority. Pass `colocationPriority` explicitly to every
`getApplicationColocationConfig` call. `VersionControlCore.getInstance` and the
shared `VersionControlConfig` do not require or store a priority. When using the
config-based API, pass it separately: `sdk.getApplicationColocationConfig(config,
ColocationLane.INTERNATIONAL)`.

The host app decides the priority; the SDK does not infer it from flavor or
`applicationOrigin`. For example, the app can pass `IRAN` for Cafe Bazaar/Myket and
`INTERNATIONAL` for Play Store. `applicationOrigin` is sent unchanged in both requests.

For each invocation:

1. Validate both service URLs. A missing, null, empty, or blank URL returns an
   `IllegalArgumentException` before any network request.
2. Call the preferred service. A successful status (`G00000` or `s00000`) with at
   least one usable endpoint returns the addresses immediately, without fallback.
3. On a network/HTTP exception, unsuccessful or missing status, null parameters,
   null/empty endpoint list, or a list containing no usable endpoints, call the
   other service once.
4. Return the fallback addresses if valid. If that service also fails or has no
   usable endpoints, return `Result.failure` with the final service's error.
   Server errors preserve the server description when available; missing addresses
   produce `IllegalStateException("Empty endpoint list from lane <lane>")`.

A usable endpoint has a nonblank name and URL (`Name` and `BaseUrl` in the response).
Invalid entries are filtered; a mixed list returns its usable entries. Coroutine
cancellation propagates immediately and does not trigger a fallback.

```kotlin
lifecycleScope.launch {
    val result = VersionControlCore.getInstance(
        "DEFAULT_VERSION_CONTROL_BASE_URL", lifecycleScope
    )
        .setIranBaseUrl("IRAN_1_COLOCATION_BASE_URL")
        .setInternationalBaseUrl("INTERNATIONAL_COLOCATION_BASE_URL")
        .setApplicationName("myApplicationName")
        .setApplicationOrigin("myket")
        .setApplicationVersion(VersionControlCore.getApplicationVersion(this@MainActivity))
        .getApplicationColocationConfig(
            context = this@MainActivity,
            colocationPriority = ColocationLane.IRAN
        )

    result.fold(
        onSuccess = { config ->
            // Use config.endpointList or config.versionControlBaseUrl.
        },
        onFailure = { error ->
            // Both services failed; show or otherwise handle the final error.
        }
    )
}
```

---

## 🛡️ ProGuard / R8 Rules

ProGuard rules are bundled with the library. If custom obfuscation is active, ensure these rules are included:

```proguard
-keep public class ir.ayantech.versioncontrol.** { *; }
-keep class ir.ayantech.versioncontrol.data.remote.dto.** { *; }
-keep class ir.ayantech.versioncontrol.model.** { *; }
-keep class ir.ayantech.versioncontrol.domain.model.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
```
