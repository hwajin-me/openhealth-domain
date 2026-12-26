# Domain review, 2026-12-26

Six functional review passes used synthetic Kotest fixtures. Each row records a reproduced failure and the behavior after the fix. Severity reflects the potential effect on record integrity.

| Pass | Severity | Failing case | Verified behavior |
| --- | --- | --- | --- |
| 1. Persistence | High | Converting a historical uppercase key through UUID changed its spelling. | Only exact round trips expose `id.uuid`. Existing keys retain `id.value`. A follow-up test caught a regression in uppercase batch validation. Retrying an import now preserves that key as well. |
| 1. Persistence | High | A failed first collection could restore a fictional earlier success. | Attempt one rejects a non-null `since`. |
| 1. Persistence | High | Dropping a completed collection's cursor silently restarted the import. | Restoration checks the last outcome and preserves legitimate resets during reauthorization. |
| 2. Imaging | High | A bare reference passed another patient's cancelled study or an erroneous recording into AI evidence. A public copy could also replace checked fields. | Image evidence requires a checked snapshot. Completed standalone media still works. |
| 2. Personal health | High | A sample in UTC and its offset-corrected copy landed on separate dates. Overlapping step counts from different devices also passed. | Reconciliation checks identity and absolute intervals involving the requested day. Adjacent intervals and distinct metrics remain valid. |
| 3. Terminology | High | 31 of 334 lab references failed [LOINC Mod 10](https://loinc.org/kb/users-guide/calculating-mod-10-check-digits/) but were recognized as LOINC. | The generator keeps those 31 source values in `LegacyLabTerm`. Unresolved external codings keep their original metadata. The remaining 303 pass the digit check. |

## Reproduction and integration

1. [CollectionRecoveryTest](../src/test/kotlin/us/myong/openhealth/domain/model/CollectionRecoveryTest.kt) checks the [persistence rules](persistence.md). A snapshot with a grant timestamp equal to the previous end cannot distinguish a genuine reset from an omitted cursor. Retain the authorization history when that distinction matters.
2. [ClinicalIntegrityTest](../src/test/kotlin/us/myong/openhealth/domain/model/ClinicalIntegrityTest.kt) checks [imaging and daily summaries](domain-coverage.md). Replace direct image evidence constructors and copies with the study, frame, media or segment factory. Callers resolve the correct source version and supply potentially overlapping records, even across local date boundaries.
3. [LoincIntegrityTest](../src/test/kotlin/us/myong/openhealth/domain/model/LoincIntegrityTest.kt) checks the [catalog split](terminology.md) independently of the generator. Move references to the 31 affected constants from `LoincTerm` to `LegacyLabTerm`. Confirm release membership and clinical mappings with the issuing terminology before applying them.

## Follow-up review

| Pass | Reproduced before the fix | Behavior after the fix |
| --- | --- | --- |
| 4. Report evidence | A completed recording ended after issuance. A form or image could be created after the signed report. Two studies could reuse an instance UID. | Issuance validates known collection bounds and file creation times before mutating the report. A single set checks study, series and SOP instance UIDs. A shared SOP class remains valid. |
| 5. Import history | A disputed item reappeared as new or unchanged in the same delivery. Totals could overflow. Snapshots allowed successful collection after expiration or a grant change mid-attempt. | Review persists for later occurrences of that key. Impossible totals and snapshots fail construction. Cancellation after expiry and subsequent reauthorization remain valid. |
| 6. AI queue | A high-priority job scheduled two nanoseconds in the future displaced a ready job. Rounding also reversed creation order, delayed eligible jobs and hid changes to immutable creation times. | Filter, sort and restore use the exact instant. The adapter stores fractional remainders alongside the microsecond columns. Follow the [schema upgrade notes](persistence.md) before deployment. |

[ReportEvidenceIntegrityTest](../src/test/kotlin/us/myong/openhealth/domain/model/ReportEvidenceIntegrityTest.kt) checks these local release rules against the meaning of [FHIR R4 media collection time](https://hl7.org/fhir/R4/media-definitions.html) and [DICOM UID uniqueness](https://dicom.nema.org/medical/dicom/current/output/chtml/part05/chapter_9.html). UID checks cover the supplied studies. The repository must enforce uniqueness against other records.

[ImportConsistencyTest](../src/test/kotlin/us/myong/openhealth/domain/model/ImportConsistencyTest.kt) exercises replays and grant history. [JpaAIAnalysisRepositoryTest](../adapter-jpa/src/test/kotlin/us/myong/openhealth/adapter/jpa/JpaAIAnalysisRepositoryTest.kt) exercises Hibernate, H2, concurrent workers and the event outbox. Previously rounded values retain their stored precision. No production schema was changed.

## Verification

The follow-up added 20 tests. Before the fixes, 6 report tests, 7 import tests and 4 JPA tests failed. Two positive report controls passed. An additional JPA test checks corrupt timestamp remainders. All 20 now pass.

Reran Gradle `build` and `jacocoTestReport` with ktlint in both projects. All 691 tests passed with no skips. The shared domain contributed 489, the JPA adapter 21 and the FHIR API consumer 181. The consumer compiled against the updated local domain through a composite build. The terminology generator's `--check` reproduced 1,746 terms across 18 catalogs.

The checks do not establish production data quality, clinical equivalence or conformance of a live server.
