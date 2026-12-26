# Medical terminology

[MedicalCodeSystem](../src/main/kotlin/us/myong/openhealth/domain/model/MedicalCodeSystem.kt) recognizes 582 exact namespaces from the R4 terminology bundle, KR Core and OpenHealth catalogs. The [term registry](../src/main/kotlin/us/myong/openhealth/domain/model/MedicalTerms.kt) covers 1,746 codes in 18 enums. A recognized namespace can have many codes outside this snapshot. The lists below describe the scope of the generated catalogs.

| Source | Entries | Model |
| --- | ---: | --- |
| [OpenHealth KCD seed](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/commands/seed-disease-codes.ts) and [vaccination targets](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/097_vaccination_schedule_diseases.sql) | 226 + 15 | `KcdDiagnosis` and `KcdSymptom` for the R chapter |
| [Exercise condition references](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/147_exercise_contraindications.sql) | 13 | `ExerciseCondition` with the original local labels |
| [Lab catalog](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/011_loinc_code_table.sql), subsequent LOINC migrations and [KR vital signs](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.sources/kr-hl7/site/ValueSet-krcore-vital-signs-codes.json) | 303 + 31 | `LoincTerm` and `LegacyLabTerm` |
| [Hospital exams](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/073_checkup_procedure_catalog.sql) and later [additions](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/118_hospital_procedures.sql) | 242 | `CheckupProcedure` |
| [Initial exercises](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/086_exercise_item_catalog.sql) and [expanded catalog](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/172_exercise_catalog_expansion.sql) | 579 | `ExerciseTerm` |
| [Vaccines](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/082_vaccination_schedule.sql) and [allergens](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.legacy/src/migrations/135_allergen_catalog.sql) | 21 + 33 | `VaccineTerm` and `AllergenTerm` |
| KR Core facility, insurance, [department](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.sources/kr-hl7/site/CodeSystem-hira-medical-department.json), condition, procedure, vaccine and [qualification](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.sources/kr-hl7/site/CodeSystem-mohw-practitioner-qualification-types.json) | 229 | Seven Korean catalogs |
| [DICOM CID 29](https://dicom.nema.org/medical/dicom/current/output/chtml/part16/sect_CID_29.html) and [R4 laterality](https://hl7.org/fhir/R4/valueset-bodysite-laterality.html) | 51 + 3 | `ImagingModality` and `BodyLaterality` |

## Applying codes

Use `ImagingModality.CT.coding()`, `KcdSymptom.R51.concept()` or `CheckupProcedure.CT_CHEST.concept()` to create coded values. Check `Coding.medicalSystem`, `Coding.knownTerm` and `CodeableConcept.knownTerms` for exact matches. Keep the source coding even after recognition. The lookup uses the original namespace and case-sensitive code. It preserves translations, display, version, user selection and free text.

The generator checks the [LOINC Mod 10 digit](https://loinc.org/kb/users-guide/calculating-mod-10-check-digits/) on numeric lab codes. The 31 legacy entries that fail this check keep their exact spelling and label under `urn:openhealth:legacy-lab`. Use `LegacyLabTerm` for those entries. For example, `LegacyLabTerm.L13965_0` preserves `13965-0`. No replacement code is inferred. An incoming `http://loinc.org` coding with this value stays intact and has no `knownTerm`. A passing digit does not establish registry membership, status or clinical meaning.

Legacy KCD data has no confirmed edition. Its namespace is `urn:openhealth:kcd`. The [KR Core KCD-8 definition](https://github.com/myonghouse/openhealth/blob/fbc43778ab00b79f45afd647c63fffe393f2287b/.sources/kr-hl7/site/CodeSystem-kostat-kcd-8.json) declares `content = not-present`. Its URI is separate. A provider code that happens to share the same spelling is never automatically recoded. Legacy allergen identity uses category and original name. Clinical labels in the legacy seeds remain source labels. They do not imply a verified diagnosis, unit conversion, treatment recommendation or clinical equivalence.

The snapshot excludes unprovided and dynamically expanded terminology. For version-specific validation, supply a [ClinicalTerminology](../src/main/kotlin/us/myong/openhealth/domain/port/ClinicalTerminology.kt) adapter with access to the issuing registry. An unavailable registry or unknown release is a separate result from an unknown code. The domain retains unknown external codes.

## Reproducing the catalogs

Use a checkout of the linked OpenHealth revision `fbc43778ab00b79f45afd647c63fffe393f2287b`, the [HL7 R4 valuesets bundle](https://hl7.org/fhir/R4/valuesets.json) and the [DICOM CID 29 JSON](https://dicom.nema.org/medical/dicom/resources/valuesets/fhir/json/ValueSet-dicom-cid-29-AcquisitionModality.json) version `20231115`. The [generator](../scripts/generate-terminology.py) reads these files locally with Python 3. The comparison checks the Kotlin files and [test snapshot](../src/test/resources/medical-terms.tsv) without rewriting either.

```sh
python3 scripts/generate-terminology.py "$OPENHEALTH_CHECKOUT" "$R4_VALUESETS" "$DICOM_CID29" --check
```

Omit `--check` for an intentional catalog update. Review changed codes, systems and labels before use. [MedicalTerminologyTest](../src/test/kotlin/us/myong/openhealth/domain/model/MedicalTerminologyTest.kt) verifies exact lookups, distinct namespaces and unknown-code preservation offline.
