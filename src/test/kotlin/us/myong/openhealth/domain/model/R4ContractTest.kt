package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.lang.reflect.InvocationTargetException
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor

private data class RequiredElement(
    val resource: String,
    val name: String,
    val maximum: String,
    val property: String,
    val binding: String,
)

private fun fixture(name: String): List<String> =
    requireNotNull(R4ContractTest::class.java.getResourceAsStream("/$name")).bufferedReader().use { it.readLines() }

private fun Any.read(path: String): Any =
    path.split('.').fold(this) { current, property ->
        val accessor = current::class.memberProperties.single { it.name == property }
        requireNotNull(accessor.getter.call(current)) { "No value for $path" }
    }

/** These spellings come from R4. The production model does not serialize exchange codes. */
private fun Enum<*>.exchangeCode(): String =
    when (this) {
        is BoundCode -> code.value
        else -> name.lowercase().replace('_', '-')
    }

private fun assertBinding(
    value: Any,
    field: RequiredElement,
    sets: Map<String, Set<String>>,
) {
    val binding = field.binding
    if (binding == "-") return
    if (binding == "mimetypes") {
        val code = (value as Code).value
        val simple = field.resource == "CapabilityStatement" && code in setOf("json", "xml", "ttl")
        (simple || code.substringBefore(';').trimEnd().matches(Regex("[^/\\s]+/[^/\\s]+"))) shouldBe true
        return
    }
    val expected = sets.getValue(binding)
    when (value) {
        is Code -> (value.value in expected) shouldBe true
        is Enum<*> -> {
            val allowed =
                value.declaringJavaClass.enumConstants
                    .filterNot { binding == "medicationrequest-intent" && it == RequestIntent.DIRECTIVE }
                    .map { it.exchangeCode() }
            allowed.toSet() shouldBe expected
            allowed.size shouldBe expected.size
            (value.exchangeCode() in expected) shouldBe true
        }
        else -> error("Unsupported required binding $binding")
    }
}

/** Exercise the same public constructor with exactly one required collection removed. */
private fun assertRequiredCollection(
    root: AggregateRoot<*>,
    property: String,
) {
    val constructor = requireNotNull(root::class.primaryConstructor)
    val args =
        constructor.parameters.associateWith { parameter ->
            val name = requireNotNull(parameter.name)
            if (name == property) {
                immutableListOf<Any>()
            } else {
                root::class
                    .memberProperties
                    .single { it.name == name }
                    .getter
                    .call(root)
            }
        }
    val failure = shouldThrow<InvocationTargetException> { constructor.callBy(args) }
    (failure.cause is IllegalArgumentException) shouldBe true
}

class R4ContractTest :
    FunSpec({
        val required =
            fixture("r4-required.tsv").map { line ->
                val (resource, name, max, property, binding) = line.split('\t')
                RequiredElement(resource, name, max, property, binding)
            }
        val sets =
            fixture("r4-bindings.tsv").associate { line ->
                val (name, codes) = line.split('\t')
                name to codes.split(' ').toSet()
            }
        val types = fixture("r4-resource-types.txt")

        test("the R4 snapshot covers every resource and unique required root element") {
            R4Samples.examples.keys shouldBe types.toSet()
            required.size shouldBe 306
            required.distinctBy { it.resource to it.name }.size shouldBe required.size
            required.all { it.resource in types } shouldBe true
            sets.size shouldBe 66
            sets.getValue("resource-types").all { Code(it).isResourceType() } shouldBe true
            sets.getValue("FHIR-version").all { Code(it).isFhirVersion() } shouldBe true
        }

        for (name in types) {
            val fields = required.filter { it.resource == name }
            test("$name preserves identity, required elements, cardinalities and bound codes") {
                val make = R4Samples.examples.getValue(name)
                val root = make()
                val model =
                    when (name) {
                        "List" -> "ClinicalList"
                        "Schedule" -> "AppointmentSchedule"
                        else -> name
                    }
                root::class.simpleName shouldBe model
                root.id.value shouldBe "sample"
                root.pendingEvents.size shouldBe 0
                val restored = make()
                restored shouldBe root
                restored.hashCode() shouldBe root.hashCode()
                for (field in fields) {
                    withClue("$name.${field.name} -> ${field.property}") {
                        val actual = root.read(field.property)
                        val values = if (actual is Collection<*>) actual.toList() else listOf(actual)
                        values.isNotEmpty() shouldBe true
                        if (field.maximum == "1") values.size shouldBe 1
                        for (item in values) assertBinding(requireNotNull(item), field, sets)
                    }
                }
            }

            fields.filter { it.maximum == "*" && name != "Linkage" }.forEach { field ->
                test("$name rejects an empty required ${field.name}") {
                    assertRequiredCollection(R4Samples.examples.getValue(name)(), field.property)
                }
            }
        }
    })
