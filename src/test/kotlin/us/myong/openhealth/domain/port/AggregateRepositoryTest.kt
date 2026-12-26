package us.myong.openhealth.domain.port

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import us.myong.openhealth.domain.model.Patient
import us.myong.openhealth.domain.model.PatientId

class AggregateRepositoryTest :
    FunSpec({
        test("the initial persistence version can be zero and cannot be negative") {
            val patient = Patient(PatientId("patient"))
            val initial = Versioned(patient, 0)
            initial.aggregate shouldBe patient
            initial.version shouldBe 0L
            shouldThrow<IllegalArgumentException> { initial.copy(version = -1) }
        }
    })
