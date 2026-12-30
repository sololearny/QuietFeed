# QuietFeed for Android

Android 9+ · English and Russian · no requested permissions.

This app provides the bundled settings file through Android's document picker. It checks for the standard Morphe packages on the device. It cannot change another app's private settings, install apps, or sign into Google. The web links open externally. The save button writes only to the destination selected in the system dialog. The copy button places the public preset on the clipboard.

## Build

Set JAVA_HOME to JDK 17 and ANDROID_HOME to an Android SDK containing platform 35 and Build Tools 34.0.0. On Linux, with OpenSSL and unzip installed, run the following from the repository root in a disposable checkout.

```sh
bash android/build.sh
```

The script generates a private signing key under ~/.quietfeed-setup on first use and writes the signed helper into downloads/. A personal build will have its own certificate. Keep your key and password outside Git.

## Release verification

```sh
sha256sum -c downloads/SHA256SUMS
apksigner verify --verbose --print-certs downloads/QuietFeed-1.0.0.apk
```

The 1.0.0 helper signing certificate has SHA-256 fingerprint
`84ea33f6fdec24a0be73222bdb9db36573c9abbd62670d4a2bce23b9d0c19d55`.

For the video client and MicroG trust model, see [Security](../SECURITY.md).
