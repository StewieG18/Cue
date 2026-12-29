# Cue releases

## Check a download

The [latest GitHub release](https://github.com/StewieG18/Cue/releases/latest) contains **Cue.apk** and **Cue.apk.sha256**. Download both into the same folder. The other ZIP and TAR files contain source code.

To check the file in PowerShell, open that folder and run

```powershell
$expected = ((Get-Content -LiteralPath .\Cue.apk.sha256 -Raw) -split '\s+')[0]
if ((Get-FileHash -LiteralPath .\Cue.apk -Algorithm SHA256).Hash -ne $expected) {
    throw 'The APK checksum does not match.'
}
```

The APK checksum changes with each release. The public signing certificate identifies the publisher across updates. Its SHA-256 fingerprint for Cue 1.0.0 is

```text
6B:A0:17:4D:4F:2A:8C:EC:71:B8:8E:30:2D:87:BE:48:5A:CD:4A:51:E0:E6:53:34:A7:AB:96:A4:A8:92:58:BC
```

Use Android SDK Build Tools to inspect the APK signature.

```sh
apksigner verify --verbose --print-certs Cue.apk
```

The signer digest should match the fingerprint above after removing the colons and ignoring letter case.

## Prepare an update

1. Keep the Android application ID `com.jhouanese.cue` and the existing public signing key. Android uses the signing certificate to [verify updates](https://developer.android.com/studio/publish/app-signing). Store a recoverable backup of the keystore and its password separately outside GitHub. Losing the signing key can prevent future updates.
2. Increase `versionCode` in [app/build.gradle.kts](app/build.gradle.kts) and choose the next `versionName`. Update the README. Cue 1.1.0 has version code 3.
3. Run the unit tests, release lint and optimized build from the project root.

   ```powershell
   .\gradlew.bat :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
   ```

4. In Android Studio, select **Build → Generate Signed Bundle / APK → APK**. Select the **app** module, the existing release keystore and the **release** variant. Keep R8 and resource shrinking enabled. Verify the signature of the resulting APK before distributing it.
5. Rename the signed file to **Cue.apk** and write its checksum in the same folder.

   ```powershell
   $hash = (Get-FileHash -LiteralPath .\Cue.apk -Algorithm SHA256).Hash.ToLowerInvariant()
   "$hash  Cue.apk" | Set-Content -LiteralPath .\Cue.apk.sha256 -Encoding ascii
   ```

6. Test a clean install, then test an upgrade from the previous public release on a separate device or emulator. Confirm tasks survive, reminder actions work, the Today widget loads, and switching themes updates it. Use the [image checklist](README.md#check-a-reference-image-on-a-device), [widget checklist](TODAY-WIDGET.md#test-checklist) and [performance checklist](PERFORMANCE.md#checks-after-installing).
7. Push the tested source commit. Create a GitHub release for that commit, tag it with the version, and attach **Cue.apk** and **Cue.apk.sha256**. Keep those asset names stable for the [latest download link](https://docs.github.com/en/repositories/releasing-projects-on-github/linking-to-releases).
8. Download the published APK from a signed-out browser and verify its checksum against the local signed file.

The repository ignores APKs, build directories and local signing files. Only the signed APK and its public checksum belong in the release assets.
