package us.myong.openhealth.domain

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.model.ClinicalTime
import us.myong.openhealth.domain.model.Code
import us.myong.openhealth.domain.model.CodeableConcept
import us.myong.openhealth.domain.model.Coding
import us.myong.openhealth.domain.model.DiagnosticReport
import us.myong.openhealth.domain.model.DiagnosticReportId
import us.myong.openhealth.domain.model.Encounter
import us.myong.openhealth.domain.model.EncounterId
import us.myong.openhealth.domain.model.Observation
import us.myong.openhealth.domain.model.ObservationId
import us.myong.openhealth.domain.model.ObservationResult
import us.myong.openhealth.domain.model.ObservationStatus
import us.myong.openhealth.domain.model.Patient
import us.myong.openhealth.domain.model.PatientId
import us.myong.openhealth.domain.model.ReportStatus
import us.myong.openhealth.domain.model.RequestIntent
import us.myong.openhealth.domain.model.RequestStatus
import us.myong.openhealth.domain.model.ServiceRequest
import us.myong.openhealth.domain.model.ServiceRequestId
import us.myong.openhealth.domain.model.immutableListOf
import us.myong.openhealth.domain.service.ReportIssuance
import java.time.OffsetDateTime

class DomainTest :
    FunSpec({

        test("a patient encounter, service request, finding and signed report share typed references") {
            val patient = Patient(PatientId("synthetic-patient"))
            val at = OffsetDateTime.parse("2025-02-03T10:15:00+09:00")
            val visit = Encounter(EncounterId("visit"), patient.id, Coding(Code("example")))
            visit.start(ClinicalTime.At(at))

            val test = CodeableConcept(text = "Synthetic test")
            val order =
                ServiceRequest(
                    ServiceRequestId("request"),
                    patient.id,
                    test,
                    RequestStatus.DRAFT,
                    RequestIntent.ORDER,
                    encounterId = visit.id,
                )
            order.activate()
            val result =
                Observation(
                    ObservationId("obs"),
                    patient.id,
                    test,
                    ObservationStatus.PRELIMINARY,
                    result = ObservationResult.Flag(false),
                    encounterId = visit.id,
                    basedOn = order.id,
                )
            result.confirm()
            val report =
                DiagnosticReport(
                    DiagnosticReportId("report"),
                    patient.id,
                    test,
                    ReportStatus.PRELIMINARY,
                    observationIds = immutableListOf(result.id),
                    encounterId = visit.id,
                    basedOn = immutableListOf(order.id),
                )
            val event = ReportIssuance.issue(report, listOf(result), at.plusMinutes(15))
            order.complete()
            visit.finish(ClinicalTime.At(at.plusMinutes(30))).patientId shouldBe event.patientId
            report.basedOn.single() shouldBe result.basedOn
            order.status shouldBe RequestStatus.COMPLETED
            shouldThrow<IllegalStateException> { order.revoke() }
        }
    })
