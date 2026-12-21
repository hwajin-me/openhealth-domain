# OpenHealth Domain

## Extraction

- Check README.md for the current extraction status. Use the corresponding module in `git@github.com:myonghouse/openhealth.git` as the reference for behavior and dependencies.
- Keep changes in this repository unless the task includes changes to the source repository. Check downstream callers before moving or renaming public types.
- Preserve Kotlin package names, public signatures, nullability, defaults, identifiers and serialized values during moves. Separate intentional behavior changes from file moves.
- Check both the module build script and the root Gradle conventions for inherited dependencies. Update README.md when modules or build commands move here.

## Domain boundaries

- Keep business rules in Kotlin domain types. Define a port when a rule needs an external capability. Keep HTTP clients, provider payloads, FHIR conversion and persistence implementations in adapters.
- Preserve clinical meaning across conversions, including coding systems, units, timestamps and missing values. Use synthetic fixtures only. Never commit patient data, credentials or raw API captures.

## Verification

- For documentation changes, check local links, module names and example commands against the current tree.
- For code moves, run the affected module tests before and after extraction. Check consuming modules for compilation errors. For mapping changes, test representative round trips and document any intentional loss of information.
- Report which repository and tasks were checked. If a build or test is unavailable, state what remains unverified.
