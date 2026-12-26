package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private fun bindings(file: String): Map<String, List<String>> =
    requireNotNull(R4Type::class.java.getResourceAsStream("/$file")).bufferedReader().useLines { lines ->
        lines.associate { line ->
            val (key, values) = line.split('\t')
            key to values.split(' ')
        }
    }

class R4EnumBindingTest :
    FunSpec({
        val additional = bindings("r4-additional-bindings.tsv")
        val sets = bindings("r4-bindings.tsv") + additional
        val codes =
            mapOf(
                "audit-event-action" to AuditAction.entries.map { it.code },
                "audit-event-outcome" to AuditOutcome.entries.map { it.code },
                "verificationresult-status" to VerificationStatus.entries.map { it.code },
                "sequence-type" to SequenceType.entries.map { it.code },
                "encounter-status" to EncounterStatus.entries.map { it.code },
                "episode-of-care-status" to EpisodeStatus.entries.map { it.code },
                "resource-types" to R4ResourceType.entries.map { it.code },
                "data-types" to R4DataType.entries.map { it.code },
                "abstract-types" to R4AbstractType.entries.map { it.code },
                "FHIR-version" to R4Version.entries.map { it.code },
                "compartment-type" to CompartmentType.entries.map { it.code },
                "request-resource-types" to RequestResourceType.entries.map { it.code },
                "issue-type" to IssueType.entries.map { it.code },
                "variable-type" to EvidenceVariableType.entries.map { it.code },
                "trigger-type" to TriggerType.entries.map { it.code },
                "operation-parameter-use" to OperationParameterUse.entries.map { it.code },
                "message-significance-category" to MessageCategory.entries.map { it.code },
                "location-mode" to LocationMode.entries.map { it.code },
                "participantrequired" to ParticipantRequirement.entries.map { it.code },
                "adverse-event-severity" to AdverseEventSeverity.entries.map { it.code },
                "adverse-event-outcome" to AdverseEventOutcome.entries.map { it.code },
                "supplydelivery-type" to SupplyItemType.entries.map { it.code },
                "measure-improvement-notation" to ImprovementNotation.entries.map { it.code },
                "organization-role" to AffiliationRole.entries.map { it.code },
                "organization-type" to OrganizationType.entries.map { it.code },
                "location-physical-type" to LocationPhysicalType.entries.map { it.code },
                "code-search-support" to CodeSearchSupport.entries.map { it.code },
                "codesystem-hierarchy-meaning" to HierarchyMeaning.entries.map { it.code },
                "messageheader-response-request" to MessageResponseRequest.entries.map { it.code },
                "metric-color" to MetricColor.entries.map { it.code },
                "metric-operational-status" to MetricOperationalStatus.entries.map { it.code },
                "permitted-data-type" to ObservationDataType.entries.map { it.code },
                "product-status" to ProductStatus.entries.map { it.code },
                "search-comparator" to SearchComparator.entries.map { it.code },
                "search-modifier-code" to SearchModifier.entries.map { it.code },
                "search-xpath-usage" to XPathUsage.entries.map { it.code },
                "type-derivation-rule" to TypeDerivation.entries.map { it.code },
                "v3-ConfidentialityClassification" to Confidentiality.entries.map { it.code },
                "spdx-license" to R4License.entries.map { it.code },
                "practitioner-role-system" to PractitionerRoleCode.entries.map { it.code },
            )
        test("all extra terminology snapshots are exercised") {
            codes.keys.containsAll(additional.keys) shouldBe true
        }
        codes.forEach { (key, entries) ->
            test("R4 $key codes retain all official spellings with no duplicates") {
                entries.map { it.value }.sorted() shouldBe sets.getValue(key).sorted()
                entries.distinct().size shouldBe entries.size
            }
        }

        test("abbreviated bindings preserve the meaning of each domain value") {
            AuditAction.READ.code.value shouldBe "R"
            AuditOutcome.SERIOUS_FAILURE.code.value shouldBe "8"
            AuditOutcome.MAJOR_FAILURE.code.value shouldBe "12"
            VerificationStatus.REQUIRED.code.value shouldBe "req-revalid"
            VerificationStatus.REVALIDATION_FAILED.code.value shouldBe "reval-fail"
            SequenceType.AMINO_ACID.code.value shouldBe "aa"
            EncounterStatus.ON_LEAVE.code.value shouldBe "onleave"
            EpisodeStatus.ON_HOLD.code.value shouldBe "onhold"
        }

        test("resource, abstract and data types are disjoint and resolve case sensitively") {
            val all = R4ResourceType.entries + R4DataType.entries + R4AbstractType.entries
            all.size shouldBe 213
            all.forEach { R4Type.from(it.code) shouldBe it }
            R4Type.from(Code("patient")) shouldBe null
            R4Type.from(Code("DateTime")) shouldBe null
            R4Type.from(Code("CustomType")) shouldBe null
            R4Version.entries.forEach { R4Version.from(it.code) shouldBe it }
            R4Version.from(Code("4.0.01")) shouldBe null
        }

        test("arguments and required issue codes keep the input values and expose typed meanings") {
            val argument = OperationArgument(Code("value"), true, Code("dateTime"))
            argument.parameterType shouldBe R4DataType.DATE_TIME
            argument.use shouldBe OperationParameterUse.IN
            argument.copy(input = false, type = Code("Patient")).use shouldBe OperationParameterUse.OUT
            shouldThrow<IllegalArgumentException> { argument.copy(type = Code("patient")) }
            val issue = OperationIssue(OperationSeverity.ERROR, Code("not-found"))
            issue.issueType shouldBe IssueType.NOT_FOUND
            shouldThrow<IllegalArgumentException> { issue.copy(code = Code("not_found")) }
        }

        test("data, named and periodic events enforce their own trigger constraints") {
            val trigger = ClinicalTrigger(Code("data-added"), dataType = Code("Patient"))
            trigger.dataRequirement shouldBe R4ResourceType.PATIENT
            trigger.triggerType shouldBe TriggerType.DATA_ADDED
            val named = ClinicalTrigger(Code("named-event"), Code("custom"))
            named.triggerType shouldBe TriggerType.NAMED_EVENT
            shouldThrow<IllegalArgumentException> { named.copy(name = null) }
            shouldThrow<IllegalArgumentException> { trigger.copy(dataType = null) }
            shouldThrow<IllegalArgumentException> { trigger.copy(dataType = Code("NotAType")) }
            shouldThrow<IllegalArgumentException> { ClinicalTrigger(Code("periodic")) }
            shouldThrow<IllegalArgumentException> { ClinicalTrigger(Code("unrecognized")) }
        }

        test("required adverse event terminology keeps translations but rejects missing or contradictory codes") {
            val local = Coding(Code("mild"), Namespace("urn:example:local"))
            val mild =
                AdverseEventSeverity.MILD
                    .concept()
                    .codings
                    .single()
            val severe =
                AdverseEventSeverity.SEVERE
                    .concept()
                    .codings
                    .single()

            fun adverse(severity: CodeableConcept) =
                AdverseEvent(
                    AdverseEventId("event"),
                    PatientId("patient"),
                    EventActuality.ACTUAL,
                    CodeableConcept(text = "Example"),
                    severity = severity,
                    outcome = AdverseEventOutcome.RESOLVED_WITH_SEQUELAE.concept(),
                )
            val translated = CodeableConcept(immutableListOf(mild, local), "Translated")
            val event = adverse(translated)
            event.severity shouldBe translated
            event.severityLevel shouldBe AdverseEventSeverity.MILD
            event.outcomeType shouldBe AdverseEventOutcome.RESOLVED_WITH_SEQUELAE
            shouldThrow<IllegalArgumentException> { adverse(CodeableConcept(immutableListOf(local))) }
            shouldThrow<IllegalArgumentException> { adverse(CodeableConcept(immutableListOf(mild, severe))) }
            shouldThrow<IllegalArgumentException> { adverse(CodeableConcept(text = "mild")) }
        }
    })
