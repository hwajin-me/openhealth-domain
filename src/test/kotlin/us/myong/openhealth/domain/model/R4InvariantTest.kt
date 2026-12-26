package us.myong.openhealth.domain.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.time.OffsetDateTime
import java.util.Currency

class R4InvariantTest :
    FunSpec({

        val patient = PatientId("p")
        val root = Patient(patient)
        val term = CodeableConcept(text = "Synthetic")
        val code = Code("test")
        val system = Namespace("urn:example:test")
        val coding = Coding(code, system, "1")
        val canonical = Canonical(system)
        val publication = Publication(canonical, "Sample", PublicationStatus.ACTIVE)
        val at = OffsetDateTime.parse("2025-01-01T09:30:00Z")
        val time = ClinicalTime.At(at)
        val clinician = PractitionerId("clinician")
        val provider = CareProvider.Individual(clinician)

        test("only capability formats may use R4 shorthand for media types") {
            val id = CapabilityStatementId("formats")
            val formats = immutableListOf(Code("xml"), Code("json"), Code("ttl"), Code("application/fhir+json"))
            val version = Code("4.0.1")
            val kind = CapabilityKind.CAPABILITY
            CapabilityStatement(id, publication, time, kind, version, formats).formats shouldBe formats
            shouldThrow<IllegalArgumentException> {
                CapabilityStatement(id, publication, time, kind, version, immutableListOf(Code("plain")))
            }
            shouldThrow<IllegalArgumentException> {
                CapabilityStatement(id, publication, time, kind, Code("9.9.9"), formats)
            }
            val ref = Identifier("object")
            val media = Code("text/plain; charset=utf-8")
            Binary(BinaryId("doc"), media, ref).contentType shouldBe media
            for (invalid in listOf("xml", "text/", "/plain", "text/plain/extra")) {
                shouldThrow<IllegalArgumentException> { Binary(BinaryId("doc"), Code(invalid), ref) }
            }
        }

        test("profiles reject unknown versions and resource codes are case sensitive") {
            val wrong = Code("patient")
            shouldThrow<IllegalArgumentException> {
                ImplementationGuide(ImplementationGuideId("ig"), publication, code, immutableListOf(Code("4.0.2")))
            }
            shouldThrow<IllegalArgumentException> { GraphDefinition(GraphDefinitionId("g"), publication, wrong) }
            shouldThrow<IllegalArgumentException> { GraphLink(code, wrong) }
            shouldThrow<IllegalArgumentException> {
                val compartment = CompartmentDefinitionId("c")
                CompartmentDefinition(compartment, publication, Code("Patient"), true, immutableListOf(wrong))
            }
            val id = SearchParameterId("search")
            val type = SearchType.REFERENCE
            val bases = immutableListOf(Code("Resource"))
            SearchParameter(id, publication, "search", code, bases, type).bases shouldBe bases
            shouldThrow<IllegalArgumentException> {
                SearchParameter(id, publication, "search", code, immutableListOf(wrong), type)
            }
            shouldThrow<IllegalArgumentException> {
                SearchParameter(id, publication, "search", code, bases, type, targets = immutableListOf(wrong))
            }
        }

        test("a linkage needs a separate alternative or historical record") {
            val id = LinkageId("link")
            val source = root.reference()
            val duplicate = Patient(PatientId("duplicate")).reference()
            shouldThrow<IllegalArgumentException> { Linkage(id, source) }
            shouldThrow<IllegalArgumentException> { Linkage(id, source, immutableListOf(source)) }
            shouldThrow<IllegalArgumentException> {
                Linkage(id, source, immutableListOf(duplicate), immutableListOf(duplicate))
            }
            Linkage(id, source, historical = immutableListOf(duplicate)).historical.single() shouldBe duplicate
        }

        test("receipt cannot precede the end of specimen collection") {
            val collection = SpecimenCollection(ClinicalPeriod(time, ClinicalTime.At(at.plusHours(1))))
            val id = SpecimenId("container")
            shouldThrow<IllegalArgumentException> {
                Specimen(id, patient, term, collection = collection, receivedAt = at)
            }
            val received = Specimen(id, patient, term, collection = collection, receivedAt = at.plusHours(1))
            received.collection shouldBe collection
            SpecimenContainer(term, Quantity(BigDecimal.ONE)).minimumVolume shouldBe Quantity(BigDecimal.ONE)
        }

        test("a vaccination series records a positive dose number and an optional nonblank series") {
            val diseases = immutableListOf(term)
            VaccinationProtocol(diseases, 1, 2, "initial").doseNumber shouldBe 1
            shouldThrow<IllegalArgumentException> { VaccinationProtocol(diseases, 1, 2, " ") }
            shouldThrow<IllegalArgumentException> { VaccinationProtocol(diseases, 0) }
        }

        test("app-2, app-3 and app-4 keep timing and cancellation consistent") {
            val members = immutableListOf(AppointmentParticipant(root.reference(), ParticipationStatus.ACCEPTED))
            val id = AppointmentId("slot")
            val window = TimeWindow(at, at.plusHours(1))
            shouldThrow<IllegalArgumentException> { Appointment(id, AppointmentStatus.BOOKED, members) }
            shouldThrow<IllegalArgumentException> {
                Appointment(id, AppointmentStatus.BOOKED, members, window, cancellationReason = term)
            }
            Appointment(id, AppointmentStatus.WAITLIST, members).window shouldBe null
            val cancelled = Appointment(id, AppointmentStatus.CANCELLED, members, cancellationReason = term)
            cancelled.cancellationReason shouldBe term
        }

        test("bdl-7, bdl-8 and bdl-12 validate version keys and message headers") {
            val key = Namespace("https://example.org/Patient/p")
            val entry = BundleEntry(root.reference(), key, "1")
            val id = BundleId("b")
            shouldThrow<IllegalArgumentException> { entry.copy(fullUrl = Namespace(key.value + "/_history/1")) }
            shouldThrow<IllegalArgumentException> { Bundle(id, BundleType.MESSAGE, immutableListOf(entry)) }
            shouldThrow<IllegalArgumentException> { Bundle(id, BundleType.SEARCHSET, immutableListOf(entry, entry)) }
            Bundle(id, BundleType.SEARCHSET, immutableListOf(entry, entry.copy(version = "2"))).entries.size shouldBe 2
        }

        test("a task can have unknown intent, but a directive cannot become a task or prescription") {
            val id = TaskId("task")
            Task(id, TaskIntent.UNKNOWN, TaskStatus.DRAFT, term).intent shouldBe TaskIntent.UNKNOWN
            shouldThrow<IllegalArgumentException> { Task(id, RequestIntent.DIRECTIVE, TaskStatus.DRAFT, term) }
            shouldThrow<IllegalArgumentException> {
                MedicationRequest(
                    MedicationRequestId("rx"),
                    patient,
                    MedicationChoice.Coded(term),
                    MedicationRequestStatus.DRAFT,
                    RequestIntent.DIRECTIVE,
                )
            }
        }

        test("list deletions are changes and an empty reason excludes actual entries") {
            val entries = immutableListOf(ListEntry(root.reference(), deleted = true))

            fun list(
                mode: ListMode,
                reason: CodeableConcept? = null,
            ) = ClinicalList(ClinicalListId("list"), ListStatus.CURRENT, mode, entries = entries, emptyReason = reason)
            shouldThrow<IllegalArgumentException> { list(ListMode.WORKING) }
            shouldThrow<IllegalArgumentException> { list(ListMode.CHANGES, term) }
            list(ListMode.CHANGES).entries.single().deleted shouldBe true
        }

        test("a superseding document links the current version and stays with the same patient") {
            val file = Attachment(Code("application/pdf"), BinaryId("doc"))

            fun document(
                id: String,
                subject: PatientId,
                old: DocumentReferenceId? = null,
            ) = DocumentReference(
                DocumentReferenceId(id),
                DocumentStatus.CURRENT,
                immutableListOf(file),
                subject,
                replaces = old,
            )
            val original = document("original", patient)
            shouldThrow<IllegalArgumentException> { original.supersedeWith(document("new", patient)) }
            shouldThrow<IllegalArgumentException> {
                original.supersedeWith(document("new", PatientId("other"), original.id))
            }
            original.status shouldBe DocumentStatus.CURRENT
            original.supersedeWith(document("new", patient, original.id))
            original.status shouldBe DocumentStatus.SUPERSEDED
            shouldThrow<IllegalArgumentException> { DocumentSection("title") }
            shouldThrow<IllegalArgumentException> {
                DocumentSection("title", entries = immutableListOf(root.reference()), emptyReason = term)
            }
        }

        test("terminology lookup uses system, code and version while retaining mapping equivalence") {
            val mapping = ConceptMapping(coding, coding.copy(code = Code("other")), Equivalence.NARROWER)
            val map = ConceptMap(ConceptMapId("map"), publication, immutableListOf(mapping))
            map.translate(coding.copy(display = "Alias")).single() shouldBe mapping
            map.translate(coding.copy(version = "2")).isEmpty() shouldBe true
            shouldThrow<IllegalArgumentException> { mapping.copy(target = null) }
            shouldThrow<IllegalArgumentException> { mapping.copy(equivalence = Equivalence.UNMATCHED) }
        }

        test("qualified practitioners, encounter participants and mitigations share typed provider references") {
            val skill = Qualification(CodeableConcept(immutableListOf(coding)))
            val practitioner = Practitioner(clinician, qualifications = immutableListOf(skill))
            practitioner.holdsQualification(system, code) shouldBe true
            practitioner.holdsQualification(Namespace("urn:other"), code) shouldBe false
            val participant = EncounterParticipant(provider)
            participant.individual shouldBe ProcedurePerformer(provider).actor
            val team = TeamParticipant(practitioner.reference(), immutableListOf(term))
            val care =
                CareTeam(
                    CareTeamId("team"),
                    patient,
                    status = CareTeamStatus.ACTIVE,
                    participants = immutableListOf(team),
                )
            care.participants
                .single()
                .member.id shouldBe clinician
            shouldThrow<IllegalArgumentException> { EncounterDiagnosis(ConditionId("c"), rank = 0) }
            val issue =
                DetectedIssue(
                    DetectedIssueId("issue"),
                    ObservationStatus.FINAL,
                    patient,
                    severity = IssueSeverity.LOW,
                    mitigations = immutableListOf(Mitigation(term, provider, time)),
                )
            issue.mitigations.single().author shouldBe participant.individual
        }

        test("patient contact use, communication preference and identity assurance survive snapshots") {
            val name = PersonName(text = "Synthetic", use = NameUse.OFFICIAL)
            val address = Address(text = "Example", type = AddressType.POSTAL)
            val phone = ContactPoint(ContactSystem.PHONE, "000", ContactUse.MOBILE)
            val language = PatientCommunication(term, preferred = false)
            val details =
                Demographics(
                    names = immutableListOf(name),
                    addresses = immutableListOf(address),
                    contacts = immutableListOf(phone),
                    communication = immutableListOf(language),
                )
            val person =
                Person(
                    PersonId("person"),
                    names = details.names,
                    addresses = details.addresses,
                    links = immutableListOf(PersonLink(root.reference(), IdentityAssurance.LEVEL_2)),
                )
            person.links.single().target shouldBe root.reference()
            details.communication.single().preferred shouldBe false
            details.contacts.single().use shouldBe ContactUse.MOBILE
            Identifier("123", system, IdentifierUse.OFFICIAL).use shouldBe IdentifierUse.OFFICIAL
        }

        test("allergy risk is separate from a reaction and a condition stage retains assessment IDs") {
            val record =
                AllergyIntolerance(
                    AllergyIntoleranceId("a"),
                    patient,
                    term,
                    AllergyStatus.ACTIVE,
                    type = SensitivityType.INTOLERANCE,
                    categories = immutableListOf(AllergenCategory.FOOD),
                    criticality = Criticality.UNABLE_TO_ASSESS,
                )
            record.reactions.size shouldBe 0
            record.criticality shouldBe Criticality.UNABLE_TO_ASSESS
            val stage = ConditionStage(term, assessments = immutableListOf(ObservationId("assessment")))
            stage.assessments.single().value shouldBe "assessment"
        }

        test("a dose instruction, specimen volume and ingredient strength cannot imply invalid amounts") {
            val one = Quantity(BigDecimal.ONE)
            val zero = Quantity(BigDecimal.ZERO)
            val asNeeded = AsNeeded.ForCondition(term)
            Dosage(asNeeded = asNeeded).asNeeded shouldBe asNeeded
            shouldThrow<IllegalArgumentException> { Ingredient(term, strength = Ratio(zero, one)) }
            shouldThrow<IllegalArgumentException> { SpecimenContainer(term, zero) }
            val medication =
                Medication(
                    MedicationId("m"),
                    term,
                    MedicationStatus.ACTIVE,
                    ingredients = immutableListOf(Ingredient(term)),
                )
            medication.ingredients.single().substance shouldBe term
            val specimen = Specimen(SpecimenId("s"), patient, term, SpecimenStatus.UNSATISFACTORY)
            specimen.status shouldBe SpecimenStatus.UNSATISFACTORY
        }

        test("eligibility and claim amounts preserve currency and positive sequences") {
            val amount = Money(BigDecimal.TEN, Currency.getInstance("KRW"))
            val other = Money(BigDecimal.ONE, Currency.getInstance("USD"))
            shouldThrow<IllegalArgumentException> { CoverageClass(term, " ") }
            shouldThrow<IllegalArgumentException> { ClaimLine(0, term) }
            shouldThrow<IllegalArgumentException> { ClaimLine(1, term, unitPrice = amount, net = other) }
            shouldThrow<IllegalArgumentException> { Adjudication(term, amount, itemSequence = 0) }
            shouldThrow<IllegalArgumentException> {
                PaymentReconciliation(
                    PaymentReconciliationId("p"),
                    FinancialStatus.ACTIVE,
                    time,
                    ClinicalDate(2025),
                    amount,
                    allocations = immutableListOf(PaymentAllocation(term, other)),
                )
            }
            val billable = ChargeItem(ChargeItemId("charge"), ChargeStatus.BILLABLE, patient, term)
            billable.markBilled()
            billable.status shouldBe ChargeStatus.BILLED
            shouldThrow<IllegalStateException> { billable.markBilled() }
        }
    })
