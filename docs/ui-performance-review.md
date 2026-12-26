# OpenHealth UI, performance and functional review

Ten independent `agy` runs completed successfully. Each examined a focused scenario supplied by the reviewer. The reviewer then checked the original callers, ran isolated React components in Chromium, or exercised the Kotlin code. The runs did not open patient records or invoke providers.

The shared domain and FHIR API contain no application UI. The UI review therefore used the [reference frontend](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/frontend/package.json) at commit `fbc43778ab00b79f45afd647c63fffe393f2287b`. The frontend patch was applied to a disposable checkout of those files. It contains private source context and is kept outside this public repository. The original frontend is unchanged. Domain fixes are in this working tree.

## Review results

| Run | Finding | Verification and disposition |
| --- | --- | --- |
| 1 | AI disclosure accessibility | The initial scenario omitted the [nested button](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/frontend/src/components/ai-records/JobGroupView.tsx). Tab and Enter worked. Chromium exposed a nameless button without expanded state. The patch supplies both. |
| 2 | DICOM multi-selector hooks | Switching from one series to two in the same mounted [selector](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/frontend/src/components/imaging/DicomSeriesSelector.tsx) raised a hook-order error. [SegmentationPanel](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/frontend/src/components/imaging/SegmentationPanel.tsx) already avoids it by mounting only for multiple series. The patch also fixes standalone use. |
| 3 | Upload progress lifetime | Three failed path imports left three 100 ms intervals active after unmount. The patch left zero. A failed ZIP followed by selecting a replacement also cleared the replacement. The first replacement now enables import. |
| 4 | Import status and counts | The [path handler](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/services/import-handlers.ts) reports top-level file counts. The UI read nested study counts and displayed one study by default. The patch distinguishes imported and failed files. A synthetic ZIP with zero imported and four found showed four. The patch preserves zero and handles the [empty ZIP response](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/routes/imaging/import-zip.ts). |
| 5 | Live job disclosure | [Each parent render](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/frontend/src/pages/AIRecords.tsx) creates a new ID set. Rerendering with unchanged IDs reopened a collapsed job. The patched component only expands arriving jobs. |
| 6 | DICOM frame resolution | Each frame scanned series and instances repeatedly. [ImagingStudy](../src/main/kotlin/us/myong/openhealth/domain/model/ImagingStudy.kt) indexes both by UID. [Report issuance](../src/main/kotlin/us/myong/openhealth/domain/service/ReportIssuance.kt) reuses the matched series for laterality. The ordered source lists are unchanged. |
| 7 | Goals counted unrelated observations | The frequency evaluator counted unrelated final observations. [PersonalGoals](../src/main/kotlin/us/myong/openhealth/domain/service/PersonalGoals.kt) now requires the target measure, with the same coding comparison as numeric goals. |
| 8 | Replayed samples inflated progress | Fresh observation IDs for one imported sample counted twice. The evaluator now checks both local ID and source identity within the selected period. A missing sample ID falls back to its start instant. Manual entries without provenance retain their individual IDs. |
| 9 | Missing values counted as readings | Absence reasons and unresolved member references could complete a goal. Progress now requires a supplied value or valued component. Report finalization still accepts explicit reasons for absence. |
| 10 | Repeated import counts | Polling totals after each item repeatedly filtered and grouped the entire delivery. [ImportBatch](../src/main/kotlin/us/myong/openhealth/domain/model/ImportBatch.kt) keeps immutable total and per-type snapshots while retaining every decision. |

## Follow-up review and fixes

Twelve additional checks used the revised domain JAR and a separate copy of the reference UI. The [goal regression suite](../src/test/kotlin/us/myong/openhealth/domain/service/GoalReconciliationTest.kt) covers the order, calendar and eligibility rules. An unresolved conflict raises `IllegalArgumentException` before a progress result can authorize completion. Supply the resolved current record and evaluate again.

| Check | Reproduction | Verified outcome |
| --- | --- | --- |
| 1. Identity order | Present local/source pairs A/X, A/Y, B/X in all six orders. | Every order requires reconciliation. No goal event is published. |
| 2. Invalidated reading | Supply final and entered-in-error snapshots, sharing either the local ID or the provider sample. | Neither order credits the invalidated sample. |
| 3. Local calendar | Submit the same observation in UTC and UTC+09:00 on adjacent dates. | Both affected daily evaluations reject the conflict. |
| 4. Activity history | Repeat the conflicting ID and date checks for meals and workouts, including a Monday boundary. | The same rules apply across all three activities. A correction spanning two dates cannot complete two goals. |
| 5. Valid history | Replay same-day records, use separate devices, manually recorded IDs, translated codes and a resolved correction. | Replays count once, independent measurements remain distinct and a resolved achievement emits one event. Conflicts entirely outside the period do not block progress. |
| 6. Ordering cross-check | Enumerate ordered triples from three local IDs, three provider IDs, two days and two statuses. Compare with a separate pairwise check. | All 46,656 combinations agreed. 24,876 were accepted with matching counts and 21,780 required reconciliation. |
| 7. Early dialog close | Close after successful upload using Escape or the close button, or allow automatic dismissal. | The originating refresh runs exactly once. The timer controls only automatic dismissal. |
| 8. Pending response | Close while waiting or switch patients before a successful response arrives. | Only the original refresh runs. The late result cannot close or overwrite the next dialog. |
| 9. Import results | Exercise partial, unsuccessful, zero and rejected responses, a successful ZIP, an empty ZIP, file replacement and retry. | Only valid positive results notify the caller. Failed requests leave no running progress timer. |
| 10. UI state | Rerender the job disclosure with a fresh ID set and vary the series count with and without the parent guard. | Keyboard state and expansion persist correctly. No hook ordering error is raised. |
| 11. Image lookup | Compare indexed lookups with the original ordered lists after successful and rejected series additions. | All 20,000 lookups agreed, including 15,943 negative cases. All 40 invalid insertions preserved the prior list. |
| 12. Import tally | Recount 3,000 synthetic decisions from the append-only history, by type and in total. | All 101 retained snapshots agreed with their corresponding history prefix. |

The frequency check sees only the inputs provided by the caller. Load competing revisions and adjacent-day copies of the same sample when reconciling provider changes. A filtered query that omits the competing record cannot reveal that conflict.

## Reproducing the checks

With access to the private patch, start at the root of a matching reference checkout and run `git apply --check --whitespace=error-all /path/to/legacy-ui-fixes.patch`. The review applied the patch to a clean copy of the relevant files and repeated the checks there. The original [upload component](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/frontend/src/components/ImagingUpload.tsx), both selectors and the job view ran with React 19.2, a real button and dropzone, synthetic network responses, stubbed layout providers and blocked network requests. The checks covered failure, retry, zero counts, normal completion, keyboard activation, parent rerender and hook stability. A second Chromium run used the reference Radix dialog, tabs and buttons to exercise dismissal and in-flight requests. The patch also includes eight Vitest cases in `src/components/ImagingUpload.test.tsx`. Run them from the patched frontend with `bun run test:run src/components/ImagingUpload.test.tsx`.

The initial scoped TypeScript check covered 51 source files using the reference `tsconfig.app.json`. It exposed 17 diagnostics from incomplete translation declarations, an unused import and a test-only global. The patch adds the missing declarations, uses `globalThis` and removes the unused import. The same check then passed. These checks exclude a full frontend build, visual layout review, live uploads and production services.

[Goal tests](../src/test/kotlin/us/myong/openhealth/domain/service/PersonalGoalsTest.kt), [radiology tests](../src/test/kotlin/us/myong/openhealth/domain/model/RadiologyTest.kt) and [import tests](../src/test/kotlin/us/myong/openhealth/domain/model/ImportConsistencyTest.kt) cover these domain changes. Four new goal cases failed before the fixes. Both projects passed Gradle `build` with ktlint and `jacocoTestReport`. After the five follow-up checks, 512 domain, 24 JPA and 184 FHIR API tests passed. All 20 frontend tests passed separately. No tests were skipped.

## Reusable components and paging

The frontend patch shares a controlled page bar between AI records, conversations, conditions and imaging studies. Numbered navigation creates at most five page numbers. The compact imaging variant retains the translated count. Both use native buttons and hide navigation for zero or one page. Imaging statistics share one card layout. Counts of analyzed studies, reports and series refer to the displayed rows. The study total comes from the server.

Page state follows the server-side filters and selected subject. Query keys separate pages and filters, so a late response belongs to its original query. A confirmed smaller total moves the selection to the last available page. Loading, placeholder data and failed queries cannot reset it. Imaging fetch and optimistic updates use the exact filtered key. A mutation invalidates every cached page and filter for the same patient, including relation searches. Polling frequency no longer changes the AI records cache key.

A clean extraction of the reference revision accepted the patch with whitespace checks enabled. The resulting 104-file subset passed the reference TypeScript project check and the three test suites below. The subset uses the reference compiler settings and preserves existing exclusions in legacy dependencies. Chromium exercised the shared bar at 320 and 1280 pixels with React 19.2 and Tailwind 4.2.1. Keyboard activation, a jump to page 10,000,000,000, the compact previous button and the disabled last-page control worked without a form submission or horizontal overflow. The full application and live services were outside this check.

```sh
bun run test:run src/components/ImagingUpload.test.tsx src/components/ui/pagination-bar.test.tsx src/hooks/use-pagination.test.tsx
```

The [domain paging contract](persistence.md) is independent of the legacy HTTP APIs. The Spring adapter tests cover filtered totals, version preservation, timestamp ties and empty pages.

## Five follow-up checks

| Check | Reproduction | Result |
| --- | --- | --- |
| Page consistency | Return one row from page two of a five-row result with a page size of two. | [PagingTest](../src/test/kotlin/us/myong/openhealth/domain/port/PagingTest.kt) rejects incomplete windows while preserving empty pages beyond the end. |
| Spring Data contract | Return a one-row unpaged query for a one-row page. | [JpaAIAnalysisRepositoryTest](../adapter-jpa/src/test/kotlin/us/myong/openhealth/adapter/jpa/JpaAIAnalysisRepositoryTest.kt) requires a paged response at the requested position. |
| Aggregate events | Append 4,096 progress updates, retain snapshots and acknowledge partial prefixes. | [AIDomainTest](../src/test/kotlin/us/myong/openhealth/domain/model/AIDomainTest.kt) verifies exact event order across appends and acknowledgements. |
| Cached imaging pages | Cache page two, delete the only study on page three, then return to page two. | The count changed from 41 to 40. Other filters for the patient were invalidated and another patient's cache remained valid. |
| FHIR search navigation | Supply the same cursor twice or reorder the original query parameters as the next search. | The Spring API returns an OperationOutcome for a repeated link. A new cursor replaces the previous value. The final page omits the next link. |

## Performance measurements

The [synthetic benchmark](../scripts/ReviewBenchmark.kt) checks the result of every iteration. Each comparison used separate JVMs, three warm-ups and the median of seven measurements with JDK 25 and Kotlin 2.5. The first comparison and a repeat with the saved script both used the pre-review and updated JARs. Results are milliseconds per workload on this machine.

| Workload | Initial baseline | Initial updated | Repeat baseline | Repeat updated |
| --- | ---: | ---: | ---: | ---: |
| Construct one 10,000-instance series and study, resolve 2,000 frames | 97.80 | 1.67 | 108.55 | 1.97 |
| Append 2,000 imports, read both counts after each append | 39.60 | 1.18 | 43.10 | 1.38 |

A separate run of the event workload recorded one claim and 4,096 updates before acknowledging the full snapshot. The seven-run median fell from 29.01 ms to 1.00 ms on the same host with JDK 25. Both versions returned 4,097 events. The aggregate now appends to a queue and creates an immutable snapshot on demand.

Both runs resolved 2,000 frames and returned an import checksum of 4,002,000. Indexes consume additional memory proportional to the number of UIDs and distinct import types. These timings exclude network, database, image decoding and rendering. Service latency depends on the deployed workload.

Use the same commands with each candidate JAR. The pre-review JAR came from the existing working tree, which already included uncommitted changes.

```sh
kotlinc -jvm-target 25 scripts/ReviewBenchmark.kt -cp "$DOMAIN_JAR" -include-runtime -d "$BENCH_JAR"
java -Xms256m -Xmx512m -cp "$BENCH_JAR:$DOMAIN_JAR" ReviewBenchmarkKt
```
