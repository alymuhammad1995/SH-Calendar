# Hijri Calendar (التقويم الهجري)

An Android Hijri calendar app: the Hijri month, the Gregorian equivalent, upcoming occasions,
personal occasions with reminders, a Hijri/Gregorian converter, home-screen widgets, and shareable
greeting cards.

Package `com.aly.hijricalendar`. This tree is version 2.16.37 (versionCode 65).

## Build

There is no Gradle build here. The project builds directly with the Android SDK build tools, which
keeps the toolchain to `aapt2`, `javac` and `d8`:

```sh
./build.sh /path/to/out.apk 2.16.37 65
```

`build.sh` expects `JAVA_HOME` and an SDK under `/downloads/android-build` with `build-tools/34.0.0`
and `platforms/android-34`. It compiles resources with `aapt2`, links the manifest, compiles the
Java sources against `android.jar`, dexes with `d8`, zipaligns and signs.

Signing uses `keys/hijri.jks`, which is deliberately not in this repository. Supply your own
keystore, or create one, before signing a build you intend to distribute.

`cloud.properties` holds the Google sign-in redirect scheme derived from the OAuth client id. The
client id itself is public (it ships inside every built APK); the app only reads the scheme from
this file to build the redirect. Without the file the build still works and the account backup
reports that it is not configured.

## Releases

Every version is published as a GitHub release, named for its version and tagged the same, with
that version's APK attached:

https://github.com/alymuhammad1995/SH-Calendar/releases

The top release is the newest version. Each asset is named for the version it was built from, and
the release notes carry that file's size and sha256, so a download can be checked against the build
it claims to be.

## Checks

```sh
./checks.sh /path/to/out.apk
```

Runs the plain-JVM test suite over the date engine, the greeting table, the sync planner and the
storage codecs, then the layout, form and component checks, then verifies the built APK's
signature, its launcher aliases and the receivers the app cannot work without.

The component check is the one that would have caught 2.16.14: it fails when a class in `src`
extends a receiver, service, provider or activity and is not declared in the manifest, and when a
declared component names no class. `build.sh` runs it too, so a release cannot be built without it,
and `checks.sh` reads the four receivers back out of the built APK rather than trusting the source.

```sh
./run-tests.sh
```

Runs the JVM tests alone, which is the fast loop while changing logic.

## Layout

```
src/com/aly/hijricalendar/   the app, all of it, in plain Java with no third-party libraries
res/                         layouts, drawables, strings, widget definitions
tests/                       TestSuite.java (JVM checks), layout_check.py, form_check.py, component_check.py
hold-share/                  a desktop harness that renders share cards and widget mock-ups to PNG
AndroidManifest.xml          the real manifest
AndroidManifest.minimal.xml  a reduced manifest used while bisecting build problems
build.sh                     the build
checks.sh, run-tests.sh      the checks
```

## Notes on the code

- The date engine is `HijriCal` (Umm al-Qura tables, day-number arithmetic). Every screen formats
  dates through it, so a screen never formats a date itself.
- `Numerals` owns Arabic-Indic versus Western digits, everywhere, including widget layouts.
- `Greetings` owns what a share card says: a card greets its occasion and never carries the stored
  occasion name or anything the user typed.
- The app has no launcher activity. It launches through 60 `activity-alias` entries, one per day
  icon in both numeral systems, and `IconSwitcher` enables the right one at runtime.
- `Phrases` owns joins and separators, because a middle dot beside Arabic text reads as a digit.
