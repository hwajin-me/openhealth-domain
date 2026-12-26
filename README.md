# OpenHealth Domain

OpenHealth Domain defines clinical concepts and business rules shared by all OpenHealth bounded contexts. Applications use the same Kotlin types under `us.myong.openhealth.domain`. The core has no framework dependencies. The optional [Spring Data JPA adapter](docs/persistence.md) provides persistence contracts and a working AI job repository.

## Shared model

The single `model` package includes a domain type for each of the 146 concrete FHIR R4 resources, plus EMR workflows. The [resource index and legacy migration notes](docs/domain-coverage.md) link each type to its implementation. The following groups illustrate how the models work together.

| Area | Domain types |
| --- | --- |
| People and identity | `Person`, `PersonDetails`, `PersonLink`, `PersonReview`, `RelatedPerson` |
| People and care delivery | `Patient`, `PatientCareTeam`, `Practitioner`, `PractitionerRole`, `Coverage` |
| Hospitals and clinics | `Organization`, `FacilityDetails`, `OrganizationAffiliation`, `HealthcareService`, `Location` |
| Outpatient visits | `DoctorDirectory`, `DoctorAssignment`, `CareAvailability`, `OutpatientBooking` |
| Care and history | `Encounter`, `Condition`, `AllergyIntolerance`, `FamilyMemberHistory`, `Procedure` |
| Orders and findings | `ServiceRequest`, `Specimen`, `Observation`, `DiagnosticReport` |
| Imaging and waveforms | `ImagingStudy`, `ImagingModality`, `ImagingFrame`, `RadiologyFinding`, `ImagingOutput`, `Media`, `MediaSegment`, `SampledData` |
| Medical terminology | `MedicalCodeSystem`, `MedicalTerm`, `KcdDiagnosis`, `KcdSymptom`, `LoincTerm`, `ClinicalUnit` |
| Symptoms, activity and vitals | `SymptomEntry`, `ActivitySample`, `VitalReading`, `DailyHealthSummary` |
| Personal profiles and connections | `PersonalProfile`, `Family`, `PersonalConnection`, `PersonalCollection`, `ImportBatch` |
| Self tracking | `DailyCheckIn`, `PersonalNote`, `PersonalMetric`, `FastingSession`, `HydrationPlan`, `HealthStreak`, `GoalProgress` |
| Personal health | `MeasurementSource`, `BodyComposition`, `WorkoutSession`, `SleepSession`, `NutritionIntake`, `DailyHealthSummary` |
| Medication and vaccination | `Medication`, `MedicationRequest`, `MedicationAdministration`, `MedicationStatement`, `Immunization` |
| Care planning | `CarePlan`, `Goal` |
| Registration and inpatient care | `IdentityReconciliation`, `Appointment`, `VisitQueue`, `BedBoard`, `InpatientStay` |
| Medical records | `MemberCondition`, `ProgressNote`, `Referral`, `ConditionMedication`, `RecordHistory` |
| Governance and imports | `Consent`, `AuditEvent`, `Provenance`, `ImportBatch`, `ClinicalReview` |
| Billing | `Claim`, `ClaimResponse`, `ExplanationOfBenefit`, `Invoice`, `PaymentReconciliation` |
| AI analysis and review | `AIAnalysisJob`, `AIAnalysisArtifact`, `AIInsightReport`, `AIRecommendationTrace` |
| AI operations | `AIPrompt`, `AIConversation`, `AICallLog` |

Typed IDs connect records. For example, an `Encounter` refers to a `PatientId`, while an issued business identifier carries its own namespace. `CodeableConcept` retains original text and multiple codings. `Quantity` preserves decimal precision, comparison operators and coded units. `ClinicalDate` preserves year or month precision, and `ClinicalTime.At` retains the supplied offset.

An observation can have a measured result, an explicit reason for a missing value, or no supplied result. Imported observations and health records share source identity and timing. When issuing a report, `service.ReportIssuance` checks nested findings, studies, media and frame references against the supplied records. AI reports can cite the same frames and media segments.

Individuals can keep check-ins and notes before linking a patient chart. A linked profile owns its provider connections. Household membership controls display order and relationships. Chart access requires a separate decision. `PersonManagement` compares shared details with a linked record and applies only the fields approved for that record.

New aggregate and member IDs default to UUIDs. Existing storage keys are preserved when supplied explicitly. FHIR IDs, business identifiers and DICOM UIDs retain their original namespaces. [Medical terminology](docs/terminology.md) explains the included enum catalogs and how to retain codes from other versions and systems.

Each resource model covers selected fields and business rules. Adapters own exchange IDs, complete source payloads, profiles, extensions, serialization and validation against the exchange format.

Each `AggregateRoot` compares by concrete type and typed ID. A root controls its own transitions and records pending domain events. The `port` package defines versioned repositories, transactional event storage, access auditing and AI provider interfaces. [Coverage and migration notes](docs/domain-coverage.md) describe the R4 test fixtures, legacy workflows and review rules.

## Build

Requires JDK 25 (toolchain auto-provisioned).

```sh
./gradlew build jacocoTestReport
```

This runs Kotest and ktlint for both modules. Each module writes its coverage report to `build/reports/jacoco/test/html/index.html`. The adapter tests use Hibernate and an in-memory H2 database.

## Lint

[ktlint](https://pinterest.github.io/ktlint/) runs through Gradle and in a versioned `pre-commit` hook. Enable the hook once per clone:

```sh
./gradlew installGitHooks
./gradlew ktlintCheck   # lint
./gradlew ktlintFormat  # auto-fix
```
