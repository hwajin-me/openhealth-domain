package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.time.LocalTime
import java.time.OffsetDateTime

class ClinicalChoicesTest :
    FunSpec({

        val patient = Patient(PatientId("p"))
        val at = ClinicalTime.At(OffsetDateTime.parse("2026-03-01T12:00:00Z"))
        val day = ClinicalDate(2026, 3, 1)
        val code = Code("answer")
        val concept = CodeableConcept(text = "Test")
        val amount = Quantity(BigDecimal.ONE)
        val bounds = QuantityRange(amount, amount)
        val ratio = Ratio(amount, amount)
        val file = Attachment(Code("text/plain"), BinaryId("file"))

        val answers =
            mapOf(
                QuestionType.STRING to AnswerValue.Text("Text"),
                QuestionType.TEXT to AnswerValue.Text("Text"),
                QuestionType.BOOLEAN to AnswerValue.Flag(false),
                QuestionType.DECIMAL to AnswerValue.Decimal(BigDecimal("1.00")),
                QuestionType.INTEGER to AnswerValue.Integer(0),
                QuestionType.DATE to AnswerValue.Date(day),
                QuestionType.DATE_TIME to AnswerValue.DateTime(at),
                QuestionType.TIME to AnswerValue.Time(LocalTime.NOON),
                QuestionType.URL to AnswerValue.Url(Namespace("urn:example:ref")),
                QuestionType.CHOICE to AnswerValue.Choice(Coding(code)),
                QuestionType.OPEN_CHOICE to AnswerValue.Text("Text"),
                QuestionType.QUANTITY to AnswerValue.Amount(amount),
                QuestionType.ATTACHMENT to AnswerValue.File(file),
                QuestionType.REFERENCE to AnswerValue.Reference(patient.reference()),
            )
        for (type in QuestionType.entries) {
            test("question type $type accepts the matching choice and rejects incompatible answers") {
                val item = QuestionItem(code, type, "Synthetic question")
                answers.getValue(type).matches(item) shouldBe true
                for ((other, value) in answers) {
                    if (type == QuestionType.OPEN_CHOICE && other == QuestionType.CHOICE) {
                        value.matches(item) shouldBe true
                    } else if (other != type && value != answers.getValue(type)) {
                        value.matches(item) shouldBe false
                    }
                }
            }
        }

        test("all modeled observation choices retain their value on confirmation") {
            val choices =
                listOf(
                    ObservationResult.Absent(concept),
                    ObservationResult.Measured(amount),
                    ObservationResult.Coded(concept),
                    ObservationResult.Text("Qualitative"),
                    ObservationResult.Flag(false),
                    ObservationResult.Count(0),
                    ObservationResult.Range(bounds),
                    ObservationResult.Proportion(ratio),
                    ObservationResult.TimeOfDay(LocalTime.NOON),
                    ObservationResult.Timed(at),
                )
            for (choice in choices) {
                val obs =
                    Observation(ObservationId("reading"), patient.id, concept, ObservationStatus.PRELIMINARY, choice)
                obs.confirm()
                obs.result shouldBe choice
            }
            shouldThrow<IllegalArgumentException> { ObservationResult.Text(" ") }
        }

        test("goal targets preserve each distinct choice including zero and false") {
            val choices =
                listOf(
                    TargetValue.Amount(amount),
                    TargetValue.Range(bounds),
                    TargetValue.Concept(concept),
                    TargetValue.Count(0),
                    TargetValue.Proportion(ratio),
                    TargetValue.Text("Result"),
                    TargetValue.Flag(false),
                )
            val targets = choices.map { GoalTarget(concept, it, day) }
            val goal = Goal(GoalId("g"), patient.id, concept, GoalStatus.ACTIVE, ImmutableList(targets))
            goal.targets.map { it.target } shouldBe choices
            shouldThrow<IllegalArgumentException> { TargetValue.Text(" ") }
        }

        test("parameter parts are nonempty and distinguish a reference, an amount and a flag") {
            val values =
                listOf(
                    ParameterValue.Text("Sample"),
                    ParameterValue.Concept(concept),
                    ParameterValue.Resource(patient.reference()),
                    ParameterValue.Flag(false),
                    ParameterValue.Amount(amount),
                )
            val parts = ParameterValue.Parts(ImmutableList(values.map { OperationParameter(code, it) }))
            parts.values.map { it.value } shouldBe values
            shouldThrow<IllegalArgumentException> { ParameterValue.Parts(immutableListOf()) }
            shouldThrow<IllegalArgumentException> { ParameterValue.Text("") }
            val issue = OperationIssue(OperationSeverity.WARNING, Code("informational"))
            OperationOutcome(OperationOutcomeId("o"), immutableListOf(issue)).hasErrors shouldBe false
            val fatal = issue.copy(severity = OperationSeverity.FATAL)
            OperationOutcome(OperationOutcomeId("o"), immutableListOf(issue, fatal)).hasErrors shouldBe true
        }

        test("a product delivery links its exact order and validates positive amounts") {
            val device = Device(DeviceId("device"), concept)
            val choice = DeviceChoice.Individual(device.id)
            val location = Location(LocationId("store"), "Store", LocationStatus.ACTIVE)
            val item = SupplyItem.Product(device.reference())
            val order =
                SupplyRequest(SupplyRequestId("s"), item, amount, SupplyRequestStatus.ACTIVE, RequestPriority.ASAP)
            val delivery =
                SupplyDelivery(
                    SupplyDeliveryId("d"),
                    item,
                    amount,
                    DeliveryStatus.COMPLETED,
                    orders = immutableListOf(order.id),
                    destination = location.id,
                )
            delivery.orders.single() shouldBe order.id
            delivery.item shouldBe order.item
            choice.id shouldBe item.record.id
            shouldThrow<IllegalArgumentException> { SupplyRequest(order.id, item, Quantity(BigDecimal.ZERO)) }
            shouldThrow<IllegalArgumentException> { SupplyDelivery(delivery.id, item, Quantity(BigDecimal.ZERO)) }
        }

        test("service and medication activities keep their own order and information sources") {
            val role = CareProvider.Role(PractitionerRoleId("r"))
            val insurer = OrganizationId("insurance")
            val organization = CareProvider.Institution(insurer)
            val payer = Payor.Insurer(insurer)
            payer.organizationId shouldBe organization.organizationId
            val family = InformationSource.RelatedPerson(concept)
            val plan =
                CarePlan(CarePlanId("plan"), patient.id, RequestStatus.ACTIVE, CarePlanIntent.PLAN, author = family)
            val service =
                ServiceRequest(
                    ServiceRequestId("service"),
                    patient.id,
                    concept,
                    RequestStatus.ACTIVE,
                    RequestIntent.ORDER,
                    requester = role,
                )
            plan.schedule(PlannedActivity.Service(service.id))
            plan.schedule(PlannedActivity.Medication(MedicationRequestId("rx")))
            plan.activities.size shouldBe 2
            service.revoke()
            service.status shouldBe RequestStatus.REVOKED
            val reported = InformationSource.Provider(organization)
            reported.provider shouldBe organization
            patient.updateDemographics(Demographics(vitalStatus = VitalStatus.Alive))
            patient.demographics.vitalStatus shouldBe VitalStatus.Alive
        }

        test("dose intervals and as-needed false are preserved without an implicit default") {
            val dosage = Dosage(dose = Dose.Range(bounds), asNeeded = AsNeeded.Required(false))
            dosage.asNeeded shouldBe AsNeeded.Required(false)
            shouldThrow<IllegalArgumentException> { Dose.Range(QuantityRange(Quantity(BigDecimal.ZERO))) }
            val substance = Substance(SubstanceId("s"), concept, status = SubstanceStatus.ACTIVE)
            substance.code shouldBe concept
        }

        test("messages preserve separate attachment and narrative content") {
            val text = CommunicationContent.Text("Example")
            val attachment = CommunicationContent.Document(file)
            val payload = immutableListOf(text, attachment)
            Communication(CommunicationId("c"), EventStatus.COMPLETED, payload = payload).payload shouldBe payload
            shouldThrow<IllegalArgumentException> { CommunicationContent.Text(" ") }
        }
    })
