package us.myong.openhealth.domain.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.model.CodeableConcept
import us.myong.openhealth.domain.model.DiagnosticReport
import us.myong.openhealth.domain.model.DiagnosticReportId
import us.myong.openhealth.domain.model.Observation
import us.myong.openhealth.domain.model.ObservationId
import us.myong.openhealth.domain.model.ObservationResult
import us.myong.openhealth.domain.model.ObservationStatus
import us.myong.openhealth.domain.model.PatientId
import us.myong.openhealth.domain.model.ReportStatus
import us.myong.openhealth.domain.model.immutableListOf
import java.time.OffsetDateTime

class ReportIssuanceTest :
    FunSpec({

        val id = ObservationId("obs")
        val patient = PatientId("one")
        val code = CodeableConcept(text = "Test")
        val at = OffsetDateTime.parse("2025-12-01T09:30:00+09:00")

        fun report() =
            DiagnosticReport(DiagnosticReportId("r"), patient, code, ReportStatus.PRELIMINARY, immutableListOf(id))

        fun finding(
            subject: PatientId = patient,
            status: ObservationStatus = ObservationStatus.FINAL,
        ) = Observation(id, subject, code, status, ObservationResult.Count(0))

        test("issuing a final report requires all and only the referenced results for its patient") {
            val draft = report()
            val result = finding()
            val unrelated = Observation(ObservationId("other"), patient, code, ObservationStatus.FINAL)
            listOf(
                emptyList(),
                listOf(result, result),
                listOf(unrelated),
                listOf(result, unrelated),
                listOf(finding(PatientId("other"))),
                listOf(finding(status = ObservationStatus.PRELIMINARY)),
            ).forEach { findings ->
                shouldThrow<IllegalArgumentException> { ReportIssuance.issue(draft, findings, at) }
                draft.status shouldBe ReportStatus.PRELIMINARY
                draft.issuedAt shouldBe null
            }
            val issued = ReportIssuance.issue(draft, listOf(result), at)
            issued.patientId shouldBe patient
            issued.reportId shouldBe draft.id
            draft.status shouldBe ReportStatus.FINAL
            draft.issuedAt shouldBe at
            shouldThrow<IllegalStateException> { ReportIssuance.issue(draft, listOf(result), at) }
        }

        test("nested panel membership is checked before the report changes state") {
            val childId = ObservationId("child")
            val leafId = ObservationId("leaf")
            val panel = Observation(id, patient, code, ObservationStatus.FINAL, members = immutableListOf(childId))
            val child = Observation(childId, patient, code, ObservationStatus.FINAL, members = immutableListOf(leafId))
            val cycle = Observation(leafId, patient, code, ObservationStatus.FINAL, members = immutableListOf(id))
            val empty = Observation(leafId, patient, code, ObservationStatus.FINAL)
            val draft = report()

            fun leaf(
                subject: PatientId,
                status: ObservationStatus,
            ) = Observation(leafId, subject, code, status, ObservationResult.Flag(false))

            listOf(
                emptyList(),
                listOf(cycle),
                listOf(empty),
                listOf(leaf(patient, ObservationStatus.PRELIMINARY)),
                listOf(leaf(PatientId("other"), ObservationStatus.FINAL)),
            ).forEach { leaves ->
                shouldThrow<IllegalArgumentException> {
                    ReportIssuance.issue(draft, listOf(panel, child) + leaves, at)
                }
                draft.status shouldBe ReportStatus.PRELIMINARY
                draft.issuedAt shouldBe null
            }
            val valid = leaf(patient, ObservationStatus.CORRECTED)
            ReportIssuance.issue(draft, listOf(valid, panel, child), at).reportId shouldBe draft.id
        }

        test("a conclusion alone can be published, an empty report cannot") {
            val draft = DiagnosticReport(DiagnosticReportId("r"), patient, code, ReportStatus.REGISTERED)
            shouldThrow<IllegalStateException> { ReportIssuance.issue(draft, emptyList(), at) }
            val narrative =
                DiagnosticReport(
                    DiagnosticReportId("r2"),
                    patient,
                    code,
                    ReportStatus.REGISTERED,
                    conclusion = "Synthetic summary",
                )
            ReportIssuance.issue(narrative, emptyList(), at).issuedAt shouldBe at
        }
    })
