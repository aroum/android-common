# Android Common

Java utilities shared by Irbit, Kazuar, and Droidulator. Requires Java 17 to build.

- `BackupArchive` reads and writes streamed ZIP archives with caller-defined entry names, count limits, and byte limits. It passes entries to the caller without creating files. `BackupStreams` provides lower-level operations for existing formats.
- `ThemeJson` reads 16-slot ANSI palettes, selects light and dark variants, and validates named color roles. It uses the platform's `org.json` on Android. Other JVM clients supply their own `org.json` at runtime.
- `SfntFonts` detects and validates standalone TTF and OTF containers and reads bounded name tables from files or byte arrays. It exposes name records so callers can preserve their existing display-name selection.

Applications define archive manifests, restore behavior, theme roles, and font storage.

Run `gradle test` with Gradle 8.13 and JDK 17. Licensed under MIT.
