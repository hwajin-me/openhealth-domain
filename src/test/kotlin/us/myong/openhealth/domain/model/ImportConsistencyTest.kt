package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ImportConsistencyTest :
    FunSpec({
        val provider = PersonalProvider.APPLE_HEALTH
        val key = SourceRecordKey(provider.namespace, Observation::class, "sample", PatientId())

        fun batch() = ImportBatch(provider = provider.namespace, source = Identifier("delivery"))

        test("a previously unresolved item stays in review on replay within the delivery") {
            val existing = ImportItem(key, "old", ImportDecision.REVIEW_REQUIRED)
            val delivery = batch()
            delivery.classify(key, "new", existing).decision shouldBe ImportDecision.REVIEW_REQUIRED
            delivery.classify(key, "new").decision shouldBe ImportDecision.REVIEW_REQUIRED
            delivery.classify(key.copy(externalId = "other"), "new").decision shouldBe ImportDecision.NEW
            delivery.counts() shouldBe ImportCounts(1, 0, 0, 2)
        }

        test("a conflicting delivery stays flagged even when its first fingerprint reappears") {
            val delivery = batch()
            delivery.classify(key, "a").decision shouldBe ImportDecision.NEW
            delivery.classify(key, "b").decision shouldBe ImportDecision.REVIEW_REQUIRED
            delivery.classify(key, "a").decision shouldBe ImportDecision.REVIEW_REQUIRED
            batch().classify(key, "a").decision shouldBe ImportDecision.NEW
        }

        test("newly supplied review history takes precedence over an identical duplicate") {
            val delivery = batch()
            delivery.classify(key, "a")
            val existing = ImportItem(key, "a", ImportDecision.REVIEW_REQUIRED)
            delivery.classify(key, "a", existing).decision shouldBe ImportDecision.REVIEW_REQUIRED
        }

        test("progress snapshots agree with the append-only log by resource type") {
            val delivery = batch()
            val original = delivery.counts()
            val old = batch().classify(key, "a")
            delivery.classify(key, "b", old)
            val first = delivery.counts()
            delivery.classify(key, "b")
            delivery.classify(key, "c")
            delivery.classify(key.copy(type = Media::class), "d")
            shouldThrow<IllegalArgumentException> { delivery.classify(key, "") }
            original shouldBe ImportCounts(0, 0, 0, 0)
            first shouldBe ImportCounts(0, 1, 0, 0)
            delivery.counts() shouldBe ImportCounts(1, 1, 1, 1)
            delivery.counts().total shouldBe delivery.items.size
            delivery.counts(Observation::class) shouldBe ImportCounts(0, 1, 1, 1)
            delivery.counts(Media::class) shouldBe ImportCounts(1, 0, 0, 0)
            delivery.counts(Condition::class) shouldBe original
        }

        test("persisted collection totals cannot wrap to a negative value") {
            ImportCounts(Int.MAX_VALUE, 0, 0, 0).total shouldBe Int.MAX_VALUE
            shouldThrow<IllegalArgumentException> { ImportCounts(Int.MAX_VALUE, 0, 0, 1) }
        }

        val start = personalTime.plusSeconds(1)
        val end = start.plusSeconds(2)
        val owner = personalProfile()

        fun completed(): PersonalConnectionState {
            val profile = personalProfile()
            val link = profile.connect(provider = provider, grant = ConnectionGrant(personalTime))
            link.complete(profile, link.start(profile, start).newBatch(), end)
            return link.snapshot()
        }

        test("a successful collection cannot be restored with a grant expiring at completion") {
            val state = completed()
            shouldThrow<IllegalArgumentException> { state.copy(grant = ConnectionGrant(personalTime, end)) }
            state.copy(grant = ConnectionGrant(personalTime, end.plusNanos(1))).lastSuccessfulStart shouldBe start
        }

        test("a grant cannot be replaced while an attempt is in flight") {
            val state = completed()
            shouldThrow<IllegalArgumentException> { state.copy(grant = ConnectionGrant(start.plusNanos(1))) }
            state.copy(grant = ConnectionGrant(end)).lastSuccessfulStart shouldBe start
        }

        test("an expired attempt may still be cancelled or followed by a new grant") {
            val link = owner.connect(provider = provider, grant = ConnectionGrant(personalTime, end, true))
            val run = link.start(owner, start, CollectionTrigger.SCHEDULED)
            link.cancel(run, end, Code("expired"))
            val cancelled = link.snapshot()
            shouldThrow<IllegalArgumentException> {
                cancelled.copy(grant = cancelled.grant.copy(automatic = false))
            }
            link.authorize(owner, ConnectionGrant(end))
            PersonalConnection.restore(owner, link.snapshot()).start(owner, end).since shouldBe null
        }
    })
