package us.myong.openhealth.domain

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class DomainTest :
    FunSpec({
        test("name is openhealth-domain") {
            Domain.NAME shouldBe "openhealth-domain"
        }
    })
