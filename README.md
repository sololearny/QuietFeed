<p align="center">
  <strong>English</strong> · <a href="README.ru.md">Русский</a> &nbsp; / &nbsp;
  <a href="#phone">Phone preset</a> · <a href="#build">Build locally</a> · <a href="SECURITY.md">Security</a>
</p>

# QuietFeed

**[Download QuietFeed 1.0.0 for Android](https://github.com/sololearny/QuietFeed/raw/main/downloads/QuietFeed-1.0.0.apk)** · [Release notes](downloads/Release.md) · [SHA-256](downloads/SHA256SUMS)

Android 9+. The [setup app](android/) requests no permissions and contains neither YouTube nor MicroG. Open it once. In a compatible patched YouTube, back up your Morphe settings, choose Import from file and open **QuietFeed → quietfeed.json** in the sidebar. Save and restart YouTube.

Keep the familiar Android YouTube interface and browse videos without Shorts shelves or community posts. Direct Shorts links open in the regular player when Android sends them to the patched app.

| What you have | Where to start |
| --- | --- |
| Morphe with the required patches | [Import the 17 settings on your phone](#phone) |
| The original Android app, version **21.51.370** on **arm64** | [Build from your own copy](#build) |
| A different stock release | The builder stops before patching. Check for support before changing anything. |

> [!IMPORTANT]
> Morphe MicroG handles Google sign-in. Read [how it uses your account](SECURITY.md#google-sign-in) before signing in.

<a id="phone"></a>
## Already using Morphe?

1. Check that your build has the [required patches](#patches). The preset cannot add missing patches to the stock app.
2. Open Morphe settings inside the video app and export a private backup. **Import may reset other preferences.**
3. Open [quietfeed.json](quietfeed.json), copy the whole JSON object and paste it into the settings import dialog. Apply and restart.
4. Check Home, Search and Subscriptions. Try a Shorts link, then check whether the regular player opens. Restore your backup to undo the preset.

<a id="build"></a>
## Build locally

Use Linux with Python 3.10+, JDK 21, [Android SDK Build Tools](https://developer.android.com/tools/releases/build-tools) 34.0.0 and [Platform Tools](https://developer.android.com/tools/releases/platform-tools) for USB. Have about 6 GB of free RAM and 3 GB of free disk space. No Python packages are needed.

Clone this repository, put the tools on your PATH and check the pinned downloads in [tools.json](tools.json).

```sh
git clone https://github.com/sololearny/QuietFeed.git
cd QuietFeed
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export PATH="$ANDROID_HOME/build-tools/34.0.0:$ANDROID_HOME/platform-tools:$PATH"
python3 quietfeed.py fetch
```

Connect one authorized phone over USB with debugging enabled. The builder reads the installation APKs reported by Android.

```sh
python3 quietfeed.py build --adb
```

<details>
<summary>Already have a ZIP of the installed APKs?</summary>

Use this command instead of the USB step.

```sh
python3 quietfeed.py build --archive /path/to/your-export.zip
```

Keep the original file names at the root of the ZIP. Include `base.apk`, `split_config.arm64_v8a.apk` and all installed language and density splits. The archive must be unencrypted and at most 512 MiB unpacked. Do not send your archive to anyone.

</details>

### Install and check

1. Copy the two APKs in `out/` to your device. Install **01-MicroG.apk** followed by **02-QuietFeed.apk**. Keep the system app installed.
2. Open the second app from the installer. It may still be called YouTube. Its package is `app.morphe.android.youtube`.
3. Test playback signed out first. Keep Play Protect enabled. Revoke the file manager's install permission afterwards. Never grant MicroG permission to install packages.
4. If a link opens the original app, check **Open by default** for both apps in Android settings. USB debugging can now be turned off.

The build report in `out/report.json` lists the applied patches, hashes and local certificate fingerprint. Keep `~/.quietfeed/` private and backed up. For a repeat build, reuse that key and choose a new directory with `--out out-next`.

<a id="patches"></a>
## What changes

| Morphe patch | QuietFeed default |
| --- | --- |
| Hide Shorts components | Hide shelves and cards in feeds, search, history and related surfaces |
| Navigation bar | Hide the Shorts tab |
| Hide layout components | Hide community posts on Home, Subscriptions and channels |
| Open Shorts in regular player | Use the standard video player |
| Disable Shorts resuming on startup | Do not resume a Shorts session at launch |
| MicroG support | Enable the sign-in flow and disable optional remote authentication by default |

Dependencies of the selected patches may change playback and add settings. YouTube can change layouts remotely. The preset only edits settings. The local builder also removes the added uninstall-request permission from the video client.

## Development

Run `python3 -m unittest discover -s tests -v` with a JDK on PATH. The tests use synthetic inputs and do not require a Google account. The separate [MicroG policy source](experimental/) is for source review only.

Built with [APKEditor 1.4.9](https://github.com/REAndroid/APKEditor/releases/tag/V1.4.9), [Morphe Desktop 2.9.0](https://github.com/MorpheApp/morphe-desktop/releases/tag/v2.9.0), [Morphe Patches 2.9.0-dev.7](https://github.com/MorpheApp/morphe-patches/releases/tag/v2.9.0-dev.7) and [Morphe MicroG 8.0.2](https://github.com/MorpheApp/morphe-microg/releases/tag/8.0.2).

Independent project · [MIT](LICENSE) for QuietFeed · [Third-party notices](NOTICE) · [Report a bug](https://github.com/sololearny/QuietFeed/issues/new/choose)
