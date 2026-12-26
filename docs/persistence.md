# Spring Data JPA adapter

The root module owns [AggregateRoot](../src/main/kotlin/us/myong/openhealth/domain/model/AggregateRoot.kt) and the [repository and outbox ports](../src/main/kotlin/us/myong/openhealth/domain/port/AggregateRepository.kt). The optional `adapter-jpa` module depends on the domain. Only the adapter imports Spring and Jakarta Persistence. Domain types remain shared by all consuming contexts.

## Adapting an aggregate

New [typed IDs](../src/main/kotlin/us/myong/openhealth/domain/model/Identity.kt) use random UUIDs. `Patient()`, `PatientId()` and `PatientId(uuid)` produce UUID keys. Persist `id.value` in the existing string column and pass that exact key to the typed constructor on reload. `id.uuid` is available only when round-tripping the UUID yields the exact stored string. Historical mixed-case UUID strings and other legacy keys retain their spelling in `id.value` and return null for `id.uuid`. Do not regenerate keys on reads or replace external FHIR IDs and DICOM UIDs. The JPA round-trip suite covers both key forms.

Persist `PersonalCollection.batchId` with the connection snapshot before dispatch. Reuse that ID on every retry. When reading a pre-UUID collection without a stored batch ID, pass its original `<connectionId>.<sequence>` key explicitly. Keep the unique constraint on connection and sequence.

The first attempt must have a null `since`. Restore the last successful start from a completed attempt or retain the previous cursor on failure. Revocation followed by a new grant can reset the cursor. The snapshot allows a reset when the grant starts at or after the last outcome, including equal timestamps. A grant cannot be replaced mid-attempt. When the stored grant covers the last attempt, check its trigger and start time. Completing a batch, including one that requires review, requires an unexpired grant at completion. Failure and cancellation can still close an attempt after expiration.

1. Define a persistence entity extending [AggregateEntity](../adapter-jpa/src/main/kotlin/us/myong/openhealth/adapter/jpa/JpaAggregateRepository.kt). The domain assigns the string ID. Leave the nullable `@Version` unset on insert for [Spring Data entity state detection](https://docs.spring.io/spring-data/jpa/reference/jpa/entity-persistence.html).
2. Extend `JpaAggregateRepository<E>` for Spring Data discovery. Implement `AggregateMapper<A, E>` to create, update and restore. Preserve identity, ownership, clinical units, code systems, time precision and missing values. Restore a clean aggregate without generating new events.
3. Construct [SpringDataAggregateAdapter](../adapter-jpa/src/main/kotlin/us/myong/openhealth/adapter/jpa/SpringDataAggregateAdapter.kt) with the repository, mapper, a transactional `EventOutbox<A>` and the corresponding transaction manager. Expose the appropriate domain port to the application. Wrap writes to related aggregates in a single application transaction.
4. Use `insert` once. Use the `Versioned<A>` returned by `find`, `insert` or the previous `update` for subsequent writes. A missing or stale row raises `OptimisticLockingFailureException`. Reload and re-evaluate the requested change before retrying. The database version is independent of clinical record revisions.

The adapter flushes the entity, appends new events in the same transaction and acknowledges the persisted prefix after commit. The event queue snapshots its contents on demand. Acknowledging a prefix leaves any newer events pending and preserves previously returned snapshots. Rollback leaves pending events on the in-memory instance. Discard any uncommitted version returned by a rolled-back transaction. The host application supplies durable outbox storage, serialization and a dispatcher. The test outbox only records counts to verify atomicity.

For booking and transfer workflows, call [AggregateTransaction.execute](../src/main/kotlin/us/myong/openhealth/domain/port/AggregateTransaction.kt) around all affected reads and writes. Use [SpringAggregateTransaction](../adapter-jpa/src/main/kotlin/us/myong/openhealth/adapter/jpa/SpringAggregateTransaction.kt) with the same transaction manager as the repositories and outbox. Let an optimistic locking failure propagate to roll back the whole operation. Discard the in-memory snapshots and reload before a retry. The host supplies mappers and storage for the participating roots.

## Paged reads

[PageRequest and PageResult](../src/main/kotlin/us/myong/openhealth/domain/port/Paging.kt) use one-based page numbers and positive sizes. `PageRequest(3, 20)` skips 40 rows. The count covers all matching rows, including those on other pages. An empty result has zero pages. A request beyond the end retains its position and returns no items, so a caller can navigate to the new last page after deletion. The item count must equal the smaller of the page size and the remaining matching rows. Inconsistent totals and incomplete windows fail validation.

The AI report, imaging study, diagnostic report, daily activity, personal note and metric ports keep their list methods. The default overloads slice a defensive snapshot of the requested page in the existing order. They still load the original list. Override the overload for large datasets and filter by the same subject and criteria in both the selection and count. Use a stable order with a unique final key. Keep sequence-based import history and opaque FHIR cursors separate.

`SpringDataAggregateAdapter.findPage` translates the request to Spring's zero-based `Pageable`, checks the JPA offset range and restores each versioned aggregate in the same transaction. It rejects unpaged results, even if their size happens to match the requested page size. Each page is a separate read. Inserts and deletes between requests can shift an offset. Use a snapshot or cursor when a traversal requires a consistent view across requests.

The [AIJobHistory](../src/main/kotlin/us/myong/openhealth/domain/port/AIAnalysisRepository.kt) port lists only the requested patient's jobs, newest first, preserving sub-microsecond ordering and breaking ties by ascending ID. The query leaves the queue untouched. For managed schemas, add the `oh_ai_job_history` index on the mapped patient ID, creation time, nanosecond remainder and ID columns to match [AIJobEntity](../adapter-jpa/src/main/kotlin/us/myong/openhealth/adapter/jpa/AIJobEntity.kt).

## AI job example

The mapper checks the starting state of each write against the persisted execution, including progress, timing and attempt. A reconstructed job with a current version cannot reset a terminal state or replay its cancellation. Creation time and priority are immutable. Timestamp comparisons and queue selection use the exact source instant. The adapter truncates each timestamp to whole microseconds before binding it to SQL. The remainder preserves ordering within a microsecond, including across second boundaries.

[AIJobEntity and AIJobMapper](../adapter-jpa/src/main/kotlin/us/myong/openhealth/adapter/jpa/AIJobEntity.kt) persist execution state and references. [JpaAIAnalysisRepository](../adapter-jpa/src/main/kotlin/us/myong/openhealth/adapter/jpa/JpaAIAnalysisRepository.kt) claims one due pending job under a pessimistic write lock. Higher priority wins, then earlier creation, then the ID. Commit the claim before invoking a provider. Use a new transaction for the result and the job transition.

### Queue timestamp migration

Before enabling the updated adapter, add five nullable integer columns to `oh_ai_job` using the host naming strategy. Use timestamp columns and a driver that preserve at least six fractional digits.

| Timestamp field | Nanosecond remainder field |
| --- | --- |
| `createdAt` | `createdNanos` |
| `scheduledAt` | `scheduledNanos` |
| `startedAt` | `startedNanos` |
| `completedAt` | `completedNanos` |
| `progressAt` | `progressNanos` |

A null remainder means zero. Leave existing rows null because historical rounding cannot be reversed. A populated remainder must be in 0–999 and have a matching timestamp. Upgrade queue writers and claimers together so an older process cannot leave stale remainders or select work early. The adapter does not migrate existing databases.

Before upgrading an existing database, map the nullable fields `phase`, `progressCompleted`, `progressTotal`, `progressAt` and `cancellationReason` using the host naming strategy. Allow `CANCELLED` in any job status constraints. The host owns schema migrations. The attempt index is derived from the retry count. Carry the claimed attempt through the provider call.

The [Kotest integration suite](../adapter-jpa/src/test/kotlin/us/myong/openhealth/adapter/jpa/JpaAIAnalysisRepositoryTest.kt) uses real Spring Data repositories, Hibernate, a JPA transaction manager and H2. It checks rehydration, ordering, retry, progress, cancellation, concurrent claims, ownership, stale updates and rollback of related writes and outbox entries. A competing worker can wait for the lock. The legacy PostgreSQL query uses `SKIP LOCKED`. Check the target database's isolation, precision and query plan before deployment.

Only AI jobs have a concrete mapping here. The consuming application supplies mappings for additional aggregates, database migrations, a provider implementation and its own access controls. The [clinical ports](../src/main/kotlin/us/myong/openhealth/domain/port/ClinicalRepositories.kt) cover encounter lookup, active consent, record history and access auditing.
