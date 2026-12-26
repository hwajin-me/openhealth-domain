package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.math.BigDecimal

class MedicationTest :
    FunSpec({

        val patient = PatientId("p")
        val code = CodeableConcept(text = "Synthetic product")
        val medication = MedicationChoice.Product(MedicationId("med"))
        val time = ClinicalTime.On(ClinicalDate(2025))
        val amount = Quantity(BigDecimal.ONE, MeasurementUnit("unit"))

        test("orders can be suspended and resumed but a stopped order cannot be reactivated") {
            val order =
                MedicationRequest(
                    MedicationRequestId("rx"),
                    patient,
                    medication,
                    MedicationRequestStatus.DRAFT,
                    RequestIntent.ORDER,
                    dosages = immutableListOf(Dosage(dose = Dose.Exact(amount))),
                    dispense = DispensingInstructions(amount, repeats = 0),
                )
            order.activate()
            order.suspendTreatment()
            order.status shouldBe MedicationRequestStatus.ON_HOLD
            order.activate()
            order.stop()
            shouldThrow<IllegalStateException> { order.activate() }
            order.status shouldBe MedicationRequestStatus.STOPPED
        }

        test("rates, amounts, schedules and repeat counts enforce distinct invariants") {
            shouldThrow<IllegalArgumentException> { Frequency(0, BigDecimal.ONE, TimeUnit.DAY) }
            shouldThrow<IllegalArgumentException> { Frequency(1, BigDecimal.ZERO, TimeUnit.WEEK) }
            shouldThrow<IllegalArgumentException> { Dose.Exact(amount.copy(value = BigDecimal.ZERO)) }
            shouldThrow<IllegalArgumentException> { Dose.Exact(amount.copy(comparator = QuantityComparator.LESS_THAN)) }
            shouldThrow<IllegalArgumentException> { DispensingInstructions(amount, repeats = -1) }
            shouldThrow<IllegalArgumentException> { AdministeredDose() }
            shouldThrow<IllegalArgumentException> { Schedule() }
            shouldThrow<IllegalArgumentException> { Batch() }
            shouldThrow<IllegalArgumentException> { Dosage() }
        }

        test("a report of non-use is distinct from a dose actually administered") {
            val report =
                MedicationStatement(
                    MedicationStatementId("s"),
                    patient,
                    medication,
                    MedicationStatementStatus.NOT_TAKEN,
                    reportedBy = InformationSource.PatientSelf,
                )
            report.basedOn shouldBe null
            shouldThrow<IllegalArgumentException> {
                MedicationAdministration(
                    MedicationAdministrationId("a"),
                    patient,
                    medication,
                    AdministrationStatus.NOT_DONE,
                    time,
                    dose = AdministeredDose(amount),
                )
            }
        }

        test("immunization can retain a reported occurrence without inventing a date") {
            val occurrence = ImmunizationOccurrence.Reported("During childhood")
            val id = ImmunizationId("vac")
            Immunization(id, patient, code, ImmunizationStatus.COMPLETED, occurrence).occurrence shouldBe occurrence
            shouldThrow<IllegalArgumentException> {
                Immunization(id, patient, code, ImmunizationStatus.NOT_DONE, occurrence, dose = amount)
            }
            shouldThrow<IllegalArgumentException> { VaccinationProtocol(immutableListOf(code), 0) }
        }
    })
