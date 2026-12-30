# Security & privacy

QuietFeed builds a modified Android app locally. It is independent of Google, YouTube and Morphe. Its output has your local signature. The original installation can stay in place.

## What the builder checks

- The input is a flat, size-limited ZIP or a set of APKs read from one authorized device. The package, version, split names and signing certificates must match the pinned build. See [Google asset links](https://www.youtube.com/.well-known/assetlinks.json).
- All four upstream assets have pinned SHA-256 values in [tools.json](tools.json). MicroG also needs the expected package name and [publisher certificate](https://github.com/MorpheApp/morphe-microg/tree/8.0.2).
- It checks the patch report, signed package name, signature, ZIP integrity, alignment, provider collisions, additional Android permissions and arm64 native library contents against the source split. Added request-to-uninstall permission is removed from the video client.
- For an independent signature check, run `apksigner verify --verbose --print-certs out/02-QuietFeed.apk` and compare the certificate SHA-256 against your own trusted build record. See [Android tools](https://developer.android.com/tools/apksigner).

## What remains trusted

A hash identifies one release. It cannot prove a binary safe. Java tools and patch bundles execute with your local privileges. Use a disposable build environment without credentials. The builder does not upload APKs or use a signing server. Upstream tools can check for updates. You can disconnect networking after fetching tools.

The default companion is upstream **Morphe MicroG 8.0.2**. It handles Google login and holds account credentials in token form. The video client's optional remote authentication setting defaults to off. This does **not** limit MicroG to YouTube. The [source policy experiment](experimental/) is excluded from normal builds. The entire dependency chain and native code have not been independently audited.

Try playback signed out. For testing, use a separate account. Keep two-step verification and Play Protect on. Do not grant MicroG permission to install packages. Review its Privacy settings before signing in. Turn off automatic trust and account visibility if compatible with your setup. Avoid sharing logs, which may contain account names.

## Local data

Keep both files in `~/.quietfeed/` private. They are the keystore and its password, stored together for local repeat builds. Use an encrypted disk and a private backup. A lost key prevents in-place updates. Do not share APKs, exported settings, keys or reports containing local details. Turn USB debugging off again when done.

To roll back, remove your locally built video client. Remove MicroG only if no other app uses it. Restore the original app's link preferences. If you signed in, review [Google sessions](https://myaccount.google.com/device-activity) and sign out of unwanted sessions.

For a security problem, use private vulnerability reporting if available. Otherwise open a minimal issue asking for a private channel without disclosing sensitive details.
