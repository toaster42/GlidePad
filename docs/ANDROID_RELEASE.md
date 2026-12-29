# Preparing an Android release

## Preview a candidate

Use Python 3.11 or later and a checkout with the full history and tags. Generate notes for the published base tag and full candidate commit.

```powershell
$candidate = git rev-parse HEAD
python -B tools/release_preflight.py notes --base v0.2.0 --candidate $candidate --output release-notes.md
```

The **Build and Release Android APK** workflow also accepts a manual dispatch with `base` and `candidate` inputs. It uploads the Markdown as `glidepad-release-preview` with read-only repository permissions. The preview uses first-parent history for merged changes, links tracked specs, and lists commits without PR metadata separately.

The Git tag names the release. Android uses its package identifier and signing certificate to identify an installed app, and `versionCode` to order updates. `versionName` is a display string. Review the APK version fields separately from the release tag.

## Check the APK before tagging

Build the candidate from the same commit as the notes using the release key in a trusted environment. The Android SDK Build Tools must provide `apksigner` and `aapt2`. Pass their explicit paths with `--apksigner` and `--aapt2` if they are outside PATH.

```powershell
python -B tools/release_preflight.py verify --candidate $candidate `
  --apk app/build/outputs/apk/release/app-release.apk `
  --notes release-notes.md --baseline factory/releases/android-upgrade-baseline.json `
  --evidence release-evidence.json
```

The command verifies the signature and reports the APK SHA-256, signer fingerprint, package and Android versions. The release requires the published package and signer, an increased versionCode, and the same version fields as the candidate commit. Keep the approved preview together with its evidence and APK.

## Published baseline and signing

The tracked [upgrade baseline](../factory/releases/android-upgrade-baseline.json) identifies the latest published APK. Before updating it for a subsequent release, obtain the latest published APK, compare its SHA-256 to the release asset digest, run `apksigner verify --print-certs`, and read package/version metadata with `aapt2 dump badging`. Record the observed values in a reviewed commit. The publish job checks that the baseline tag matches the latest GitHub release.

The initial baseline uses the v0.2.0 APK. Its signer differs from v0.1.1, as recorded in the [v0.2.0 release record](../factory/releases/v0.2.0.md). A different signer in the next APK is an upgrade blocker. Resolve signing continuity with the maintainer before tagging. Treat any clean-install or key migration plan as a separate release decision.

Tag publication requires the existing repository secrets `KEYSTORE_BASE64`, `STORE_PASSWORD` and `KEY_PASSWORD`. The existing release configuration uses the `upload` alias. Keep key material and passwords out of the repository and logs. The release job has no temporary-key fallback. It verifies the APK and notes before packaging them, and the publish job checks their hashes and current tag target before creating the release.
