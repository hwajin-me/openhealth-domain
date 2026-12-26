package us.myong.openhealth.domain.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.model.ActionContext
import us.myong.openhealth.domain.model.ActorType
import us.myong.openhealth.domain.model.ClinicalDate
import us.myong.openhealth.domain.model.ClinicalPeriod
import us.myong.openhealth.domain.model.ClinicalTime
import us.myong.openhealth.domain.model.ClinicalTiming
import us.myong.openhealth.domain.model.Code
import us.myong.openhealth.domain.model.CodeableConcept
import us.myong.openhealth.domain.model.Coding
import us.myong.openhealth.domain.model.ConditionMedication
import us.myong.openhealth.domain.model.ConditionMedicationId
import us.myong.openhealth.domain.model.Consent
import us.myong.openhealth.domain.model.ConsentDecision
import us.myong.openhealth.domain.model.ConsentId
import us.myong.openhealth.domain.model.ConsentProvision
import us.myong.openhealth.domain.model.ConsentStatus
import us.myong.openhealth.domain.model.DocumentReference
import us.myong.openhealth.domain.model.DocumentReferenceId
import us.myong.openhealth.domain.model.Identifier
import us.myong.openhealth.domain.model.MedicationChoice
import us.myong.openhealth.domain.model.MedicationId
import us.myong.openhealth.domain.model.MedicationStatement
import us.myong.openhealth.domain.model.MedicationStatementId
import us.myong.openhealth.domain.model.MedicationStatementStatus
import us.myong.openhealth.domain.model.MemberConditionId
import us.myong.openhealth.domain.model.Patient
import us.myong.openhealth.domain.model.PatientId
import us.myong.openhealth.domain.model.RecordChange
import us.myong.openhealth.domain.model.RecordHistory
import us.myong.openhealth.domain.model.RecordLink
import us.myong.openhealth.domain.model.RecordSource
import us.myong.openhealth.domain.model.RelatedPerson
import us.myong.openhealth.domain.model.RelatedPersonId
import us.myong.openhealth.domain.model.TimeWindow
import us.myong.openhealth.domain.model.immutableListOf
import java.time.OffsetDateTime

class ChartAccessTest :
    FunSpec({

        val patient = PatientId("patient")
        val record = RecordLink(DocumentReference::class, DocumentReferenceId("document"))
        val actor = RecordLink(RelatedPerson::class, RelatedPersonId("family"))
        val at = OffsetDateTime.parse("2026-04-20T10:00:00Z")
        val created =
            ActionContext(
                Identifier("create"),
                ActorType.OPERATOR,
                Identifier("staff"),
                RecordSource.MANUAL,
                at.toInstant(),
                at.toInstant(),
            )
        val action = Coding(Code("read"))
        val purpose = Coding(Code("share"))
        val scope = CodeableConcept(text = "Sharing")
        val request = ChartRead(patient, actor, ChartAudience.FAMILY, action, purpose, at, scope)
        val rule =
            ConsentProvision(
                ConsentDecision.PERMIT,
                actor,
                action,
                purpose,
                TimeWindow(at, at.plusDays(1)),
            )

        fun consent(vararg rules: ConsentProvision) =
            Consent(
                ConsentId("c"),
                patient,
                ConsentStatus.ACTIVE,
                scope,
                immutableListOf(scope),
                provisions = immutableListOf(*rules),
            )

        test("sharing is patient scoped, time limited, and defaults to denial for sensitive documents") {
            val history = RecordHistory(record, patient, created, scope, sensitive = false)
            val general = listOf(consent(rule))
            ChartAccess.allows(request, history, emptyList()) shouldBe false
            ChartAccess.allows(request, history, general) shouldBe true
            ChartAccess.allows(request.copy(at = at.plusDays(1)), history, general) shouldBe false
            ChartAccess.allows(request.copy(patientId = PatientId("other")), history, general) shouldBe false
            val otherScope = CodeableConcept(text = "Other")
            ChartAccess.allows(request.copy(scope = otherScope), history, general) shouldBe false
            val otherCategory = RecordHistory(record, patient, created, otherScope, sensitive = false)
            ChartAccess.allows(request, otherCategory, general) shouldBe false
            val confidential = RecordHistory(record, patient, created, scope, sensitive = true)
            ChartAccess.allows(request, confidential, general) shouldBe false
            val selected = consent(rule.copy(records = immutableListOf(record)))
            ChartAccess.allows(request, confidential, listOf(selected)) shouldBe true
            val denied = consent(rule.copy(decision = ConsentDecision.DENY))
            ChartAccess.allows(request, history, listOf(selected, denied)) shouldBe false
            selected.revoke()
            ChartAccess.allows(request, history, listOf(selected)) shouldBe false
        }

        test("the self view verifies identity and suppresses voided records") {
            val history = RecordHistory(record, patient, created, scope, sensitive = true)
            val self = request.copy(audience = ChartAudience.SELF)
            ChartAccess.allows(self, history, emptyList()) shouldBe false
            val owner = self.copy(actor = RecordLink(Patient::class, patient))
            ChartAccess.allows(owner, history, emptyList()) shouldBe true
            history.change(1, RecordChange.VOIDED, created.copy(requestId = Identifier("void")), scope)
            ChartAccess.allows(owner, history, emptyList()) shouldBe false
        }

        test("medication reconciliation reports possible conflicts without changing the original entries") {
            val med = MedicationId("m")

            fun medication(id: String) =
                ConditionMedication(
                    ConditionMedicationId(id),
                    patient,
                    MemberConditionId("c"),
                    "Example",
                    RecordSource.MANUAL,
                    med,
                    start = at.toLocalDate(),
                )
            val entries = listOf(medication("1"), medication("2"))
            val report =
                MedicationStatement(
                    MedicationStatementId("s"),
                    patient,
                    MedicationChoice.Product(med),
                    MedicationStatementStatus.NOT_TAKEN,
                )
            val results = MedicationReconciliation.review(patient, entries, listOf(report), at.toLocalDate())
            results.getValue(entries.first().id) shouldBe ReconciliationFlag.entries.toSet()

            fun flagged(timing: ClinicalTiming): Boolean {
                val statement = MedicationStatement(report.id, patient, report.medication, report.status, timing)
                val reviewed = MedicationReconciliation.review(patient, entries, listOf(statement), at.toLocalDate())
                return ReconciliationFlag.REPORTED_NOT_TAKEN in reviewed.getValue(entries.first().id)
            }
            flagged(ClinicalTime.At(at.minusDays(1))) shouldBe false
            flagged(ClinicalTime.On(ClinicalDate(2026, 4))) shouldBe true
            flagged(ClinicalPeriod(end = ClinicalTime.On(ClinicalDate(2026, 3)))) shouldBe false
            flagged(ClinicalPeriod(start = ClinicalTime.At(at.plusDays(1)))) shouldBe false
            flagged(ClinicalPeriod(start = ClinicalTime.At(at))) shouldBe true
            entries.all { it.active } shouldBe true
            MedicationReconciliation.review(patient, entries, emptyList(), at.toLocalDate().minusDays(1)).size shouldBe
                0
            shouldThrow<IllegalArgumentException> {
                MedicationReconciliation.review(PatientId("other"), entries, listOf(report), at.toLocalDate())
            }
        }
    })
