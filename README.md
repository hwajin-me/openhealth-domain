# OpenHealth Domain

OpenHealth Domain is a Kotlin package that defines shared health data models and business rules for OpenHealth applications. It covers clinical care, medical terminology, clinical templates, personal health activities, data imports and health analysis.

Its purpose is to give applications a consistent way to represent and work with health information across different data sources. Developers can use familiar domain concepts such as care plans, goals and workouts while adapters handle the details of public APIs and HL7 FHIR exchange.

## Build

Requires JDK 25 (toolchain auto-provisioned).

```sh
./gradlew build
```

## Lint

[ktlint](https://pinterest.github.io/ktlint/) runs through Gradle and in a versioned `pre-commit` hook. Enable the hook once per clone:

```sh
./gradlew installGitHooks
./gradlew ktlintCheck   # lint
./gradlew ktlintFormat  # auto-fix
```
