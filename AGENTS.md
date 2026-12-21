# OpenHealth Domain

## Extraction

- Check README.md for the current extraction status. Use the corresponding module in `git@github.com:myonghouse/openhealth.git` as the reference for behavior and dependencies.
- Keep changes in this repository unless the task includes changes to the source repository. Check downstream callers before moving or renaming public types.
- Preserve Kotlin package names, public signatures, nullability, defaults, identifiers and serialized values during moves. Separate intentional behavior changes from file moves.
- Check both the module build script and the root Gradle conventions for inherited dependencies. Update README.md when modules or build commands move here.

## Domain boundaries

- Keep business rules in Kotlin domain types. Define a port when a rule needs an external capability. Keep HTTP clients, provider payloads, FHIR conversion and persistence implementations in adapters.
- Preserve clinical meaning across conversions, including coding systems, units, timestamps and missing values. Use synthetic fixtures only. Never commit patient data, credentials or raw API captures.

## DDD rules

- Model the domain in the ubiquitous language of clinical care, terminology, templates, health activities, imports and analysis. Name types after domain concepts, not technical roles.
- Entities have identity and a lifecycle. Value objects are immutable, compared by value and validate their invariants on construction. Prefer value objects over primitives for identifiers, codes, quantities and units.
- Aggregates are the consistency boundary. Change state only through the aggregate root, keep invariants inside it, reference other aggregates by identifier and keep them small.
- Express domain events as past-tense immutable types. Put logic that fits no entity or value object in a domain service. Keep services stateless.
- Repositories and other external capabilities are ports (interfaces) owned by the domain. Implementations live in adapters.
- The domain depends on no framework, HTTP, FHIR, persistence or serialization library. Dependencies point inward only.
- Make invalid states unrepresentable: use sealed types and enums for closed sets, nullable types only for genuinely absent values, and no public mutable state.

## Domain model package rules

Base package `us.myong.openhealth.domain`. One package per bounded context, with the same layout in each:

```text
us.myong.openhealth.domain.<context>
├── model       entities, value objects, aggregates, enums, domain events
├── service     domain services
├── port        repository and external-capability interfaces
└── error       domain exceptions or error types
```

- `<context>` is a lowercase singular domain term (for example `care`, `terminology`, `template`, `activity`, `imports`, `analysis`). Do not put contexts under technical names such as `util`, `common` or `entity`.
- `model` and `service` depend only on the Kotlin standard library and on `model` types of the same or another context's published types. `port` may reference `model`. Nothing in the domain depends on adapter packages.
- Types shared by several contexts go in `us.myong.openhealth.domain.shared` (identifiers, time, units) and stay minimal.
- One public aggregate root per file, named after the type. Keep package-private (`internal`) anything not part of the context's API; the module uses `explicitApi()`.
- Mirror main packages in `src/test/kotlin`. Test with Kotest specs (`FunSpec`) and synthetic fixtures.

## Verification

- For documentation changes, check local links, module names and example commands against the current tree.
- For code moves, run the affected module tests before and after extraction. Check consuming modules for compilation errors. For mapping changes, test representative round trips and document any intentional loss of information.
- Report which repository and tasks were checked. If a build or test is unavailable, state what remains unverified.
