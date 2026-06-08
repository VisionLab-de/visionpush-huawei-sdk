# Publishing the VisionPush Huawei (HMS) SDK

Coordinates: `de.visionlab:visionpush-huawei:1.0.0` (set in `build.gradle.kts`).
The module is an HMS Push Kit transport that sits on top of the core
`de.visionlab:visionpush-android` SDK (declared as `api`, so consumers get the
full VisionPush surface).

> **Status: Beta.** Consider publishing under a pre-release version
> (`1.0.0-beta.1`) until the SDK has tests + a CI release — see
> [../MATURITY.md](../MATURITY.md).

## A) JitPack (no account, instant — recommended first)

Like the Android SDK, the simplest channel needs nothing but a public repo + a
git tag. Push this module to a public mirror, tag it `1.0.0`, then trigger the
first build at <https://jitpack.io>. Consumers:

```kotlin
repositories {
    maven("https://jitpack.io")
    maven("https://developer.huawei.com/repo/")   // HMS Push Kit artifacts
}
dependencies {
    implementation("com.github.VisionLab-de:visionpush-huawei-sdk:1.0.0")
}
```

## B) GitHub Packages (already wired in `build.gradle.kts`)

The `GitHubPackages` Maven repo is configured at
`https://maven.pkg.github.com/visionlab-de/visionpush`. Publish with:

```bash
export GITHUB_ACTOR=<your-github-username>
export GITHUB_TOKEN=<a PAT with write:packages>     # never commit this
./gradlew :huawei:publishReleasePublicationToGitHubPackagesRepository
```

(Or set `gpr.user` / `gpr.token` in `~/.gradle/gradle.properties` instead of the
env vars.) Consumers must authenticate to GitHub Packages to resolve it:

```kotlin
repositories {
    maven {
        url = uri("https://maven.pkg.github.com/visionlab-de/visionpush")
        credentials {
            username = providers.gradleProperty("gpr.user").get()
            password = providers.gradleProperty("gpr.token").get()   // read:packages PAT
        }
    }
    maven("https://developer.huawei.com/repo/")
}
dependencies { implementation("de.visionlab:visionpush-huawei:1.0.0") }
```

GitHub Packages always requires auth even for public packages — JitPack (A) is
friendlier for open consumers.

## C) Maven Central (the GA target)

The core Android SDK already publishes to Maven Central via the
`com.vanniktech.maven.publish` plugin (see
[../android/PUBLISHING.md](../android/PUBLISHING.md)). To give the Huawei module
the same friction-free, auth-free coordinate, port that setup here:

1. Apply `com.vanniktech.maven.publish` in `huawei/build.gradle.kts` (replacing
   the hand-rolled `publishing { }` block) with the same `de.visionlab`
   namespace + GPG signing.
2. Reuse the Sonatype Central account, verified namespace and GPG key from the
   Android setup — no new account needed.
3. `./gradlew :huawei:publishAndReleaseToMavenCentral`.

This is part of the SDK's path to **production-ready** (see
[../MATURITY.md](../MATURITY.md)), together with a unit-test suite and a
`huawei` job in
[`.github/workflows/sdk-release.yml`](../../.github/workflows/sdk-release.yml).

## Consumer setup recap

A host app targeting Huawei devices needs an AppGallery Connect
`agconnect-services.json` and the Huawei Maven repo
(`https://developer.huawei.com/repo/`). The transport overrides the token
provider, so Firebase is never invoked on HMS devices even though it is on the
runtime classpath transitively. See [README.md](README.md) for app wiring.
