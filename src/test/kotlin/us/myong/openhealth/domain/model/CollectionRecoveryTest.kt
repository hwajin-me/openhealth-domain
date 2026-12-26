package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.util.UUID

class CollectionRecoveryTest :
    FunSpec({
        val start = personalTime.plusSeconds(1)
        val end = start.plusSeconds(1)
        val provider = PersonalProvider.APPLE_HEALTH

        test("a UUID projection is safe to persist again as the exact same database key") {
            val uuid = UUID.fromString("5a7ad86b-53b3-4c2a-aadb-72e60df8a4ba")
            val oldKey = uuid.toString().uppercase()
            val id = PatientId(oldKey)
            id.value shouldBe oldKey
            id.uuid shouldBe null
            MemberId(oldKey).uuid shouldBe null
            PatientId(uuid).uuid shouldBe uuid
        }

        test("restoring a legacy uppercase batch key never changes the import identity") {
            val owner = personalProfile()
            val link = owner.connect(provider = provider, grant = ConnectionGrant(personalTime))
            val run = link.start(owner, start)
            val oldKey = ImportBatchId("5A7AD86B-53B3-4C2A-AADB-72E60DF8A4BA")
            val stored = link.snapshot().copy(current = run.copy(batchId = oldKey))
            val restored = PersonalConnection.restore(owner, stored)
            restored.current?.newBatch()?.id shouldBe oldKey
            shouldThrow<IllegalArgumentException> { run.copy(batchId = ImportBatchId("1-1-1-1-1")) }
        }

        test("a first failed collection cannot manufacture a successful cursor on restore") {
            val owner = personalProfile()
            val link = owner.connect(provider = provider, grant = ConnectionGrant(personalTime))
            val first = link.start(owner, start)
            val failed = link.fail(first, end, Code("test"))
            shouldThrow<IllegalArgumentException> {
                val fabricated = failed.copy(collection = first.copy(since = personalTime))
                val snapshot = link.snapshot().copy(lastOutcome = fabricated, lastSuccessfulStart = personalTime)
                PersonalConnection.restore(owner, snapshot).start(owner, end)
            }
        }

        test("a completed attempt cannot silently lose its cursor during the same grant") {
            val owner = personalProfile()
            val link = owner.connect(provider = provider, grant = ConnectionGrant(personalTime))
            val first = link.start(owner, start)
            link.complete(owner, first.newBatch(), end)
            val stored = link.snapshot()
            PersonalConnection.restore(owner, stored).start(owner, end).since shouldBe start
            shouldThrow<IllegalArgumentException> {
                PersonalConnection.restore(owner, stored.copy(lastSuccessfulStart = null)).start(owner, end)
            }
            link.revoke(end)
            link.authorize(owner, ConnectionGrant(end))
            PersonalConnection.restore(owner, link.snapshot()).start(owner, end).since shouldBe null
        }
    })
