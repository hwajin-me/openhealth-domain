package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.time.LocalTime
import java.time.OffsetDateTime

class DomainValueTest :
    FunSpec({

        val patient = PatientId("patient")
        val link = Patient(patient).reference()
        val at = OffsetDateTime.parse("2026-01-02T10:00:00+09:00")
        val day = at.toLocalDate()
        val term = CodeableConcept(text = "Example")
        val source = Namespace("urn:example:source")
        val code = Code("example")
        val canonical = Canonical(source)
        val publication = Publication(canonical, "Example", PublicationStatus.DRAFT)
        val context =
            ActionContext(
                Identifier("request"),
                ActorType.OPERATOR,
                Identifier("author"),
                RecordSource.MANUAL,
                at.toInstant(),
                at.toInstant(),
            )

        test("group membership and availability do not allow duplicate entries") {
            val member = GroupMember(link)
            shouldThrow<IllegalArgumentException> {
                Group(GroupId("g"), GroupType.PERSON, true, members = immutableListOf(member, member))
            }
            val open = OpeningHours(immutableListOf(day.dayOfWeek), LocalTime.MIN, LocalTime.NOON)
            shouldThrow<IllegalArgumentException> { open.copy(opens = LocalTime.NOON) }
            shouldThrow<IllegalArgumentException> { open.copy(days = immutableListOf(day.dayOfWeek, day.dayOfWeek)) }
        }

        test("bed intervals, queue calls and discharge events retain the correct visit") {
            val bed = LocationId("bed")
            val encounter = EncounterId("e")
            val occupancy = BedOccupancy(InpatientStayId("stay"), encounter, patient)
            val entry = QueueEntry(encounter, patient, at, QueueStatus.WAITING)
            shouldThrow<IllegalArgumentException> { entry.copy(status = QueueStatus.CALLED) }
            shouldThrow<IllegalArgumentException> { BedAssignment(bed, at, at) }
            val event = PatientDischarged(patient, encounter, at, term)
            event.encounterId shouldBe occupancy.encounterId
            event.patientId shouldBe entry.patientId
        }

        test("amendments, clinical signatures and provenance cannot lose attribution") {
            val version = RecordVersion(link, 2)
            val provenance = ProvenanceEntity(ProvenanceRole.REVISION, version)
            shouldThrow<IllegalArgumentException> { RecordRevision(version, patient, RecordChange.AMENDED, context) }
            val revision = RecordRevision(version, patient, RecordChange.AMENDED, context, term)
            revision.target shouldBe provenance.what
            shouldThrow<IllegalArgumentException> {
                SignedNote(2, SoapNote(plan = "Example"), PractitionerId("p"), context)
            }
            val decision = IdentityDecision(IdentityState.LINKED, patient, context, term)
            decision.context.actorId shouldBe revision.context.actorId
            val event = DiagnosticReportIssued(DiagnosticReportId("r"), patient, at)
            event.aggregateId shouldBe event.reportId
        }

        test("unresolved clinical ownership must be reviewed on import") {
            val unresolved = SourceRecordKey(source, Condition::class, "remote")
            shouldThrow<IllegalArgumentException> { ImportItem(unresolved, "data", ImportDecision.NEW) }
            ImportItem(unresolved, "data", ImportDecision.REVIEW_REQUIRED).key shouldBe unresolved
        }

        test("disease chronology, facility identity and unique clinical links are validated") {
            shouldThrow<IllegalArgumentException> { DiseaseMilestones(onset = day, remission = day.minusDays(1)) }
            shouldThrow<IllegalArgumentException> { TreatingFacility(" ") }
            val visit = ConditionLink(ConditionLinkType.VISIT_DOCUMENT, Identifier("visit"))
            val condition =
                MemberCondition(
                    MemberConditionId("condition"),
                    patient,
                    MemberId("m"),
                    status = TrackingStatus.DIAGNOSED,
                    severity = TrackingSeverity.MODERATE,
                    treatmentFacility = TreatingFacility("Clinic", ykiho = Identifier("facility")),
                    links = immutableListOf(visit),
                )
            val other = MemberCondition(MemberConditionId("other"), patient, condition.memberId)
            condition.relate(other, RelationshipType.CAUSAL)
            condition.relationships.single() shouldBe ConditionRelationship(other.id, RelationshipType.CAUSAL)
            condition.treatmentFacility?.ykiho shouldBe Identifier("facility")
            shouldThrow<IllegalArgumentException> {
                MemberCondition(condition.id, patient, condition.memberId, links = immutableListOf(visit, visit))
            }
        }

        test("advisory risk, evidence sample sizes and measured populations have distinct ranges") {
            shouldThrow<IllegalArgumentException> { Prediction(term) }
            shouldThrow<IllegalArgumentException> { Prediction(term, BigDecimal("1.001")) }
            Prediction(term, BigDecimal.ZERO).probability shouldBe BigDecimal.ZERO
            shouldThrow<IllegalArgumentException> { EvidenceEstimate(term, BigDecimal.ZERO, sampleSize = 0) }
            shouldThrow<IllegalArgumentException> { PopulationCount(term, -1) }
            PopulationCount(term, 0).count shouldBe 0
        }

        test("coordinate origin and interval order are enforced for variant positions") {
            val variant = SequenceVariant(0, 1, "x", "y")
            shouldThrow<IllegalArgumentException> { variant.copy(start = 2) }
            shouldThrow<IllegalArgumentException> {
                MolecularSequence(
                    MolecularSequenceId("s"),
                    CoordinateSystem.ONE_BASED,
                    variants = immutableListOf(variant),
                    type = SequenceType.AMINO_ACID,
                )
            }
        }

        test("operation, plan, graph and scenario references preserve their target types") {
            val target = Code("Patient")
            val operation = OperationArgument(code, true, target)
            val graph = GraphLink(code, target, canonical)
            graph.target shouldBe operation.type
            shouldThrow<IllegalArgumentException> { ElementConstraint("Patient.name", 2, 1) }
            shouldThrow<IllegalArgumentException> { ElementConstraint("Patient.name", -1, null) }
            shouldThrow<IllegalArgumentException> { PlanAction(code, canonical, " ") }
            shouldThrow<IllegalArgumentException> { RequestAction("", link) }
            val step = ScenarioStep(code, Code("client"), Code("server"))
            shouldThrow<IllegalArgumentException> {
                ExampleScenario(
                    ExampleScenarioId("s"),
                    publication,
                    actors = immutableListOf(step.initiator),
                    steps = immutableListOf(step),
                )
            }
        }

        test("explicit negative and unknown values do not become absent in communications or devices") {
            val payload = CommunicationContent.Reference(link)
            val message = Communication(CommunicationId("c"), EventStatus.COMPLETED, payload = immutableListOf(payload))
            message.payload.single() shouldBe payload
            val device = Device(DeviceId("d"), term, status = DeviceStatus.UNKNOWN)
            device.status shouldBe DeviceStatus.UNKNOWN
            shouldThrow<IllegalArgumentException> { Device(device.id, term, parent = device.id) }
        }
    })
