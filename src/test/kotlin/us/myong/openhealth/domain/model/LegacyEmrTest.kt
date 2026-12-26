package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

class LegacyEmrTest :
    FunSpec({

        val patient = PatientId("one")
        val member = MemberId("legacy-1")
        val reason = CodeableConcept(text = "Synthetic correction")
        val at = Instant.parse("2026-02-01T10:00:00Z")
        val operator = Identifier("staff")

        fun action(n: Int) =
            ActionContext(
                Identifier("req-$n"),
                ActorType.OPERATOR,
                operator,
                RecordSource.MANUAL,
                at,
                at.plusSeconds(n.toLong()),
            )

        test("provider identity collisions require review and merge and split keep the original patient") {
            val source = SourceIdentity(Namespace("urn:example:provider"), Identifier("subject"), "external-1")
            source.requiresReviewAgainst(source.copy(exchangeId = "external-2")) shouldBe true
            val link = IdentityReconciliation(IdentityReconciliationId("link"), member, source)
            link.propose(patient, action(1), reason)
            link.linkedPatient shouldBe null
            shouldThrow<IllegalArgumentException> { link.confirm(action(2).copy(actorType = ActorType.AI_JOB), reason) }
            link.confirm(action(2), reason)
            shouldThrow<IllegalArgumentException> { link.mergeInto(patient, action(3), reason) }
            val canonical = PatientId("canonical")
            link.mergeInto(canonical, action(3), reason)
            link.requestSplit(action(4), reason)
            link.linkedPatient shouldBe canonical
            link.confirmSplit(action(5), reason)
            link.linkedPatient shouldBe patient
            link.history.size shouldBe 5
            link.history.first().patientId shouldBe patient
            shouldThrow<IllegalStateException> { link.confirmSplit(action(6), reason) }
        }

        test("progress notes retain signed originals and reject stale, duplicate or automatic amendments") {
            val note = ProgressNote(ProgressNoteId("n"), patient, MemberConditionId("c"), LocalDate.of(2026, 2, 1))
            val author = PractitionerId("pr")
            val initial = SoapNote(subjective = "Initial statement", plan = "Follow-up")
            shouldThrow<IllegalArgumentException> { SoapNote() }
            note.sign(initial, author, action(1))
            val corrected = initial.copy(objective = "Corrected")
            shouldThrow<IllegalArgumentException> { note.amend(1, corrected, author, action(1), reason) }
            shouldThrow<IllegalArgumentException> {
                note.amend(1, corrected, author, action(2).copy(actorType = ActorType.AI_JOB), reason)
            }
            note.amend(1, corrected, author, action(2), reason)
            shouldThrow<IllegalStateException> { note.amend(1, initial, author, action(3), reason) }
            note.versions.map { it.content } shouldBe listOf(initial, corrected)
            note.versions.last().amendmentReason shouldBe reason
        }

        test("destructive chart decisions and patient ownership cannot bypass the shared revision rules") {
            val record = RecordLink(Patient::class, patient)
            val history = RecordHistory(record, patient, action(0), reason, false)
            for (actor in listOf(ActorType.AI_JOB, ActorType.CONNECTOR, ActorType.BATCH_WORKER)) {
                for (change in listOf(RecordChange.VOIDED, RecordChange.MARKED_IN_ERROR)) {
                    shouldThrow<IllegalArgumentException> {
                        history.change(1, change, action(1).copy(actorType = actor), reason)
                    }
                }
            }
            history.revisions.size shouldBe 1
            history.state shouldBe RecordState.CURRENT
            shouldThrow<IllegalArgumentException> {
                RecordHistory(record, PatientId("other"), action(0), reason, false)
            }
            shouldThrow<IllegalArgumentException> {
                RecordRevision(RecordVersion(record, 2), patient, RecordChange.CREATED, action(0))
            }
        }

        test("a hidden record stays hidden through amendment and a void record retains its history") {
            val record = RecordLink(Encounter::class, EncounterId("e"))
            val history = RecordHistory(record, patient, action(0), reason, sensitive = false)
            history.change(1, RecordChange.HIDDEN, action(1), reason)
            history.change(2, RecordChange.AMENDED, action(2), reason)
            history.state shouldBe RecordState.HIDDEN
            shouldThrow<IllegalStateException> { history.change(1, RecordChange.RESTORED, action(3), reason) }
            history.change(3, RecordChange.VOIDED, action(3), reason)
            shouldThrow<IllegalStateException> { history.change(4, RecordChange.RESTORED, action(4), reason) }
            history.revisions.map { it.target.version } shouldBe listOf(1L, 2L, 3L, 4L)
        }

        test("only hidden records can be restored and an error marker is terminal") {
            val history = RecordHistory(RecordLink(Patient::class, patient), patient, action(0), reason, false)
            shouldThrow<IllegalStateException> { history.change(1, RecordChange.CREATED, action(1), reason) }
            shouldThrow<IllegalStateException> { history.change(1, RecordChange.RESTORED, action(1), reason) }
            history.change(1, RecordChange.HIDDEN, action(1), reason)
            history.change(2, RecordChange.RESTORED, action(2), reason)
            history.state shouldBe RecordState.CURRENT
            history.change(3, RecordChange.MARKED_IN_ERROR, action(3), reason)
            history.state shouldBe RecordState.ENTERED_IN_ERROR
            shouldThrow<IllegalStateException> { history.change(4, RecordChange.AMENDED, action(4), reason) }
        }

        test("condition tracking preserves legacy status, symptom bounds and directed unique relationships") {
            val first = MemberCondition(MemberConditionId("a"), patient, member)
            val second = MemberCondition(MemberConditionId("b"), patient, member)
            first.status.code shouldBe "suspected"
            first.relate(second, RelationshipType.COMPLICATION)
            shouldThrow<IllegalArgumentException> { first.relate(first, RelationshipType.COMORBID) }
            shouldThrow<IllegalArgumentException> { first.relate(second, RelationshipType.CAUSAL) }
            shouldThrow<IllegalArgumentException> {
                first.relate(
                    MemberCondition(MemberConditionId("c"), patient, MemberId("another")),
                    RelationshipType.CAUSAL,
                )
            }
            shouldThrow<IllegalArgumentException> { SymptomLog(at, severity = 0) }
            shouldThrow<IllegalArgumentException> { SymptomLog(at, severity = 11) }
            first.recordSymptoms(SymptomLog(at, severity = 10))
            first.symptomLogs.single().severity shouldBe 10
            val visit = LocalDate.of(2026, 3, 1)
            first.scheduleFollowUp(FollowUp(visit))
            first.followUp?.isOverdue(visit) shouldBe false
            first.followUp?.isOverdue(visit.plusDays(1)) shouldBe true
        }

        test("clinical imports distinguish patient, kind, source and conflicting deliveries") {
            val provider = Namespace("urn:example:source")
            val batch = ImportBatch(ImportBatchId("b"), provider, Identifier("bundle"))
            val item = SourceRecordKey(provider, Observation::class, "same", patient)
            val prior = batch.classify(item, "one")
            batch.classify(item, "one").decision shouldBe ImportDecision.UNCHANGED
            batch.classify(item, "other").decision shouldBe ImportDecision.REVIEW_REQUIRED
            batch.classify(item.copy(patientId = null), "one").decision shouldBe ImportDecision.REVIEW_REQUIRED
            val other = item.copy(patientId = PatientId("two"))
            batch.classify(other, "one").decision shouldBe ImportDecision.NEW
            batch.counts(Observation::class) shouldBe ImportCounts(2, 0, 1, 2)
            batch.counts(Observation::class).total shouldBe batch.items.size
            val later = ImportBatch(ImportBatchId("b2"), provider, Identifier("bundle-2"))
            shouldThrow<IllegalArgumentException> { later.classify(other, "two", prior) }
            later.classify(item, "two", prior).decision shouldBe ImportDecision.UPDATED
            later.classify(item.copy(type = MedicationDispense::class), "two").decision shouldBe ImportDecision.NEW
            later.classify(item.copy(type = MedicationStatement::class), "two").decision shouldBe ImportDecision.NEW
            val global = SourceRecordKey(provider, Organization::class, "same")
            later.classify(global, "one").decision shouldBe ImportDecision.NEW
        }

        test("payment-derived candidates need consent, provenance and review and do not become clinical records") {
            val origin = action(0).copy(source = RecordSource.PAYMENT_STATEMENT, sourceRef = Identifier("source"))
            val version = RecordVersion(RecordLink(Invoice::class, InvoiceId("i")), 1)

            fun candidate(consent: ConsentId?) =
                ClinicalReview(
                    ClinicalReviewId("c"),
                    patient,
                    version,
                    reason,
                    origin,
                    BigDecimal("0.80"),
                    Code("manual"),
                    ImportBatchId("b"),
                    consent,
                )
            shouldThrow<IllegalArgumentException> { candidate(null) }
            val review = candidate(ConsentId("permission"))
            review.status shouldBe ReviewStatus.PENDING
            shouldThrow<IllegalArgumentException> {
                ClinicalReviewDecision(ReviewStatus.ACCEPTED, action(1).copy(actorType = ActorType.AI_JOB), reason)
            }
            review.review(ClinicalReviewDecision(ReviewStatus.REJECTED, action(1), reason))
            review.decision?.status shouldBe ReviewStatus.REJECTED
            shouldThrow<IllegalStateException> {
                review.review(ClinicalReviewDecision(ReviewStatus.ACCEPTED, action(2), reason))
            }
            review.evidence shouldBe version
        }
    })
