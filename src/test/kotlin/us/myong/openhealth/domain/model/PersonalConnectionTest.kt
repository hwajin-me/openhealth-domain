package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.port.PersonalCollector
import java.time.ZoneOffset

class PersonalConnectionTest :
    FunSpec({
        val at = personalTime
        val grant = ConnectionGrant(at)
        val id = PersonalConnectionId("link")
        val provider = PersonalProvider.IN_BODY
        val reason = Code("interrupted")

        test("every personal source has a distinct registration and a stable collection namespace") {
            val profile = personalProfile()
            val names = PersonalProvider.entries.map { it.code }
            names.toSet() shouldBe
                setOf(
                    "myhealthway",
                    "inbody",
                    "medicheck",
                    "ssoccare",
                    "gov24",
                    "hira",
                    "nhis",
                    "apple-health",
                    "garmin",
                    "fitbit",
                    "withings",
                    "polar",
                    "strava",
                    "hyundaicard",
                    "payinfo",
                    "health-connect",
                    "oura",
                )
            PersonalProvider.entries.forEach {
                val link = profile.connect(PersonalConnectionId(it.code), it, grant)
                val run = link.start(profile, at)
                link.provider shouldBe it
                link.subject shouldBe profile.subject()
                run.newBatch().provider shouldBe it.namespace
                run.trigger shouldBe CollectionTrigger.MANUAL
            }
            profile.connections.size shouldBe names.size
        }

        test("a registration is unique by provider and connection ID within each member") {
            val profile = personalProfile()
            profile.connect(id, provider, grant)
            shouldThrow<IllegalArgumentException> { profile.connect(PersonalConnectionId("new"), provider, grant) }
            shouldThrow<IllegalArgumentException> { profile.connect(id, PersonalProvider.APPLE_HEALTH, grant) }
            val other = personalProfile("b")
            other.connect(PersonalConnectionId("other"), provider, grant).subject shouldBe other.subject()
            shouldThrow<IllegalArgumentException> { ConnectionGrant(at, at) }
        }

        test("manual-only access, expiry and reconnection do not revive a previous worker") {
            val profile = personalProfile()
            val expiry = at.plusSeconds(3)
            val link = profile.connect(id, provider, ConnectionGrant(at, expiry))
            shouldThrow<IllegalStateException> { link.start(profile, at, CollectionTrigger.SCHEDULED) }
            val old = link.start(profile, at)
            shouldThrow<IllegalStateException> { link.start(profile, at) }
            shouldThrow<IllegalStateException> { link.authorize(profile, grant) }
            link.status(expiry) shouldBe ConnectionStatus.EXPIRED
            shouldThrow<IllegalStateException> { link.complete(profile, old.newBatch(), expiry) }
            link.fail(old, expiry, reason).status shouldBe CollectionStatus.FAILED
            shouldThrow<IllegalStateException> { link.start(profile, expiry) }
            link.authorize(profile, ConnectionGrant(expiry, automatic = true))
            val next = link.start(profile, expiry, CollectionTrigger.SCHEDULED)
            next.sequence shouldBe 2L
            shouldThrow<IllegalArgumentException> { link.complete(profile, old.newBatch(), expiry) }
            shouldThrow<IllegalStateException> { link.fail(old, expiry, reason) }
            link.current shouldBe next
            link.revoke(expiry)
            link.status(expiry) shouldBe ConnectionStatus.REVOKED
            link.lastOutcome?.status shouldBe CollectionStatus.CANCELLED
            link.current shouldBe null
            (link.pendingEvents.last() as PersonalConnectionRevoked).subject shouldBe profile.subject()
            shouldThrow<IllegalStateException> { link.start(profile, expiry) }
            link.authorize(profile, ConnectionGrant(expiry))
            link.start(profile, expiry).since shouldBe null
        }

        test("deactivation invalidates a pending import even if the profile has since been restored") {
            val profile = personalProfile()
            val link = profile.connect(id, provider, grant)
            val run = link.start(profile, at)
            profile.setActive(false, at)
            shouldThrow<IllegalStateException> { link.complete(profile, run.newBatch(), at) }
            profile.setActive(true, at)
            shouldThrow<IllegalStateException> { link.complete(profile, run.newBatch(), at) }
            link.cancel(run, at, reason)
            link.authorize(profile, grant)
            link.start(profile, at).sequence shouldBe 2L
        }

        test("foreign charts, directory entries, unrelated batches and wrong providers fail before any mutation") {
            val profile = personalProfile()
            val other = personalProfile("b")
            val link = profile.connect(id, provider, grant)
            shouldThrow<IllegalArgumentException> { link.start(other, at) }
            val run = link.start(profile, at)
            val batch = run.newBatch()
            val key = SourceRecordKey(provider.namespace, Observation::class, "x", profile.patientId)
            shouldThrow<IllegalArgumentException> { batch.classify(key.copy(patientId = other.patientId), "fp") }
            shouldThrow<IllegalArgumentException> { batch.classify(key.copy(patientId = null), "fp") }
            shouldThrow<IllegalArgumentException> {
                batch.classify(key.copy(type = Patient::class, patientId = null), "fp")
            }
            shouldThrow<IllegalArgumentException> {
                batch.classify(key.copy(provider = PersonalProvider.POLAR.namespace), "fp")
            }
            shouldThrow<IllegalArgumentException> {
                ImportBatch(ImportBatchId("other"), provider.namespace, batch.source, collection = run)
            }
            shouldThrow<IllegalArgumentException> { link.complete(other, batch, at) }
            shouldThrow<IllegalArgumentException> {
                link.complete(profile, ImportBatch(batch.id, provider.namespace, batch.source), at)
            }
            batch.items.size shouldBe 0
            batch.isSealed shouldBe false
            link.current shouldBe run
        }

        test("device evidence reaches coverage and the next cursor only after a successful collection") {
            val profile = personalProfile()
            val link = profile.connect(id, provider, grant)
            val run = link.start(profile, at)
            val sample = MeasurementSource(provider.namespace, run.subject.patientId, at.atOffset(ZoneOffset.UTC))
            val collector =
                PersonalCollector {
                    it.newBatch().apply {
                        classifyMeasurement(sample, Code("weight"), "same")
                        classifyMeasurement(sample, Code("weight"), "same")
                    }
                }
            val batch = collector.collect(run)
            val result = link.complete(profile, batch, at.plusSeconds(1))
            result.counts shouldBe ImportCounts(1, 0, 1, 0)
            result.status shouldBe CollectionStatus.COMPLETED
            result.coverage?.first shouldBe sample.start
            batch.isSealed shouldBe true
            shouldThrow<IllegalStateException> { batch.classifyMeasurement(sample, Code("weight"), "changed") }
            (link.pendingEvents.first() as PersonalCollectionStarted).collection shouldBe run
            result.aggregateId shouldBe id
            val later = at.plusSeconds(2)
            val second = link.start(profile, later)
            second.since shouldBe at
            val conflict = second.newBatch()
            conflict.classifyMeasurement(sample, Code("weight"), "changed", batch.items.first())
            link.complete(profile, conflict, later).status shouldBe CollectionStatus.REVIEW_REQUIRED
            link.lastSuccessfulStart shouldBe at
            val third = link.start(profile, later)
            link.fail(third, later, reason)
            link.lastSuccessfulStart shouldBe at
            link.revoke(later)
            link.authorize(profile, ConnectionGrant(later))
            link.start(profile, later).since shouldBe null
        }

        test("restoring a pending collection preserves identity, cursor and sequence without replaying events") {
            val profile = personalProfile()
            val link = profile.connect(id, provider, grant)
            val first = link.start(profile, at)
            link.complete(profile, first.newBatch(), at)
            val next = link.start(profile, at.plusSeconds(1))
            val stored = link.snapshot()
            val owner = PersonalProfile.restore(profile.snapshot())
            val restored = PersonalConnection.restore(owner, stored)
            owner.snapshot() shouldBe profile.snapshot()
            owner.pendingEvents.size shouldBe 0
            restored.pendingEvents.size shouldBe 0
            restored.snapshot() shouldBe stored
            restored.current?.since shouldBe at
            restored.complete(owner, next.newBatch(), at.plusSeconds(2))
            restored.pendingEvents.size shouldBe 1
            val third = restored.start(owner, at.plusSeconds(3))
            third.sequence shouldBe 3L
            third.since shouldBe next.startedAt
            restored.fail(third, at.plusSeconds(3), reason)
            restored.revoke(at.plusSeconds(4))
            val closed = PersonalConnection.restore(owner, restored.snapshot())
            closed.status(at.plusSeconds(5)) shouldBe ConnectionStatus.REVOKED
            closed.lastSuccessfulStart shouldBe next.startedAt
        }

        test("a stored snapshot cannot move a pending job across providers, members or attempts") {
            val profile = personalProfile()
            val link = profile.connect(id, provider, grant)
            val run = link.start(profile, at)
            val state = link.snapshot()
            shouldThrow<IllegalArgumentException> { PersonalConnection.restore(personalProfile("other"), state) }
            shouldThrow<IllegalArgumentException> { PersonalConnection.restore(personalProfile(), state) }
            shouldThrow<IllegalArgumentException> { state.copy(provider = PersonalProvider.POLAR) }
            shouldThrow<IllegalArgumentException> { state.copy(current = run.copy(sequence = 2)) }
            shouldThrow<IllegalArgumentException> { state.copy(revokedAt = at) }
            shouldThrow<IllegalArgumentException> { state.copy(lastSuccessfulStart = at) }
            shouldThrow<IllegalArgumentException> {
                state.copy(
                    current = run.copy(trigger = CollectionTrigger.SCHEDULED),
                )
            }
            shouldThrow<IllegalArgumentException> { state.copy(current = run.copy(since = at)) }
            shouldThrow<IllegalArgumentException> { profile.snapshot().copy(patientId = null) }
            val duplicate = ImmutableList(profile.connections + profile.connections)
            shouldThrow<IllegalArgumentException> { profile.snapshot().copy(connections = duplicate) }
            profile.setActive(false, at)
            val inactive = PersonalProfile.restore(profile.snapshot())
            val restored = PersonalConnection.restore(inactive, state)
            shouldThrow<IllegalStateException> { restored.complete(inactive, run.newBatch(), at) }
            restored.cancel(run, at, reason).status shouldBe CollectionStatus.CANCELLED
        }

        test("payment sources cannot introduce diagnoses") {
            val profile = personalProfile()
            val link = profile.connect(id, PersonalProvider.PAY_INFO, grant)
            val batch = link.start(profile, at).newBatch()
            val key = SourceRecordKey(link.provider.namespace, Invoice::class, "charge", profile.patientId)
            shouldThrow<IllegalArgumentException> { batch.classify(key.copy(type = Condition::class), "fp") }
            batch.classify(key, "fp").decision shouldBe ImportDecision.NEW
        }
    })
