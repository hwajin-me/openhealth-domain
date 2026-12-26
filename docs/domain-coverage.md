# Shared FHIR, EMR and AI domain

The [HL7 R4 4.0.1 resource index](https://hl7.org/fhir/R4/resourcelist.html) is the scope for this module. The [test fixture](../src/test/resources/r4-resource-types.txt) contains the 146 concrete names from the [resource type code system](https://hl7.org/fhir/R4/codesystem-resource-types.json). `Resource` and `DomainResource` are abstract. All types below live in one shared Kotlin package.

Each linked class represents the domain concepts and selected business rules for that resource. `List` maps to `ClinicalList`. `Schedule` maps to `AppointmentSchedule` because `Schedule` already represents dosage timing. [ResourceCoverageTest](../src/test/kotlin/us/myong/openhealth/domain/model/ResourceCoverageTest.kt) checks class coverage, identity, domain fields and public setter exposure. It does not certify complete element coverage, terminology bindings, KR Core profiles or lossless round trips. A source adapter must retain the original resource for fields it cannot represent.

## R4 contract tests

The [medical terminology catalog](terminology.md) lists the sources, release scope and verification procedure for local and standard terms. The original `Coding` carries code system, version, display and user selection.

[R4ContractTest](../src/test/kotlin/us/myong/openhealth/domain/model/R4ContractTest.kt) constructs each resource using [synthetic examples](../src/test/kotlin/us/myong/openhealth/domain/model/R4Samples.kt). It checks the concrete type, ID, equality after reconstruction, absence of pending events and mapped values. The tests run offline.

- [Required elements](../src/test/resources/r4-required.tsv) lists 306 direct children with a minimum cardinality of one in the [R4 resource definitions](https://hl7.org/fhir/R4/profiles-resources.json). Each row gives the resource, element, maximum, Kotlin property path and required binding where applicable. The tests reject empty collections for 29 direct list mappings. `Linkage.item` is represented by a required source and separate alternative and historical links.
- The [code sets](../src/test/resources/r4-bindings.tsv) cover 66 bindings from the [R4 terminology bundle](https://hl7.org/fhir/R4/valuesets.json) and resource type code system. Tests compare enum codes with the expected set and check sample values for `Code` properties. A transport adapter still has to map each code.
- [R4EnumBindingTest](../src/test/kotlin/us/myong/openhealth/domain/model/R4EnumBindingTest.kt) compares 40 enums against those fixtures and [34 additional code sets](../src/test/resources/r4-additional-bindings.tsv). [R4Type](../src/main/kotlin/us/myong/openhealth/domain/model/R4Type.kt) resolves 148 resource names, 63 data types and two abstract types by exact spelling. [BoundCode](../src/main/kotlin/us/myong/openhealth/domain/model/BoundCode.kt) covers request kinds, trigger types, issue codes, parameter direction, participant requirements and other finite sets. Original `Code` properties remain available. Constructors now reject unrecognized values for these required bindings. Adapters should report invalid input and retain its original spelling for review.
- [Optional element tests](../src/test/kotlin/us/myong/openhealth/domain/model/R4OptionalElementTest.kt) cover the 11 [permitted observation types](https://hl7.org/fhir/R4/valueset-permitted-data-type.html), search chains and XPath rules, structure derivation, product availability and media types. Use `ObservationDefinition.permits` when applying a definition to a result. Missing results remain distinct from measured values. The [confidentiality classification](https://hl7.org/fhir/R4/v3/ConfidentialityClassification/vs.html) and [SPDX license](https://hl7.org/fhir/R4/valueset-spdx-license.html) fixtures use the R4 publication. License identifiers are frozen to that release.
- The [directory codes](../src/main/kotlin/us/myong/openhealth/domain/model/DirectoryCodes.kt) recognize the HL7 practitioner-role code system and selected R4 organization, affiliation and physical location vocabularies. Local codes, specialities, identifiers, translations and free text stay intact. Recognition uses both system and code. The practitioner-role fixture covers the HL7 system alone. The complete [PractitionerRole.code](https://hl7.org/fhir/R4/practitionerrole-definitions.html#PractitionerRole.code) example binding permits other systems. [Location.mode](https://hl7.org/fhir/R4/valueset-location-mode.html) has a closed set. Questionnaire answer values support `open-choice`. Structural group and display items lie outside the answer model.
- [R4Codes](../src/main/kotlin/us/myong/openhealth/domain/model/R4Codes.kt) checks resource names, version codes and MIME type and subtype syntax. [CapabilityStatement.format](https://hl7.org/fhir/R4/capabilitystatement-definitions.html#CapabilityStatement.format) also permits `json`, `xml` and `ttl`. [Binary.contentType](https://hl7.org/fhir/R4/binary-definitions.html#Binary.contentType) requires a media type. An adapter must handle media parameters and registration checks.
- [R4InvariantTest](../src/test/kotlin/us/myong/openhealth/domain/model/R4InvariantTest.kt) exercises invalid input and cross-field rules. `TaskIntent` accepts `UNKNOWN` and rejects `DIRECTIVE`. The constructor accepting `RequestIntent` remains available for shared intent codes.

The fixtures check domain representations. Use an exchange validator for nested elements, extensions, profiles, terminology expansion and serialized documents. A mandatory business field in a local workflow can be optional in base R4.

## Doctors, hospitals and outpatient visits

[FacilityDetails](../src/main/kotlin/us/myong/openhealth/domain/model/FacilityDetails.kt) keeps the six [legacy facility categories](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/185_facility_type_i18n.sql) separate from the [public directory fields](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/064_organization_public_data.sql). Physician counts can be partial. An omitted count remains unknown. Import updates require a newer source timestamp and a matching existing YKIHO identifier when present. [Organization](../src/main/kotlin/us/myong/openhealth/domain/model/Organization.kt) checks the full proposed parent chain for cycles. Use [directory ports](../src/main/kotlin/us/myong/openhealth/domain/port/FacilityDirectory.kt) to load versioned records and reconcile ambiguous matches.

[DoctorDirectory](../src/main/kotlin/us/myong/openhealth/domain/service/DoctorDirectory.kt) resolves a practitioner and a coded doctor role at a facility or its direct department. The caller can require a specific coded qualification. The resulting `DoctorAssignment` captures the service date and IDs for [treating institutions](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/219_condition_hospitals_events.sql), referrals, notes and prescriptions. Existing physician and facility names remain valid without a directory match. License verification and access decisions belong to the host.

Use [OutpatientBooking.book](../src/main/kotlin/us/myong/openhealth/domain/service/OutpatientBooking.kt) for a single-doctor visit. Supply the facility time zone and current snapshots. It checks [schedule actors](https://hl7.org/fhir/R4/schedule-definitions.html#Schedule.actor), department, service, room, participation, planning horizon, role and requested credential for the entire slot. A weekly schedule must cover the visit without gaps. Explicit closures override hours. When hours are unknown, an explicit free slot can still be used. Inactive records, abstract rooms and overbooked slots are rejected. Save the appointment and slot together in one version-checked transaction. The general `Appointment.book` operation checks the appointment and slot only.

## People and identity

[Person](../src/main/kotlin/us/myong/openhealth/domain/model/Person.kt) extends the legacy [identity and name model](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/openhealth-domain/src/main/kotlin/us/myong/openhealth/domain/person/domain/Person.kt) with identifiers, activity, links and a revision history. [R4 Person.link.target](https://hl7.org/fhir/R4/person-definitions.html#Person.link.target) supports Patient, Practitioner, RelatedPerson and Person. Self-links and multiple links to the same target are rejected. A related person's patient is the subject of the relationship. The related person's own details must come from a link to that RelatedPerson record.

- Use [PersonDetails](../src/main/kotlin/us/myong/openhealth/domain/model/PersonDetails.kt) for names, birth date, administrative gender, contact points and addresses. Keep supplied display text and explicitly choose family-first or given-first order for components. Default lookups exclude historical entries. For a contact system, the lowest valid [R4 rank](https://hl7.org/fhir/R4/datatypes.html#ContactPoint) wins, followed by unranked entries in source order.
- [PersonMatching](../src/main/kotlin/us/myong/openhealth/domain/service/PersonMatching.kt) checks a current identifier within its issuing namespace. A partial birth date conflicts only when the calendar ranges are disjoint. Review all candidates, including a single match. Rejection and cancellation remain in [identity history](../src/main/kotlin/us/myong/openhealth/domain/model/IdentityReconciliation.kt). Existing patient assignments and personal connections stay in place until a separate migration reconciles ownership.
- Use `PersonEdit` with the expected person revision, a human actor, request ID and reason. Revision numbers start at one and are independent of the storage version. Preserve identifiers by retiring them. The history records actions, field names and link references. Store each [snapshot](../src/main/kotlin/us/myong/openhealth/domain/model/Person.kt) separately if historical values are needed.
- [PersonManagement.review](../src/main/kotlin/us/myong/openhealth/domain/service/PersonManagement.kt) compares an active linked role with the source. Profiles use their existing patient link. Authorize both reads, then call `apply` with a nonempty subset of differences. A selected list replaces that whole list. Missing values, a less precise birth date, and unknown gender cannot erase known data. Changed source revisions, changed target details and expired relationships require a new review. Clinical status, emergency contacts, credentials and profile preferences remain role-specific.
- [Patient care teams](../src/main/kotlin/us/myong/openhealth/domain/model/Patient.kt) group emergency contacts, general practitioners and the managing organization. `holdsQualification` checks recorded credentials. `holdsQualificationOn` and `PractitionerRole.isAssignedTo` check the date and active flags. Neither check grants chart access.

The [directory ports](../src/main/kotlin/us/myong/openhealth/domain/port/PersonDirectory.kt) return versioned snapshots. The host authenticates actors, checks permissions and persists updates and outbox events with optimistic concurrency control. A review contains personal values and should remain transient. Rehydrating a person validates its revision chain without publishing events again.

## Personal profiles and connections

The legacy [family schema](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/006_family_member.sql) and [member model](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/modules/family/domain/entities/family.entity.ts) allow a member to exist independently. [PersonalProfile](../src/main/kotlin/us/myong/openhealth/domain/model/PersonalProfile.kt) uses the original member ID for its local identity. A member can keep notes and check in before linking a patient. Link a local chart with a human decision or apply a confirmed identity reconciliation. Existing chart assignments require separate reconciliation. [Family](../src/main/kotlin/us/myong/openhealth/domain/model/Family.kt) stores only membership, relationship and order. Removing a member leaves their records intact. Applications authenticate the caller and evaluate chart access separately.

The [collection dispatcher](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/services/collection-dispatcher.ts) supplies MyHealthWay, InBody, Medicheck, Ssoccare, Gov24, HIRA, Hyundai Card and PayInfo identifiers. The [device schema](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/164_device_integrations.sql) adds Garmin, Fitbit, Withings, Polar and Strava. The registry also covers [Apple Health](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/services/apple-health-import.ts) and NHIS. Payment sources accept invoice and payment references only. Provider codes describe supported domain inputs. The host supplies clients and credential storage.

1. Create a [connection](../src/main/kotlin/us/myong/openhealth/domain/model/PersonalConnection.kt) through `profile.connect`. Save the registration and connection atomically. Reauthorize the same registration after revocation or profile deactivation. Scheduled collection requires explicit opt-in. Expiry is exclusive.
2. Start one collection and persist it before calling the [collector port](../src/main/kotlin/us/myong/openhealth/domain/port/PersonalRepositories.kt). Create the batch through `request.newBatch()`. Use the request's provider namespace and patient ID. Reconcile shared directory entries separately.
3. Reload the profile and connection and check their versions. Complete the matching batch in the same transaction as its accepted records and outbox events. Completion seals the batch. Only success advances the next collection's lower bound to the previous start. Review, failure and cancellation preserve the earlier bound. Revocation cancels an in-flight request.
4. Restore [connection state](../src/main/kotlin/us/myong/openhealth/domain/model/PersonalConnectionState.kt) against the persisted profile. Check registration, subject, activation, timing and sequence. Restore emits no new events. Only trusted persistence adapters should supply snapshots.

Storage adapters enforce unique patient links, a single registration per patient and provider, one check-in per member and local day, and one open fast per subject. Keep history by connection and sequence. Never put provider passwords, tokens, certificates or national identifiers in connection events.

## Personal journal and goals

[SymptomEntry](../src/main/kotlin/us/myong/openhealth/domain/model/SymptomEntry.kt) retains the [personal journal](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/127_symptom_entries.sql) symptom, site, optional 1–10 severity, frequency, duration and notes. `DailyCheckIn` supports symptom-only entries before a chart exists. To associate a check-in with a [tracked condition](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/217_condition_symptom_logs.sql), supply the linked profile and the original time with its offset to `MemberCondition.recordSymptoms`. It verifies member, patient and day, rejects a second association with the same condition and retains a snapshot across subsequent edits.

| Legacy feature | Shared domain behavior |
| --- | --- |
| [Daily check-in](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/162_daily_checkin.sql) and [mood](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/159_mood_tracking.sql) | [DailyCheckIn](../src/main/kotlin/us/myong/openhealth/domain/model/DailyCheckIn.kt) groups mood and energy scores from 1 to 5 with optional sleep, weight, notes and tags. Self-reported weight becomes a preliminary date-only observation. Reconcile conflicting imports before amending the entry. |
| [Health notes](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/029_health_notes.sql) | [PersonalNote](../src/main/kotlin/us/myong/openhealth/domain/model/PersonalNote.kt) links current documents and a summary whose evidence identifies the exact note revision. Editing the note clears the summary link. |
| [Custom measurements](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/163_custom_measurements.sql) | [PersonalMetric](../src/main/kotlin/us/myong/openhealth/domain/model/PersonalMetric.kt) creates observations with a local code, original unit and stable sample ID. Retiring a metric preserves previous observations. |
| [Hydration](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/160_hydration_tracking.sql) and [fasting](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/161_fasting_tracking.sql) | [HydrationPlan](../src/main/kotlin/us/myong/openhealth/domain/model/HydrationPlan.kt) selects the effective daily goal and records actual consumption as nutrition intake. [FastingSession](../src/main/kotlin/us/myong/openhealth/domain/model/FastingSession.kt) measures elapsed time across offset changes. |
| [Goals](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/routes/health-goals.ts) and [streaks](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/151_health_goals_streaks.sql) | [PersonalGoals](../src/main/kotlin/us/myong/openhealth/domain/service/PersonalGoals.kt) evaluates a single numeric or frequency target. Supply the member's local date. Weeks start on Monday. Duplicate workout source keys count once. Observation frequency requires the target measure and at least one supplied value. Consistent same-day replays count once. Intervals use their source start day. If the same ID points to different sources or a sample has incompatible dates or eligibility, reconcile its history before counting observations, meals or workouts. Include adjacent dates when loading potential corrections. See the [UI and performance review](ui-performance-review.md) for regression cases. The exact target determines achievement even if the displayed percentage rounds up. `Goal.recognize` emits one event. [HealthStreak](../src/main/kotlin/us/myong/openhealth/domain/model/HealthStreak.kt) recomputes distinct check-in days, allowing the current day to remain open. |

## Measurements and daily summaries

[VitalReading](../src/main/kotlin/us/myong/openhealth/domain/model/VitalReading.kt) creates preliminary observations using [R4 vital sign codes](https://hl7.org/fhir/R4/observation-vitalsigns.html) and explicit UCUM units. A pressure panel carries separate systolic and diastolic components. A missing component requires a reason. Temperature can retain degrees Celsius or Fahrenheit. Device readings keep the source and manual readings use the observation ID for deduplication.

[ActivitySample](../src/main/kotlin/us/myong/openhealth/domain/model/ActivitySample.kt) records interval increments for steps and flights climbed. Split counts at local midnight before import. An interval ending exactly at midnight belongs to the preceding day. Reconcile overlapping increments for the same metric and overlapping workout sessions before requesting daily totals. Zero is a reported measurement.

[MeasurementSource](../src/main/kotlin/us/myong/openhealth/domain/model/MeasurementSource.kt) preserves the patient, provider, device, sample ID and original offsets. Supply a stable source ID where available. [ImportBatch](../src/main/kotlin/us/myong/openhealth/domain/model/ImportBatch.kt) scopes identity by record type and measurement channel. A missing ID falls back to the full start instant. Two readings on one calendar day can coexist. Changed content under a time-based key requires review. Once a key has a review decision in a delivery, all later items for that key in the same batch also require review. Earlier decisions remain in the history. Consult the final batch counts before applying changes. Use the typed classification methods so `coverage(patientId)` includes single readings and ECG-only imports.

| Source data | Domain rules |
| --- | --- |
| InBody | [BodyComposition](../src/main/kotlin/us/myong/openhealth/domain/model/BodyComposition.kt) separates measurements by metric and body region. Targets and signed adjustments stay separate from observations and daily measurement counts. Supply a single panel ID and a distinct term for each component. |
| Exercise | [WorkoutSession](../src/main/kotlin/us/myong/openhealth/domain/model/WorkoutSession.kt) checks repetitions and load, bounds active time and keeps route points in chronological order within the session. |
| Sleep | [SleepSession](../src/main/kotlin/us/myong/openhealth/domain/model/SleepSession.kt) keeps gaps unclassified and rejects overlapping stages. |
| Food and water | [NutritionIntake](../src/main/kotlin/us/myong/openhealth/domain/model/NutritionIntake.kt) preserves recorded quantities and missing nutrient values. |
| ECG and other waveforms | [SampledData](../src/main/kotlin/us/myong/openhealth/domain/model/SampledData.kt) follows [R4 SampledData](https://hl7.org/fhir/R4/datatypes.html#SampledData). The sampling period is in milliseconds. The dimensions determine the sample group size. Error and detection-limit markers remain distinct from numeric zero. |

Use [DailyHealthSummary.from](../src/main/kotlin/us/myong/openhealth/domain/model/DailyHealthSummary.kt) after reconciling source records. It groups sleep by the local wake date and other records by the local start date. It rejects mixed patients, duplicate samples and overlapping sleep, workout or same-metric activity intervals involving the selected day. Supply adjacent records that can overlap in absolute time, including records with different source offsets. The projection cannot detect missing records or duplicates outside the supplied set. Totals include only reported quantities and stay absent if no value was recorded. The application supplies source parsers, terminology mappings and fingerprints for InBody and Apple Health exports.

## Imaging and report issuance

The [study directory](../src/main/kotlin/us/myong/openhealth/domain/port/ImagingStudyRepository.kt) separates local record IDs from DICOM UIDs. A registered study accepts series with distinct UIDs and compatible modalities. Making it available requires an instance or retrieval endpoint. Existing [R4 studies](https://hl7.org/fhir/R4/imagingstudy.html) may arrive with partial metadata. `listedInstances` counts only the supplied instances.

[RadiologyFinding](../src/main/kotlin/us/myong/openhealth/domain/model/RadiologyFinding.kt) links one or more original frames, a body site, laterality, measured size and optional [window and annotation](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/025_imaging_finding_images.sql). Report issuance rejects future acquisitions and attachments, unresolved frames, repeated study, series or SOP instance UIDs across linked studies and conflicting unilateral findings. A date with no zone is rejected only when it is definitely later than issuance. A shared modality or SOP class is allowed. Create imaging evidence from the source snapshot using `AnalysisEvidence.fromStudy`, `fromFrame`, `fromMedia` or `fromSegment`. Recreate it through those factories on reload. Bare image references and public copies cannot establish the source patient, availability or bounds. For DICOM-derived media, pass the original study to `AnalysisEvidence.fromMedia` or `fromSegment`. Each analysis pins a single version per source. [Mesh and segmentation metadata](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/154_imaging_3d_segmentation.sql) must agree with the study evidence and analysis kind. Pixel data and generated files stay in external storage.

[Observation](../src/main/kotlin/us/myong/openhealth/domain/model/Observation.kt) exposes observation, document, study, media, questionnaire response and molecular sequence references through `sources`. [ImagingStudy](../src/main/kotlin/us/myong/openhealth/domain/model/ImagingStudy.kt) resolves a series, instance and one-based frame number. [Media](../src/main/kotlin/us/myong/openhealth/domain/model/Media.kt) can link a derived recording to its source frame. [ReportIssuance](../src/main/kotlin/us/myong/openhealth/domain/service/ReportIssuance.kt) checks supplied report members, patient ownership, completion, frame and clip bounds and issuance time before changing the report. Applications resolve external references and enforce access to the underlying content.

## AI analysis and review

The [legacy queue](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/database/ai-analysis-queries.ts) and [AI entities](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/modules/ai/domain/entities/ai.entity.ts) inform these rules.

| Workflow | Ownership and constraints |
| --- | --- |
| Execution | [AIAnalysisJob](../src/main/kotlin/us/myong/openhealth/domain/model/AIAnalysisJob.kt) tracks a patient-scoped input reference, model, prompt revision, priority, due time and attempts. Claim a due job before creating a provider request. Failure requires an error code and increments the retry count. An explicit retry clears the previous attempt times and schedules the next attempt. |
| Evidence | [AIAnalysisArtifact](../src/main/kotlin/us/myong/openhealth/domain/model/AIAnalysisArtifact.kt) records the external result identifier and versioned evidence. Completion checks job, patient, model and time. [AIRecommendationTrace](../src/main/kotlin/us/myong/openhealth/domain/model/AIRecommendationTrace.kt) connects a recommendation to evidence, optional guideline references and confidence. |
| Review | [AIInsightReport](../src/main/kotlin/us/myong/openhealth/domain/model/AIInsightReport.kt) keeps the generated content reference and each human decision. A correction requires acceptance. Approval alone never creates a clinical diagnosis or prescription. |
| Prompts and sessions | [AIPrompt](../src/main/kotlin/us/myong/openhealth/domain/model/AIPrompt.kt) tracks template settings and revision. [AIConversation](../src/main/kotlin/us/myong/openhealth/domain/model/AIConversation.kt) orders messages, matches tool replies, counts tokens and rejects closure with outstanding calls. [AICallLog](../src/main/kotlin/us/myong/openhealth/domain/model/AICallLog.kt) stores operational metadata. |

The [provider port](../src/main/kotlin/us/myong/openhealth/domain/port/AIAnalysisRepository.kt) receives an immutable request. Retain `request.attempt` with each callback. Use `request.result(...)` for success and `job.fail(request.attempt, ...)` for failure. The first attempt has index zero. After a retry, late callbacks from an earlier attempt are rejected. Within a phase, progress cannot move backwards or change the total. Cancellation requires a reason and ends processing.

Evidence may select a study frame or a media segment. A recommendation created through the report can only cite evidence in that report. The application must authorize access, resolve input references, verify evidence ownership, store the result and invoke the completion transition. Keep raw patient content, model responses and provider credentials out of logs. See [persistence](persistence.md) for queue locking and transaction behavior.

## EMR operations

| Workflow | Entry point and behavior |
| --- | --- |
| Patient identity | [IdentityReconciliation](../src/main/kotlin/us/myong/openhealth/domain/model/IdentityReconciliation.kt) separates member, local patient, provider and exchange IDs. Review precedes linking, merging and splitting. The original patient remains in history. |
| Reception | [Appointment](../src/main/kotlin/us/myong/openhealth/domain/model/Appointment.kt) reserves a slot and checks ownership before release. [VisitQueue](../src/main/kotlin/us/myong/openhealth/domain/model/VisitQueue.kt) records arrivals, calls and departures by encounter. |
| Admission | [BedBoard](../src/main/kotlin/us/myong/openhealth/domain/model/BedBoard.kt) validates facility, occupancy and release times. [InpatientStay](../src/main/kotlin/us/myong/openhealth/domain/model/InpatientStay.kt) keeps assignment intervals and discharge disposition. |
| Longitudinal care | [MemberCondition](../src/main/kotlin/us/myong/openhealth/domain/model/MemberCondition.kt) tracks legacy status, diagnosis and treatment facilities, symptom scores, recurrence, relationships and follow-up dates. [Referral](../src/main/kotlin/us/myong/openhealth/domain/model/Referral.kt) retains legacy request and response codes. |
| Clinical notes | [ProgressNote](../src/main/kotlin/us/myong/openhealth/domain/model/ProgressNote.kt) keeps each signed SOAP version. [RecordHistory](../src/main/kotlin/us/myong/openhealth/domain/model/RecordHistory.kt) checks the previous version, actor, reason and request identity before change. Voided records keep their revision chain. |
| Consent | [ChartAccess](../src/main/kotlin/us/myong/openhealth/domain/service/ChartAccess.kt) checks patient, actor, scope, category, action, purpose and validity. Matching denials take precedence. Sensitive shared records require explicit selection. Adapters must authenticate actors and persist access events. |
| Medication review | [ConditionMedication](../src/main/kotlin/us/myong/openhealth/domain/model/ConditionMedication.kt) preserves source, dose, frequency, indication and treatment dates. [MedicationReconciliation](../src/main/kotlin/us/myong/openhealth/domain/service/MedicationReconciliation.kt) flags discrepancies for human review. |
| Import | [ImportBatch](../src/main/kotlin/us/myong/openhealth/domain/model/ImportBatch.kt) distinguishes new, changed, unchanged and review-required records. [ClinicalReview](../src/main/kotlin/us/myong/openhealth/domain/model/ClinicalReview.kt) keeps derived payment or AI evidence separate from clinical findings. |
| Finance | [Claim](../src/main/kotlin/us/myong/openhealth/domain/model/Claim.kt) requires a single primary coverage. [Invoice](../src/main/kotlin/us/myong/openhealth/domain/model/Invoice.kt) checks charge identity, currency and gross payment before settlement. |

Domain methods validate the supplied snapshots in memory. Storage adapters must persist the affected records together, enforce version checks across concurrent writers, retain source snapshots and dispatch audit events. A booking updates an appointment and a slot. A transfer updates the bed board and stay. This package does not connect to a live EMR.

Voiding a record or marking it in error requires a human actor and preserves its revision chain. One encounter cannot occupy multiple beds on the same board. Medication reconciliation checks whether a recorded non-use interval includes the review day. A partial year or month covers its calendar range. Missing timing remains eligible for review.

## Legacy migration decisions

The reference is [OpenHealth at fbc4377](https://github.com/myonghouse/openhealth/tree/fbc43778ab00b79f45afd647c63fffe393f2287b). These are integration boundaries for future migration.

- [Condition tracking](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/215_member_conditions.sql), [EMR features](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/222_emr_features.sql) and [relationship codes](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/224_condition_relations_and_enhancements.sql) use a local member condition. Notes, referrals and associated medication use `MemberConditionId`. Its optional `ConditionId` identifies a separate clinical diagnosis. Keep the legacy status progression independent of clinical verification.
- [Patient-scoped uniqueness](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/031_per_patient_fhir_unique.sql) and the [upsert implementation](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/database/fhir-upsert-queries.ts) use different keys for different tables. Import identity here includes provider, resource class and external ID, plus patient for clinical records. Unknown ownership, unexpected directory scope and conflicting repeated content require review. The source adapter must supply a stable fingerprint and resolve identity before classification.
- Legacy batch counts can conflate patients with identical external IDs. The domain counts decisions per resource class. It keeps `MedicationDispense` distinct from `MedicationStatement`. A collision on patient, code and effective time alone does not authorize overwriting an observation.
- [Study](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/228_dicom_studies_v2.sql) and [series](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/229_dicom_series_v2.sql) identifiers retain their hierarchy. A migrated study also retains its patient. Resolve the legacy imaging table discrepancy in the adapter.
- The [governance plan](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/plans/22-emr-governance-and-auditability.md) and [clinical migration plan](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/plans/23-clinical-domain-correctness.md) inform local workflow rules. Importing historical rows that lack a required value or a complete approval trail calls for reconciliation. Never infer a signature, consent, diagnosis or date from a missing field.

## Resource index

### People, organizations and care delivery

[Patient](../src/main/kotlin/us/myong/openhealth/domain/model/Patient.kt) ·
[Person](../src/main/kotlin/us/myong/openhealth/domain/model/Person.kt) ·
[RelatedPerson](../src/main/kotlin/us/myong/openhealth/domain/model/RelatedPerson.kt) ·
[Practitioner](../src/main/kotlin/us/myong/openhealth/domain/model/Practitioner.kt) ·
[PractitionerRole](../src/main/kotlin/us/myong/openhealth/domain/model/PractitionerRole.kt) ·
[Organization](../src/main/kotlin/us/myong/openhealth/domain/model/Organization.kt) ·
[OrganizationAffiliation](../src/main/kotlin/us/myong/openhealth/domain/model/OrganizationAffiliation.kt) ·
[Location](../src/main/kotlin/us/myong/openhealth/domain/model/Location.kt) ·
[HealthcareService](../src/main/kotlin/us/myong/openhealth/domain/model/HealthcareService.kt) ·
[Endpoint](../src/main/kotlin/us/myong/openhealth/domain/model/Endpoint.kt) ·
[Group](../src/main/kotlin/us/myong/openhealth/domain/model/Group.kt) ·
[CareTeam](../src/main/kotlin/us/myong/openhealth/domain/model/CareTeam.kt) ·
[VerificationResult](../src/main/kotlin/us/myong/openhealth/domain/model/VerificationResult.kt)

### Scheduling and work

[Schedule](../src/main/kotlin/us/myong/openhealth/domain/model/AppointmentSchedule.kt) ·
[Slot](../src/main/kotlin/us/myong/openhealth/domain/model/Slot.kt) ·
[Appointment](../src/main/kotlin/us/myong/openhealth/domain/model/Appointment.kt) ·
[AppointmentResponse](../src/main/kotlin/us/myong/openhealth/domain/model/AppointmentResponse.kt) ·
[Task](../src/main/kotlin/us/myong/openhealth/domain/model/Task.kt) ·
[Encounter](../src/main/kotlin/us/myong/openhealth/domain/model/Encounter.kt) ·
[EpisodeOfCare](../src/main/kotlin/us/myong/openhealth/domain/model/EpisodeOfCare.kt) ·
[Flag](../src/main/kotlin/us/myong/openhealth/domain/model/Flag.kt) ·
[List](../src/main/kotlin/us/myong/openhealth/domain/model/ClinicalList.kt) ·
[CarePlan](../src/main/kotlin/us/myong/openhealth/domain/model/CarePlan.kt) ·
[Goal](../src/main/kotlin/us/myong/openhealth/domain/model/Goal.kt) ·
[ServiceRequest](../src/main/kotlin/us/myong/openhealth/domain/model/ServiceRequest.kt) ·
[RequestGroup](../src/main/kotlin/us/myong/openhealth/domain/model/RequestGroup.kt) ·
[Communication](../src/main/kotlin/us/myong/openhealth/domain/model/Communication.kt) ·
[CommunicationRequest](../src/main/kotlin/us/myong/openhealth/domain/model/CommunicationRequest.kt)

### Clinical history and assessment

[Condition](../src/main/kotlin/us/myong/openhealth/domain/model/Condition.kt) ·
[AllergyIntolerance](../src/main/kotlin/us/myong/openhealth/domain/model/AllergyIntolerance.kt) ·
[AdverseEvent](../src/main/kotlin/us/myong/openhealth/domain/model/AdverseEvent.kt) ·
[Procedure](../src/main/kotlin/us/myong/openhealth/domain/model/Procedure.kt) ·
[ClinicalImpression](../src/main/kotlin/us/myong/openhealth/domain/model/ClinicalImpression.kt) ·
[FamilyMemberHistory](../src/main/kotlin/us/myong/openhealth/domain/model/FamilyMemberHistory.kt) ·
[DetectedIssue](../src/main/kotlin/us/myong/openhealth/domain/model/DetectedIssue.kt) ·
[RiskAssessment](../src/main/kotlin/us/myong/openhealth/domain/model/RiskAssessment.kt) ·
[BodyStructure](../src/main/kotlin/us/myong/openhealth/domain/model/BodyStructure.kt)

### Diagnostics and imaging

[Observation](../src/main/kotlin/us/myong/openhealth/domain/model/Observation.kt) ·
[ObservationDefinition](../src/main/kotlin/us/myong/openhealth/domain/model/ObservationDefinition.kt) ·
[DiagnosticReport](../src/main/kotlin/us/myong/openhealth/domain/model/DiagnosticReport.kt) ·
[Specimen](../src/main/kotlin/us/myong/openhealth/domain/model/Specimen.kt) ·
[SpecimenDefinition](../src/main/kotlin/us/myong/openhealth/domain/model/SpecimenDefinition.kt) ·
[ImagingStudy](../src/main/kotlin/us/myong/openhealth/domain/model/ImagingStudy.kt) ·
[Media](../src/main/kotlin/us/myong/openhealth/domain/model/Media.kt) ·
[MolecularSequence](../src/main/kotlin/us/myong/openhealth/domain/model/MolecularSequence.kt)

### Medications and prevention

[Medication](../src/main/kotlin/us/myong/openhealth/domain/model/Medication.kt) ·
[MedicationKnowledge](../src/main/kotlin/us/myong/openhealth/domain/model/MedicationKnowledge.kt) ·
[MedicationRequest](../src/main/kotlin/us/myong/openhealth/domain/model/MedicationRequest.kt) ·
[MedicationDispense](../src/main/kotlin/us/myong/openhealth/domain/model/MedicationDispense.kt) ·
[MedicationAdministration](../src/main/kotlin/us/myong/openhealth/domain/model/MedicationAdministration.kt) ·
[MedicationStatement](../src/main/kotlin/us/myong/openhealth/domain/model/MedicationStatement.kt) ·
[Immunization](../src/main/kotlin/us/myong/openhealth/domain/model/Immunization.kt) ·
[ImmunizationEvaluation](../src/main/kotlin/us/myong/openhealth/domain/model/ImmunizationEvaluation.kt) ·
[ImmunizationRecommendation](../src/main/kotlin/us/myong/openhealth/domain/model/ImmunizationRecommendation.kt) ·
[NutritionOrder](../src/main/kotlin/us/myong/openhealth/domain/model/NutritionOrder.kt) ·
[VisionPrescription](../src/main/kotlin/us/myong/openhealth/domain/model/VisionPrescription.kt)

### Products and substances

[MedicinalProduct](../src/main/kotlin/us/myong/openhealth/domain/model/MedicinalProduct.kt) ·
[MedicinalProductAuthorization](../src/main/kotlin/us/myong/openhealth/domain/model/MedicinalProductAuthorization.kt) ·
[MedicinalProductContraindication](../src/main/kotlin/us/myong/openhealth/domain/model/MedicinalProductContraindication.kt) ·
[MedicinalProductIndication](../src/main/kotlin/us/myong/openhealth/domain/model/MedicinalProductIndication.kt) ·
[MedicinalProductIngredient](../src/main/kotlin/us/myong/openhealth/domain/model/MedicinalProductIngredient.kt) ·
[MedicinalProductInteraction](../src/main/kotlin/us/myong/openhealth/domain/model/MedicinalProductInteraction.kt) ·
[MedicinalProductManufactured](../src/main/kotlin/us/myong/openhealth/domain/model/MedicinalProductManufactured.kt) ·
[MedicinalProductPackaged](../src/main/kotlin/us/myong/openhealth/domain/model/MedicinalProductPackaged.kt) ·
[MedicinalProductPharmaceutical](../src/main/kotlin/us/myong/openhealth/domain/model/MedicinalProductPharmaceutical.kt) ·
[MedicinalProductUndesirableEffect](../src/main/kotlin/us/myong/openhealth/domain/model/MedicinalProductUndesirableEffect.kt) ·
[BiologicallyDerivedProduct](../src/main/kotlin/us/myong/openhealth/domain/model/BiologicallyDerivedProduct.kt) ·
[Substance](../src/main/kotlin/us/myong/openhealth/domain/model/Substance.kt) ·
[SubstanceNucleicAcid](../src/main/kotlin/us/myong/openhealth/domain/model/SubstanceNucleicAcid.kt) ·
[SubstancePolymer](../src/main/kotlin/us/myong/openhealth/domain/model/SubstancePolymer.kt) ·
[SubstanceProtein](../src/main/kotlin/us/myong/openhealth/domain/model/SubstanceProtein.kt) ·
[SubstanceReferenceInformation](../src/main/kotlin/us/myong/openhealth/domain/model/SubstanceReferenceInformation.kt) ·
[SubstanceSourceMaterial](../src/main/kotlin/us/myong/openhealth/domain/model/SubstanceSourceMaterial.kt) ·
[SubstanceSpecification](../src/main/kotlin/us/myong/openhealth/domain/model/SubstanceSpecification.kt)

### Devices and supplies

[Device](../src/main/kotlin/us/myong/openhealth/domain/model/Device.kt) ·
[DeviceDefinition](../src/main/kotlin/us/myong/openhealth/domain/model/DeviceDefinition.kt) ·
[DeviceMetric](../src/main/kotlin/us/myong/openhealth/domain/model/DeviceMetric.kt) ·
[DeviceRequest](../src/main/kotlin/us/myong/openhealth/domain/model/DeviceRequest.kt) ·
[DeviceUseStatement](../src/main/kotlin/us/myong/openhealth/domain/model/DeviceUseStatement.kt) ·
[SupplyRequest](../src/main/kotlin/us/myong/openhealth/domain/model/SupplyRequest.kt) ·
[SupplyDelivery](../src/main/kotlin/us/myong/openhealth/domain/model/SupplyDelivery.kt)

### Billing, insurance and payment

[Account](../src/main/kotlin/us/myong/openhealth/domain/model/Account.kt) ·
[Coverage](../src/main/kotlin/us/myong/openhealth/domain/model/Coverage.kt) ·
[InsurancePlan](../src/main/kotlin/us/myong/openhealth/domain/model/InsurancePlan.kt) ·
[CoverageEligibilityRequest](../src/main/kotlin/us/myong/openhealth/domain/model/CoverageEligibilityRequest.kt) ·
[CoverageEligibilityResponse](../src/main/kotlin/us/myong/openhealth/domain/model/CoverageEligibilityResponse.kt) ·
[Claim](../src/main/kotlin/us/myong/openhealth/domain/model/Claim.kt) ·
[ClaimResponse](../src/main/kotlin/us/myong/openhealth/domain/model/ClaimResponse.kt) ·
[ExplanationOfBenefit](../src/main/kotlin/us/myong/openhealth/domain/model/ExplanationOfBenefit.kt) ·
[ChargeItem](../src/main/kotlin/us/myong/openhealth/domain/model/ChargeItem.kt) ·
[ChargeItemDefinition](../src/main/kotlin/us/myong/openhealth/domain/model/ChargeItemDefinition.kt) ·
[Invoice](../src/main/kotlin/us/myong/openhealth/domain/model/Invoice.kt) ·
[PaymentNotice](../src/main/kotlin/us/myong/openhealth/domain/model/PaymentNotice.kt) ·
[PaymentReconciliation](../src/main/kotlin/us/myong/openhealth/domain/model/PaymentReconciliation.kt) ·
[EnrollmentRequest](../src/main/kotlin/us/myong/openhealth/domain/model/EnrollmentRequest.kt) ·
[EnrollmentResponse](../src/main/kotlin/us/myong/openhealth/domain/model/EnrollmentResponse.kt) ·
[Contract](../src/main/kotlin/us/myong/openhealth/domain/model/Contract.kt)

### Documents and governance

[Composition](../src/main/kotlin/us/myong/openhealth/domain/model/Composition.kt) ·
[DocumentReference](../src/main/kotlin/us/myong/openhealth/domain/model/DocumentReference.kt) ·
[DocumentManifest](../src/main/kotlin/us/myong/openhealth/domain/model/DocumentManifest.kt) ·
[Binary](../src/main/kotlin/us/myong/openhealth/domain/model/Binary.kt) ·
[CatalogEntry](../src/main/kotlin/us/myong/openhealth/domain/model/CatalogEntry.kt) ·
[Consent](../src/main/kotlin/us/myong/openhealth/domain/model/Consent.kt) ·
[AuditEvent](../src/main/kotlin/us/myong/openhealth/domain/model/AuditEvent.kt) ·
[Provenance](../src/main/kotlin/us/myong/openhealth/domain/model/Provenance.kt) ·
[Linkage](../src/main/kotlin/us/myong/openhealth/domain/model/Linkage.kt) ·
[Questionnaire](../src/main/kotlin/us/myong/openhealth/domain/model/Questionnaire.kt) ·
[QuestionnaireResponse](../src/main/kotlin/us/myong/openhealth/domain/model/QuestionnaireResponse.kt)

### Research and evidence

[ResearchDefinition](../src/main/kotlin/us/myong/openhealth/domain/model/ResearchDefinition.kt) ·
[ResearchElementDefinition](../src/main/kotlin/us/myong/openhealth/domain/model/ResearchElementDefinition.kt) ·
[ResearchStudy](../src/main/kotlin/us/myong/openhealth/domain/model/ResearchStudy.kt) ·
[ResearchSubject](../src/main/kotlin/us/myong/openhealth/domain/model/ResearchSubject.kt) ·
[Evidence](../src/main/kotlin/us/myong/openhealth/domain/model/Evidence.kt) ·
[EvidenceVariable](../src/main/kotlin/us/myong/openhealth/domain/model/EvidenceVariable.kt) ·
[EffectEvidenceSynthesis](../src/main/kotlin/us/myong/openhealth/domain/model/EffectEvidenceSynthesis.kt) ·
[RiskEvidenceSynthesis](../src/main/kotlin/us/myong/openhealth/domain/model/RiskEvidenceSynthesis.kt)

### Clinical knowledge and quality

[Library](../src/main/kotlin/us/myong/openhealth/domain/model/Library.kt) ·
[ActivityDefinition](../src/main/kotlin/us/myong/openhealth/domain/model/ActivityDefinition.kt) ·
[EventDefinition](../src/main/kotlin/us/myong/openhealth/domain/model/EventDefinition.kt) ·
[PlanDefinition](../src/main/kotlin/us/myong/openhealth/domain/model/PlanDefinition.kt) ·
[GuidanceResponse](../src/main/kotlin/us/myong/openhealth/domain/model/GuidanceResponse.kt) ·
[Measure](../src/main/kotlin/us/myong/openhealth/domain/model/Measure.kt) ·
[MeasureReport](../src/main/kotlin/us/myong/openhealth/domain/model/MeasureReport.kt)

### Terminology

[CodeSystem](../src/main/kotlin/us/myong/openhealth/domain/model/CodeSystem.kt) ·
[ValueSet](../src/main/kotlin/us/myong/openhealth/domain/model/ValueSet.kt) ·
[ConceptMap](../src/main/kotlin/us/myong/openhealth/domain/model/ConceptMap.kt) ·
[NamingSystem](../src/main/kotlin/us/myong/openhealth/domain/model/NamingSystem.kt) ·
[TerminologyCapabilities](../src/main/kotlin/us/myong/openhealth/domain/model/TerminologyCapabilities.kt)

### Exchange, conformance and testing

[Basic](../src/main/kotlin/us/myong/openhealth/domain/model/Basic.kt) ·
[Bundle](../src/main/kotlin/us/myong/openhealth/domain/model/Bundle.kt) ·
[MessageDefinition](../src/main/kotlin/us/myong/openhealth/domain/model/MessageDefinition.kt) ·
[MessageHeader](../src/main/kotlin/us/myong/openhealth/domain/model/MessageHeader.kt) ·
[OperationOutcome](../src/main/kotlin/us/myong/openhealth/domain/model/OperationOutcome.kt) ·
[Parameters](../src/main/kotlin/us/myong/openhealth/domain/model/Parameters.kt) ·
[Subscription](../src/main/kotlin/us/myong/openhealth/domain/model/Subscription.kt) ·
[CapabilityStatement](../src/main/kotlin/us/myong/openhealth/domain/model/CapabilityStatement.kt) ·
[StructureDefinition](../src/main/kotlin/us/myong/openhealth/domain/model/StructureDefinition.kt) ·
[ImplementationGuide](../src/main/kotlin/us/myong/openhealth/domain/model/ImplementationGuide.kt) ·
[StructureMap](../src/main/kotlin/us/myong/openhealth/domain/model/StructureMap.kt) ·
[OperationDefinition](../src/main/kotlin/us/myong/openhealth/domain/model/OperationDefinition.kt) ·
[SearchParameter](../src/main/kotlin/us/myong/openhealth/domain/model/SearchParameter.kt) ·
[CompartmentDefinition](../src/main/kotlin/us/myong/openhealth/domain/model/CompartmentDefinition.kt) ·
[GraphDefinition](../src/main/kotlin/us/myong/openhealth/domain/model/GraphDefinition.kt) ·
[ExampleScenario](../src/main/kotlin/us/myong/openhealth/domain/model/ExampleScenario.kt) ·
[TestScript](../src/main/kotlin/us/myong/openhealth/domain/model/TestScript.kt) ·
[TestReport](../src/main/kotlin/us/myong/openhealth/domain/model/TestReport.kt)
