package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.time.Instant

class PatientTest :
    FunSpec({

        test("absent, explicitly unknown and known values remain distinguishable") {
            val empty = Demographics()
            empty.gender shouldBe null
            empty.vitalStatus shouldBe null
            val known = empty.copy(gender = AdministrativeGender.UNKNOWN, vitalStatus = VitalStatus.Deceased())
            known.vitalStatus shouldBe VitalStatus.Deceased(null)
            known.gender shouldBe AdministrativeGender.UNKNOWN
            shouldThrow<IllegalArgumentException> { MultipleBirth.Multiple(0) }
            shouldThrow<IllegalArgumentException> {
                known.copy(
                    birthDate = ClinicalDate(2021),
                    vitalStatus = VitalStatus.Deceased(ClinicalTime.On(ClinicalDate(2020))),
                )
            }
        }

        test("patient lifecycle preserves previous snapshots, deduplicates identifiers and emits one event") {
            val patient = Patient(PatientId("p1"), status = PatientStatus.ACTIVE)
            val before = patient.identifiers
            val identifier = Identifier("123", Namespace("urn:example:clinic"))
            patient.addIdentifier(identifier)
            patient.addIdentifier(identifier)
            patient.addIdentifier(identifier.copy(system = Namespace("urn:example:other")))
            patient.identifiers.size shouldBe 2
            before.size shouldBe 0
            patient.updateDemographics(Demographics(names = immutableListOf(PersonName(text = "Example"))))
            patient.demographics.names
                .single()
                .text shouldBe "Example"
            patient.deactivate(Instant.EPOCH) shouldBe PatientDeactivated(patient.id, Instant.EPOCH)
            patient.status shouldBe PatientStatus.INACTIVE
            shouldThrow<IllegalStateException> { patient.deactivate(Instant.EPOCH) }
            val invalid = Patient(PatientId("p2"), status = PatientStatus.ENTERED_IN_ERROR)
            shouldThrow<IllegalStateException> { invalid.addIdentifier(identifier) }
            shouldThrow<IllegalStateException> { invalid.updateDemographics(Demographics()) }
        }

        test("human names preserve component order and invalid contact details fail early") {
            val parts = mutableListOf("First", "Middle")
            val name = PersonName(family = "Example", given = ImmutableList(parts))
            parts.reverse()
            name.given.toList() shouldBe listOf("First", "Middle")
            shouldThrow<IllegalArgumentException> { PersonName() }
            shouldThrow<IllegalArgumentException> { PersonName(given = immutableListOf("")) }
            shouldThrow<IllegalArgumentException> { ContactPoint(ContactSystem.EMAIL, "test@example.org", rank = 0) }
            shouldThrow<IllegalArgumentException> { Address() }
            shouldThrow<IllegalArgumentException> { PatientContact(immutableListOf()) }
        }

        test("directory references cannot point to themselves or invent a role or a location") {
            val orgId = OrganizationId("org")
            shouldThrow<IllegalArgumentException> { Organization(orgId) }
            shouldThrow<IllegalArgumentException> { Organization(orgId, "Example", parent = orgId) }
            shouldThrow<IllegalArgumentException> {
                Organization(
                    orgId,
                    "Example",
                    addresses = immutableListOf(Address(city = "City", use = AddressUse.HOME)),
                )
            }
            shouldThrow<IllegalArgumentException> { PractitionerRole(PractitionerRoleId("r"), null, null) }
            shouldThrow<IllegalArgumentException> { Coordinates(90.01, 0.0) }
            shouldThrow<IllegalArgumentException> { Location(LocationId("l"), "Location", partOf = LocationId("l")) }
        }
    })
