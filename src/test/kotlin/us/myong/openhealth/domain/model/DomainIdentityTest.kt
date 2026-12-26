package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.util.UUID
import kotlin.reflect.full.primaryConstructor

class DomainIdentityTest :
    FunSpec({
        test("every concrete R4 aggregate accepts an omitted typed ID") {
            val examples = R4Samples.examples.values.map { it() }
            examples.size shouldBe 146
            for (example in examples) {
                val id = requireNotNull(example::class.primaryConstructor).parameters.single { it.name == "id" }
                id.isOptional shouldBe true
            }
        }

        test("new aggregate, member and reference IDs use random UUIDs, explicit legacy keys remain exact") {
            val ids = List(256) { Patient().id }
            ids.map { it.uuid }.toSet().size shouldBe 256
            for (id in ids) {
                val uuid = requireNotNull(id.uuid)
                uuid.version() shouldBe 4
                id.value shouldBe uuid.toString()
                PatientId(uuid) shouldBe id
                PatientId(id.value) shouldBe id
            }
            val profile = PersonalProfile(details = ProfileDetails("Example"))
            profile.memberId.uuid shouldBe requireNotNull(profile.id.uuid)
            val member = MemberId()
            MemberId(requireNotNull(member.uuid)) shouldBe member
            val patient = Patient()
            patient.reference().id.uuid shouldBe patient.id.uuid
            val legacy = PatientId("local-chart.001")
            legacy.uuid shouldBe null
            Patient(legacy).id.value shouldBe "local-chart.001"
            PatientId("1-1-1-1-1").uuid shouldBe null
            Identifier("HN-123").value shouldBe "HN-123"
            DicomUid("1.2.840.10008").value shouldBe "1.2.840.10008"
        }

        test("a batch keeps a single UUID across retries and restoration without rewriting an old batch") {
            val profile = personalProfile()
            val connection =
                profile.connect(
                    provider = PersonalProvider.APPLE_HEALTH,
                    grant = ConnectionGrant(personalTime),
                )
            val run = connection.start(profile, personalTime)
            val uuid = requireNotNull(run.batchId.uuid)
            UUID.fromString(run.newBatch().id.value) shouldBe uuid
            run.newBatch().id shouldBe run.newBatch().id
            val restored = PersonalConnection.restore(profile, connection.snapshot())
            restored.current?.newBatch()?.id shouldBe run.batchId
            val legacyId = ImportBatchId("${connection.id.value}.1")
            run.copy(batchId = legacyId).newBatch().id shouldBe legacyId
            shouldThrow<IllegalArgumentException> { run.copy(batchId = ImportBatchId("other.1")) }
        }
    })
