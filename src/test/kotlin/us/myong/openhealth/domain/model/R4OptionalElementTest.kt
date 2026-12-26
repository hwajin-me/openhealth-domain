package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.time.LocalTime
import java.time.OffsetDateTime

class R4OptionalElementTest :
    FunSpec({
        val concept = CodeableConcept(text = "Synthetic")
        val moment = ClinicalTime.At(OffsetDateTime.parse("2026-03-16T09:00:00+09:00"))
        val publication =
            Publication(Canonical(Namespace("urn:example:publication")), "Example", PublicationStatus.ACTIVE)

        test("observation value choices must match the types permitted by the definition") {
            val one = Quantity(BigDecimal.ONE)
            val cases =
                mapOf(
                    ObservationDataType.QUANTITY to ObservationResult.Measured(one),
                    ObservationDataType.CODEABLE_CONCEPT to ObservationResult.Coded(concept),
                    ObservationDataType.STRING to ObservationResult.Text("Text"),
                    ObservationDataType.BOOLEAN to ObservationResult.Flag(false),
                    ObservationDataType.INTEGER to ObservationResult.Count(0),
                    ObservationDataType.RANGE to ObservationResult.Range(QuantityRange(one)),
                    ObservationDataType.RATIO to ObservationResult.Proportion(Ratio(one, one)),
                    ObservationDataType.SAMPLED_DATA to ObservationResult.Sampled(SampledData(one, BigDecimal.ONE, 1)),
                    ObservationDataType.TIME to ObservationResult.TimeOfDay(LocalTime.NOON),
                    ObservationDataType.DATE_TIME to ObservationResult.Timed(moment),
                    ObservationDataType.PERIOD to ObservationResult.Timed(ClinicalPeriod(moment)),
                )
            val id = ObservationDefinitionId("test")
            cases.keys shouldBe ObservationDataType.entries.toSet()
            for ((type, result) in cases) {
                val definition = ObservationDefinition(id, concept, permittedDataTypes = immutableListOf(type))
                cases.forEach { (kind, choice) -> definition.permits(choice) shouldBe (type == kind) }
                definition.permits(null) shouldBe true
                definition.permits(ObservationResult.Absent(concept)) shouldBe true
                ObservationDefinition(id, concept).permits(result) shouldBe true
                shouldThrow<IllegalArgumentException> {
                    ObservationDefinition(id, concept, permittedDataTypes = immutableListOf(type, type))
                }
            }
        }

        test("search chains require reference parameters and XPath requires an explicit use") {
            fun search(
                type: SearchType,
                path: String? = null,
                usage: XPathUsage? = null,
                chains: ImmutableList<String> = immutableListOf(),
            ) = SearchParameter(
                SearchParameterId("search"),
                publication,
                "Search",
                Code("subject"),
                immutableListOf(Code("Observation")),
                type,
                xpath = path,
                xpathUsage = usage,
                chains = chains,
            )
            val names = immutableListOf("name")
            val ref = search(SearchType.REFERENCE, "f:Observation/f:subject", XPathUsage.NORMAL, names)
            ref.baseTypes.single() shouldBe R4ResourceType.OBSERVATION
            ref.chains shouldBe names
            shouldThrow<IllegalArgumentException> { search(SearchType.STRING, chains = names) }
            shouldThrow<IllegalArgumentException> { search(SearchType.REFERENCE, "f:Observation") }
            shouldThrow<IllegalArgumentException> { search(SearchType.REFERENCE, chains = immutableListOf("")) }
        }

        test("specializations cannot repeat paths while constraints may describe slices") {
            val first = ElementConstraint("Patient.identifier", 0, null)
            val second = ElementConstraint("Patient.identifier", 1, 1)

            fun structure(rule: TypeDerivation) =
                StructureDefinition(
                    StructureDefinitionId("structure"),
                    publication,
                    StructureKind.RESOURCE,
                    false,
                    Code("Patient"),
                    base = Canonical(Namespace("urn:example:base")),
                    elements = immutableListOf(first, second),
                    derivation = rule,
                    fhirVersion = R4Version.from(Code("4.0.1")),
                )
            structure(TypeDerivation.CONSTRAINT).fhirVersion?.code shouldBe Code("4.0.1")
            shouldThrow<IllegalArgumentException> { structure(TypeDerivation.SPECIALIZATION) }
            shouldThrow<IllegalArgumentException> { ElementConstraint("Patient.name", 2, 1) }
        }

        test("patch formats and endpoint MIME types require media types even when capability aliases are allowed") {
            fun capability(format: String) =
                CapabilityStatement(
                    CapabilityStatementId("statement"),
                    publication,
                    moment,
                    CapabilityKind.INSTANCE,
                    Code("4.0.1"),
                    immutableListOf(Code("json")),
                    patchFormats = immutableListOf(Code(format)),
                )

            fun endpoint(mime: String) =
                Endpoint(
                    EndpointId("endpoint"),
                    EndpointStatus.ACTIVE,
                    Coding(Code("rest")),
                    immutableListOf(concept),
                    Namespace("https://example.org"),
                    mimeTypes = immutableListOf(Code(mime)),
                )
            capability("application/json-patch+json").patchFormats.size shouldBe 1
            endpoint("application/fhir+json").mimeTypes.size shouldBe 1
            shouldThrow<IllegalArgumentException> { capability("json") }
            shouldThrow<IllegalArgumentException> { endpoint("xml") }
        }

        test("product availability preserves an unknown status and codes use their own terminology systems") {
            fun status(available: Boolean?) =
                BiologicallyDerivedProduct(
                    BiologicallyDerivedProductId("product"),
                    ProductCategory.FLUID,
                    concept,
                    RecordLink(Patient::class, PatientId("subject")),
                    available = available,
                ).status
            status(null) shouldBe null
            status(true) shouldBe ProductStatus.AVAILABLE
            status(false) shouldBe ProductStatus.UNAVAILABLE
            val device =
                SupplyItemType.DEVICE
                    .concept()
                    .codings
                    .single()
            device.system shouldBe Namespace("http://terminology.hl7.org/CodeSystem/supply-item-type")
            val improve =
                ImprovementNotation.INCREASE
                    .concept()
                    .codings
                    .single()
            improve.system shouldBe Namespace("http://terminology.hl7.org/CodeSystem/measure-improvement-notation")
            val graph = GraphLink(Code("Observation.subject"), Code("Patient"))
            graph.targetType shouldBe R4ResourceType.PATIENT
            shouldThrow<IllegalArgumentException> { graph.copy(target = Code("unknown")) }
        }
    })
