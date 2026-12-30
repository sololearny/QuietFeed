# MicroG policy experiment

**This is a source experiment. The default QuietFeed build ships unmodified Morphe MicroG 8.0.2.** Its signing certificate is checked. A local fork will have a different signature and may be reported as a conflicting installation.

The policy checks the caller name and every requested scope on two AuthManager paths. It allows the account ID and three YouTube scopes. Other services, mixed scope lists, extra request fields and delegation are refused on the guarded request path. It also changes the initial automatic trust setting to off for a fresh installation. Existing permissions may persist.

## Inspect the change

From the repository root with a clean checkout of [Morphe MicroG 8.0.2](https://github.com/MorpheApp/morphe-microg/tree/8.0.2) next to QuietFeed, run

```sh
git -C ../morphe-microg apply --check "$PWD/experimental/microg-8.0.2.patch"
python3 -m unittest discover -s tests -v
```

For source review in a disposable checkout, place `YouTubePolicy.java` alongside `AuthManager.java` under `play-services-core/src/main/java/org/microg/gms/auth/` and apply the patch there from the repository root with Git. The Java tests run against the policy in isolation.

## Limits

Package names alone cannot prove caller identity. Android UID and signing certificate checks remain necessary. The guard does not cover initial login, every token path, native code, cached grants outside AuthManager or all Google network calls. It cannot change the permissions Google attaches to a master token. Some YouTube requests may require extra scopes, so even sign-in could break. No fork APK is provided, no trust checks are disabled and the experiment has not been tested with a Google account.
