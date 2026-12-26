package us.myong.openhealth.domain.model

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.lang.reflect.Modifier

/** The fixture is the HL7 R4 4.0.1 resource-types code system minus the two abstract bases. */
class ResourceCoverageTest :
    FunSpec({
        test("all 146 concrete resource names resolve to different shared model classes with domain content") {
            val stream = requireNotNull(ResourceCoverageTest::class.java.getResourceAsStream("/r4-resource-types.txt"))
            val types = stream.bufferedReader().use { it.readLines() }
            types.size shouldBe 146
            val aliases = mapOf("List" to "ClinicalList", "Schedule" to "AppointmentSchedule")
            val models =
                types.map { resource ->
                    val name = aliases[resource] ?: resource
                    Class.forName("us.myong.openhealth.domain.model.$name")
                }
            models.distinct().size shouldBe 146
            for (model in models) {
                val fields = model.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }
                AggregateRoot::class.java.isAssignableFrom(model) shouldBe true
                fields.any { it.name != "id" } shouldBe true
                val setters = model.methods.filter { it.name.matches(Regex("set[A-Z].*")) && it.parameterCount == 1 }
                setters.map { it.toString() } shouldBe emptyList()
            }
        }
    })
