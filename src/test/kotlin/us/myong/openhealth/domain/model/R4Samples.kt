package us.myong.openhealth.domain.model

import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneOffset
import java.util.Currency

/** Synthetic constructor examples. Tests resolve actual domain properties against independent R4 definitions. */
internal object R4Samples {
    private val system = Namespace("urn:example:codes")
    private val code = Code("example")
    private val coding = Coding(code, system)
    private val concept = CodeableConcept(immutableListOf(coding))
    private val canonical = Canonical(system, "1")
    private val publication = Publication(canonical, "Example", PublicationStatus.ACTIVE)
    private val date = ClinicalDate(2025, 1, 1)
    private val instant = Instant.parse("2025-01-01T10:00:00Z")
    private val time = ClinicalTime.At(instant.atOffset(ZoneOffset.UTC))
    private val window = TimeWindow(time.timestamp, time.timestamp.plusHours(1))
    private val patient = RecordLink(Patient::class, PatientId("patient"))
    private val staff = RecordLink(Practitioner::class, PractitionerId("staff"))
    private val money = Money(BigDecimal.ONE, Currency.getInstance("KRW"))
    private val amount = Quantity(BigDecimal.ONE)
    private val file = Attachment(Code("application/pdf"), BinaryId("binary"))

    val examples: Map<String, () -> AggregateRoot<*>> =
        mapOf(
            "Account" to {
                Account(
                    id = AccountId("sample"),
                    status = AccountStatus.ACTIVE,
                    patientId = PatientId("patientId"),
                )
            },
            "ActivityDefinition" to {
                ActivityDefinition(
                    id = ActivityDefinitionId("sample"),
                    publication = publication,
                    kind = RequestResourceType.SERVICE_REQUEST.code,
                )
            },
            "AdverseEvent" to {
                AdverseEvent(
                    id = AdverseEventId("sample"),
                    patientId = PatientId("patientId"),
                    actuality = EventActuality.ACTUAL,
                    event = concept,
                )
            },
            "AllergyIntolerance" to {
                AllergyIntolerance(
                    id = AllergyIntoleranceId("sample"),
                    patientId = PatientId("patientId"),
                    code = concept,
                    status = AllergyStatus.ACTIVE,
                )
            },
            "Appointment" to {
                Appointment(
                    id = AppointmentId("sample"),
                    status = AppointmentStatus.PROPOSED,
                    participants = immutableListOf(AppointmentParticipant(patient, ParticipationStatus.ACCEPTED)),
                )
            },
            "AppointmentResponse" to {
                AppointmentResponse(
                    id = AppointmentResponseId("sample"),
                    appointmentId = AppointmentId("appointmentId"),
                    actor = patient,
                    status = ParticipationStatus.ACCEPTED,
                )
            },
            "AuditEvent" to {
                AuditEvent(
                    id = AuditEventId("sample"),
                    type = coding,
                    action = AuditAction.CREATE,
                    recorded = instant,
                    agents = immutableListOf(AuditAgent(staff, true)),
                    source = patient,
                    outcome = AuditOutcome.SUCCESS,
                )
            },
            "Basic" to {
                Basic(
                    id = BasicId("sample"),
                    code = concept,
                )
            },
            "Binary" to {
                Binary(
                    id = BinaryId("sample"),
                    contentType = Code("application/pdf"),
                    storage = Identifier("ref"),
                )
            },
            "BiologicallyDerivedProduct" to {
                BiologicallyDerivedProduct(
                    id = BiologicallyDerivedProductId("sample"),
                    category = ProductCategory.ORGAN,
                    code = concept,
                    source = patient,
                )
            },
            "BodyStructure" to {
                BodyStructure(
                    id = BodyStructureId("sample"),
                    patientId = PatientId("patientId"),
                    location = concept,
                )
            },
            "Bundle" to {
                Bundle(
                    id = BundleId("sample"),
                    type = BundleType.COLLECTION,
                )
            },
            "CapabilityStatement" to {
                CapabilityStatement(
                    id = CapabilityStatementId("sample"),
                    publication = publication,
                    date = time,
                    kind = CapabilityKind.INSTANCE,
                    fhirVersion = Code("4.0.1"),
                    formats = immutableListOf(Code("application/fhir+json"), Code("json")),
                )
            },
            "CarePlan" to {
                CarePlan(
                    id = CarePlanId("sample"),
                    patientId = PatientId("patientId"),
                    status = RequestStatus.DRAFT,
                    intent = CarePlanIntent.PROPOSAL,
                )
            },
            "CareTeam" to {
                CareTeam(
                    id = CareTeamId("sample"),
                    patientId = PatientId("patientId"),
                    name = "Team",
                )
            },
            "CatalogEntry" to {
                CatalogEntry(
                    id = CatalogEntryId("sample"),
                    orderable = true,
                    item = patient,
                )
            },
            "ChargeItem" to {
                ChargeItem(
                    id = ChargeItemId("sample"),
                    status = ChargeStatus.PLANNED,
                    patientId = PatientId("patientId"),
                    code = concept,
                )
            },
            "ChargeItemDefinition" to {
                ChargeItemDefinition(
                    id = ChargeItemDefinitionId("sample"),
                    publication = publication,
                    code = concept,
                    price = money,
                )
            },
            "Claim" to {
                Claim(
                    id = ClaimId("sample"),
                    status = FinancialStatus.ACTIVE,
                    type = concept,
                    use = ClaimUse.CLAIM,
                    patientId = PatientId("patientId"),
                    created = time,
                    provider = CareProvider.Individual(PractitionerId("staff")),
                    priority = concept,
                    insurance = immutableListOf(ClaimInsurance(1, true, CoverageId("plan"))),
                )
            },
            "ClaimResponse" to {
                ClaimResponse(
                    id = ClaimResponseId("sample"),
                    status = FinancialStatus.ACTIVE,
                    type = concept,
                    use = ClaimUse.CLAIM,
                    patientId = PatientId("patientId"),
                    created = time,
                    insurer = OrganizationId("insurer"),
                    outcome = ProcessingOutcome.QUEUED,
                )
            },
            "ClinicalImpression" to {
                ClinicalImpression(
                    id = ClinicalImpressionId("sample"),
                    patientId = PatientId("patientId"),
                    status = AssessmentStatus.IN_PROGRESS,
                )
            },
            "CodeSystem" to {
                CodeSystem(
                    id = CodeSystemId("sample"),
                    publication = publication,
                    content = CodeContent.NOT_PRESENT,
                    caseSensitive = true,
                )
            },
            "Communication" to {
                Communication(
                    id = CommunicationId("sample"),
                    status = EventStatus.PREPARATION,
                )
            },
            "CommunicationRequest" to {
                CommunicationRequest(
                    id = CommunicationRequestId("sample"),
                    status = RequestStatus.DRAFT,
                )
            },
            "CompartmentDefinition" to {
                CompartmentDefinition(
                    id = CompartmentDefinitionId("sample"),
                    publication = publication,
                    code = Code("Patient"),
                    search = true,
                )
            },
            "Composition" to {
                Composition(
                    id = CompositionId("sample"),
                    status = CompositionStatus.PRELIMINARY,
                    type = concept,
                    date = time,
                    authors = immutableListOf(patient),
                    title = "Example",
                )
            },
            "ConceptMap" to {
                ConceptMap(
                    id = ConceptMapId("sample"),
                    publication = publication,
                    mappings = immutableListOf(ConceptMapping(coding, coding, Equivalence.EQUAL)),
                )
            },
            "Condition" to {
                Condition(
                    id = ConditionId("sample"),
                    patientId = PatientId("patientId"),
                    code = concept,
                    status = ConditionStatus.ACTIVE,
                )
            },
            "Consent" to {
                Consent(
                    id = ConsentId("sample"),
                    patientId = PatientId("patientId"),
                    status = ConsentStatus.DRAFT,
                    scope = concept,
                    categories = immutableListOf(concept),
                )
            },
            "Contract" to {
                Contract(
                    id = ContractId("sample"),
                    status = ContractStatus.AMENDED,
                    parties = immutableListOf(patient),
                    terms = immutableListOf(concept),
                )
            },
            "Coverage" to {
                Coverage(
                    id = CoverageId("sample"),
                    beneficiary = PatientId("beneficiary"),
                    status = CoverageStatus.ACTIVE,
                    payors = immutableListOf(Payor.Individual(PatientId("patient"))),
                )
            },
            "CoverageEligibilityRequest" to {
                CoverageEligibilityRequest(
                    id = CoverageEligibilityRequestId("sample"),
                    status = FinancialStatus.ACTIVE,
                    purposes = immutableListOf(EligibilityPurpose.AUTH_REQUIREMENTS),
                    patientId = PatientId("patientId"),
                    created = time,
                    insurer = OrganizationId("insurer"),
                )
            },
            "CoverageEligibilityResponse" to {
                CoverageEligibilityResponse(
                    id = CoverageEligibilityResponseId("sample"),
                    status = FinancialStatus.ACTIVE,
                    purposes = immutableListOf(EligibilityPurpose.AUTH_REQUIREMENTS),
                    patientId = PatientId("patientId"),
                    created = time,
                    insurer = OrganizationId("insurer"),
                    request = CoverageEligibilityRequestId("request"),
                    outcome = ProcessingOutcome.QUEUED,
                )
            },
            "DetectedIssue" to {
                DetectedIssue(
                    id = DetectedIssueId("sample"),
                    status = ObservationStatus.REGISTERED,
                )
            },
            "Device" to {
                Device(
                    id = DeviceId("sample"),
                    type = concept,
                )
            },
            "DeviceDefinition" to {
                DeviceDefinition(
                    id = DeviceDefinitionId("sample"),
                    name = "Example",
                    type = concept,
                )
            },
            "DeviceMetric" to {
                DeviceMetric(
                    id = DeviceMetricId("sample"),
                    type = concept,
                    category = MetricCategory.MEASUREMENT,
                )
            },
            "DeviceRequest" to {
                DeviceRequest(
                    id = DeviceRequestId("sample"),
                    patientId = PatientId("patientId"),
                    intent = RequestIntent.PROPOSAL,
                    device = DeviceChoice.Kind(concept),
                )
            },
            "DeviceUseStatement" to {
                DeviceUseStatement(
                    id = DeviceUseStatementId("sample"),
                    status = DeviceUseStatus.ACTIVE,
                    patientId = PatientId("patientId"),
                    device = DeviceId("device"),
                )
            },
            "DiagnosticReport" to {
                DiagnosticReport(
                    id = DiagnosticReportId("sample"),
                    patientId = PatientId("patientId"),
                    code = concept,
                    status = ReportStatus.REGISTERED,
                )
            },
            "DocumentManifest" to {
                DocumentManifest(
                    id = DocumentManifestId("sample"),
                    status = DocumentStatus.CURRENT,
                    content = immutableListOf(patient),
                )
            },
            "DocumentReference" to {
                DocumentReference(
                    id = DocumentReferenceId("sample"),
                    status = DocumentStatus.CURRENT,
                    content = immutableListOf(file),
                )
            },
            "EffectEvidenceSynthesis" to {
                EffectEvidenceSynthesis(
                    id = EffectEvidenceSynthesisId("sample"),
                    publication = publication,
                    population = EvidenceVariableId("population"),
                    exposure = EvidenceVariableId("exposure"),
                    alternative = EvidenceVariableId("alternative"),
                    outcome = EvidenceVariableId("outcome"),
                )
            },
            "Encounter" to {
                Encounter(
                    id = EncounterId("sample"),
                    patientId = PatientId("patientId"),
                    classification = coding,
                )
            },
            "Endpoint" to {
                Endpoint(
                    id = EndpointId("sample"),
                    status = EndpointStatus.ACTIVE,
                    connectionType = coding,
                    payloadTypes = immutableListOf(concept),
                    address = system,
                )
            },
            "EnrollmentRequest" to {
                EnrollmentRequest(
                    id = EnrollmentRequestId("sample"),
                    status = FinancialStatus.ACTIVE,
                    candidate = PatientId("candidate"),
                    coverage = CoverageId("coverage"),
                    insurer = OrganizationId("insurer"),
                )
            },
            "EnrollmentResponse" to {
                EnrollmentResponse(
                    id = EnrollmentResponseId("sample"),
                    status = FinancialStatus.ACTIVE,
                    request = EnrollmentRequestId("request"),
                    outcome = ProcessingOutcome.QUEUED,
                )
            },
            "EpisodeOfCare" to {
                EpisodeOfCare(
                    id = EpisodeOfCareId("sample"),
                    patientId = PatientId("patientId"),
                    status = EpisodeStatus.PLANNED,
                )
            },
            "EventDefinition" to {
                EventDefinition(
                    id = EventDefinitionId("sample"),
                    publication = publication,
                    triggers = immutableListOf(ClinicalTrigger(TriggerType.NAMED_EVENT.code, name = code)),
                )
            },
            "Evidence" to {
                Evidence(
                    id = EvidenceId("sample"),
                    publication = publication,
                    exposureBackground = canonical,
                )
            },
            "EvidenceVariable" to {
                EvidenceVariable(
                    id = EvidenceVariableId("sample"),
                    publication = publication,
                    characteristics = immutableListOf(StudyCharacteristic(canonical)),
                )
            },
            "ExampleScenario" to {
                ExampleScenario(
                    id = ExampleScenarioId("sample"),
                    publication = publication,
                )
            },
            "ExplanationOfBenefit" to {
                ExplanationOfBenefit(
                    id = ExplanationOfBenefitId("sample"),
                    status = BenefitStatus.ACTIVE,
                    type = concept,
                    use = ClaimUse.CLAIM,
                    patientId = PatientId("patientId"),
                    created = time,
                    insurer = OrganizationId("insurer"),
                    provider = CareProvider.Individual(PractitionerId("staff")),
                    outcome = ProcessingOutcome.QUEUED,
                    insurance = immutableListOf(ClaimInsurance(1, true, CoverageId("plan"))),
                )
            },
            "FamilyMemberHistory" to {
                FamilyMemberHistory(
                    id = FamilyMemberHistoryId("sample"),
                    patientId = PatientId("patientId"),
                    relationship = concept,
                    status = FamilyHistoryStatus.PARTIAL,
                )
            },
            "Flag" to {
                Flag(
                    id = FlagId("sample"),
                    patientId = PatientId("patientId"),
                    status = FlagStatus.ACTIVE,
                    code = concept,
                )
            },
            "Goal" to {
                Goal(
                    id = GoalId("sample"),
                    patientId = PatientId("patientId"),
                    description = concept,
                    status = GoalStatus.PROPOSED,
                )
            },
            "GraphDefinition" to {
                GraphDefinition(
                    id = GraphDefinitionId("sample"),
                    publication = publication,
                    start = Code("Patient"),
                )
            },
            "Group" to {
                Group(
                    id = GroupId("sample"),
                    type = GroupType.PERSON,
                    actual = true,
                )
            },
            "GuidanceResponse" to {
                GuidanceResponse(
                    id = GuidanceResponseId("sample"),
                    module = canonical,
                    status = GuidanceStatus.SUCCESS,
                )
            },
            "HealthcareService" to {
                HealthcareService(
                    id = HealthcareServiceId("sample"),
                    name = "Example",
                    provider = OrganizationId("provider"),
                )
            },
            "ImagingStudy" to {
                ImagingStudy(
                    id = ImagingStudyId("sample"),
                    patientId = PatientId("patientId"),
                    status = ImagingStudyStatus.REGISTERED,
                    studyUid = DicomUid("1.2.3"),
                )
            },
            "Immunization" to {
                Immunization(
                    id = ImmunizationId("sample"),
                    patientId = PatientId("patientId"),
                    vaccine = concept,
                    status = ImmunizationStatus.COMPLETED,
                    occurrence = ImmunizationOccurrence.Dated(time),
                )
            },
            "ImmunizationEvaluation" to {
                ImmunizationEvaluation(
                    id = ImmunizationEvaluationId("sample"),
                    patientId = PatientId("patientId"),
                    status = EvaluationStatus.COMPLETED,
                    targetDisease = concept,
                    event = ImmunizationId("event"),
                    doseStatus = concept,
                )
            },
            "ImmunizationRecommendation" to {
                ImmunizationRecommendation(
                    id = ImmunizationRecommendationId("sample"),
                    patientId = PatientId("patientId"),
                    date = time,
                    recommendations = immutableListOf(ImmunizationForecast(concept, immutableListOf(concept))),
                )
            },
            "ImplementationGuide" to {
                ImplementationGuide(
                    id = ImplementationGuideId("sample"),
                    publication = publication,
                    packageId = code,
                    versions = immutableListOf(Code("4.0.1")),
                )
            },
            "InsurancePlan" to {
                InsurancePlan(
                    id = InsurancePlanId("sample"),
                    name = "Example",
                )
            },
            "Invoice" to {
                Invoice(
                    id = InvoiceId("sample"),
                    status = InvoiceStatus.DRAFT,
                    patientId = PatientId("patientId"),
                    account = AccountId("account"),
                    lines = immutableListOf(InvoiceLine(ChargeItemId("charge"), money)),
                )
            },
            "Library" to {
                Library(
                    id = LibraryId("sample"),
                    publication = publication,
                    type = concept,
                )
            },
            "Linkage" to {
                Linkage(
                    id = LinkageId("sample"),
                    source = patient,
                    alternatives = immutableListOf(staff),
                )
            },
            "List" to {
                ClinicalList(
                    id = ClinicalListId("sample"),
                    status = ListStatus.CURRENT,
                    mode = ListMode.SNAPSHOT,
                    entries = immutableListOf(ListEntry(patient)),
                )
            },
            "Location" to {
                Location(
                    id = LocationId("sample"),
                    name = "Example",
                )
            },
            "Measure" to {
                Measure(
                    id = MeasureId("sample"),
                    publication = publication,
                    scoring = concept,
                    populations = immutableListOf(MeasurePopulation(concept, code)),
                )
            },
            "MeasureReport" to {
                MeasureReport(
                    id = MeasureReportId("sample"),
                    status = MeasureReportStatus.COMPLETE,
                    type = MeasureReportType.SUMMARY,
                    measure = canonical,
                    period = ClinicalPeriod(time),
                )
            },
            "Media" to {
                Media(
                    id = MediaId("sample"),
                    status = EventStatus.PREPARATION,
                    content = file,
                )
            },
            "Medication" to {
                Medication(
                    id = MedicationId("sample"),
                    code = concept,
                )
            },
            "MedicationAdministration" to {
                MedicationAdministration(
                    id = MedicationAdministrationId("sample"),
                    patientId = PatientId("patientId"),
                    medication = MedicationChoice.Coded(concept),
                    status = AdministrationStatus.IN_PROGRESS,
                    effective = time,
                )
            },
            "MedicationDispense" to {
                MedicationDispense(
                    id = MedicationDispenseId("sample"),
                    status = DispenseStatus.PREPARATION,
                    medication = MedicationChoice.Coded(concept),
                )
            },
            "MedicationKnowledge" to {
                MedicationKnowledge(
                    id = MedicationKnowledgeId("sample"),
                    code = concept,
                )
            },
            "MedicationRequest" to {
                MedicationRequest(
                    id = MedicationRequestId("sample"),
                    patientId = PatientId("patientId"),
                    medication = MedicationChoice.Coded(concept),
                    status = MedicationRequestStatus.ACTIVE,
                    intent = RequestIntent.PROPOSAL,
                )
            },
            "MedicationStatement" to {
                MedicationStatement(
                    id = MedicationStatementId("sample"),
                    patientId = PatientId("patientId"),
                    medication = MedicationChoice.Coded(concept),
                    status = MedicationStatementStatus.ACTIVE,
                )
            },
            "MedicinalProduct" to {
                MedicinalProduct(
                    id = MedicinalProductId("sample"),
                    names = immutableListOf("Example"),
                )
            },
            "MedicinalProductAuthorization" to {
                MedicinalProductAuthorization(
                    id = MedicinalProductAuthorizationId("sample"),
                    product = MedicinalProductId("product"),
                    holder = OrganizationId("holder"),
                    authorization = Identifier("ref"),
                    countries = immutableListOf(concept),
                )
            },
            "MedicinalProductContraindication" to {
                MedicinalProductContraindication(
                    id = MedicinalProductContraindicationId("sample"),
                    products = immutableListOf(MedicinalProductId("products")),
                    disease = concept,
                )
            },
            "MedicinalProductIndication" to {
                MedicinalProductIndication(
                    id = MedicinalProductIndicationId("sample"),
                    products = immutableListOf(MedicinalProductId("products")),
                    disease = concept,
                )
            },
            "MedicinalProductIngredient" to {
                MedicinalProductIngredient(
                    id = MedicinalProductIngredientId("sample"),
                    role = concept,
                    substance = SubstanceSpecificationId("substance"),
                )
            },
            "MedicinalProductInteraction" to {
                MedicinalProductInteraction(
                    id = MedicinalProductInteractionId("sample"),
                    products = immutableListOf(MedicinalProductId("products")),
                    interactants = immutableListOf(concept),
                )
            },
            "MedicinalProductManufactured" to {
                MedicinalProductManufactured(
                    id = MedicinalProductManufacturedId("sample"),
                    doseForm = concept,
                    quantity = amount,
                )
            },
            "MedicinalProductPackaged" to {
                MedicinalProductPackaged(
                    id = MedicinalProductPackagedId("sample"),
                    items = immutableListOf(PackagedItem(concept, amount, MedicinalProductManufacturedId("item"))),
                )
            },
            "MedicinalProductPharmaceutical" to {
                MedicinalProductPharmaceutical(
                    id = MedicinalProductPharmaceuticalId("sample"),
                    doseForm = concept,
                    routes = immutableListOf(concept),
                )
            },
            "MedicinalProductUndesirableEffect" to {
                MedicinalProductUndesirableEffect(
                    id = MedicinalProductUndesirableEffectId("sample"),
                    products = immutableListOf(MedicinalProductId("products")),
                    symptom = concept,
                )
            },
            "MessageDefinition" to {
                MessageDefinition(
                    id = MessageDefinitionId("sample"),
                    publication = publication,
                    date = time,
                    event = coding,
                )
            },
            "MessageHeader" to {
                MessageHeader(
                    id = MessageHeaderId("sample"),
                    event = coding,
                    source = system,
                )
            },
            "MolecularSequence" to {
                MolecularSequence(
                    id = MolecularSequenceId("sample"),
                    coordinateSystem = CoordinateSystem.ZERO_BASED,
                )
            },
            "NamingSystem" to {
                NamingSystem(
                    id = NamingSystemId("sample"),
                    publication = publication,
                    kind = NamingSystemKind.CODESYSTEM,
                    date = time,
                    identifiers = immutableListOf(NamingIdentifier(NamingIdentifierType.URI, "urn:example")),
                )
            },
            "NutritionOrder" to {
                NutritionOrder(
                    id = NutritionOrderId("sample"),
                    patientId = PatientId("patientId"),
                    status = RequestStatus.DRAFT,
                    intent = RequestIntent.PROPOSAL,
                    orderedAt = time,
                    diets = immutableListOf(concept),
                )
            },
            "Observation" to {
                Observation(
                    id = ObservationId("sample"),
                    patientId = PatientId("patientId"),
                    code = concept,
                    status = ObservationStatus.REGISTERED,
                    result = ObservationResult.Flag(false),
                )
            },
            "ObservationDefinition" to {
                ObservationDefinition(
                    id = ObservationDefinitionId("sample"),
                    code = concept,
                )
            },
            "OperationDefinition" to {
                OperationDefinition(
                    id = OperationDefinitionId("sample"),
                    publication = publication,
                    kind = OperationKind.OPERATION,
                    code = code,
                    system = true,
                    type = true,
                    instance = true,
                )
            },
            "OperationOutcome" to {
                OperationOutcome(
                    id = OperationOutcomeId("sample"),
                    issues = immutableListOf(OperationIssue(OperationSeverity.INFORMATION, Code("informational"))),
                )
            },
            "Organization" to {
                Organization(
                    id = OrganizationId("sample"),
                    name = "Clinic",
                )
            },
            "OrganizationAffiliation" to {
                OrganizationAffiliation(
                    id = OrganizationAffiliationId("sample"),
                    organization = OrganizationId("organization"),
                    partner = OrganizationId("partner"),
                    roles = immutableListOf(concept),
                )
            },
            "Parameters" to {
                Parameters(
                    id = ParametersId("sample"),
                    parameters = immutableListOf(OperationParameter(code, ParameterValue.Flag(false))),
                )
            },
            "Patient" to {
                Patient(
                    id = PatientId("sample"),
                    status = PatientStatus.ACTIVE,
                )
            },
            "PaymentNotice" to {
                PaymentNotice(
                    id = PaymentNoticeId("sample"),
                    status = FinancialStatus.ACTIVE,
                    created = time,
                    payment = PaymentReconciliationId("payment"),
                    recipient = OrganizationId("recipient"),
                    amount = money,
                )
            },
            "PaymentReconciliation" to {
                PaymentReconciliation(
                    id = PaymentReconciliationId("sample"),
                    status = FinancialStatus.ACTIVE,
                    created = time,
                    paymentDate = date,
                    paymentAmount = money,
                )
            },
            "Person" to {
                Person(
                    id = PersonId("sample"),
                    names = immutableListOf(PersonName(text = "Example")),
                )
            },
            "PlanDefinition" to {
                PlanDefinition(
                    id = PlanDefinitionId("sample"),
                    publication = publication,
                )
            },
            "Practitioner" to {
                Practitioner(
                    id = PractitionerId("sample"),
                    names = immutableListOf(PersonName(text = "Example")),
                )
            },
            "PractitionerRole" to {
                PractitionerRole(
                    id = PractitionerRoleId("sample"),
                    practitionerId = PractitionerId("practitionerId"),
                    organizationId = OrganizationId("organizationId"),
                )
            },
            "Procedure" to {
                Procedure(
                    id = ProcedureId("sample"),
                    patientId = PatientId("patientId"),
                    code = concept,
                    status = ProcedureStatus.PREPARATION,
                )
            },
            "Provenance" to {
                Provenance(
                    id = ProvenanceId("sample"),
                    targets = immutableListOf(RecordVersion(patient, 1)),
                    recorded = instant,
                    agents = immutableListOf(ProvenanceAgent(staff)),
                )
            },
            "Questionnaire" to {
                Questionnaire(
                    id = QuestionnaireId("sample"),
                    publication = publication,
                    items = immutableListOf(QuestionItem(code, QuestionType.BOOLEAN, "Example")),
                )
            },
            "QuestionnaireResponse" to {
                QuestionnaireResponse(
                    id = QuestionnaireResponseId("sample"),
                    questionnaire = canonical,
                    status = ResponseStatus.IN_PROGRESS,
                    patientId = PatientId("patientId"),
                    answers = immutableListOf(QuestionAnswer(code, AnswerValue.Flag(true))),
                )
            },
            "RelatedPerson" to {
                RelatedPerson(
                    id = RelatedPersonId("sample"),
                    patientId = PatientId("patientId"),
                    relationships = immutableListOf(concept),
                )
            },
            "RequestGroup" to {
                RequestGroup(
                    id = RequestGroupId("sample"),
                    status = RequestStatus.DRAFT,
                    intent = RequestIntent.PROPOSAL,
                )
            },
            "ResearchDefinition" to {
                ResearchDefinition(
                    id = ResearchDefinitionId("sample"),
                    publication = publication,
                    population = canonical,
                )
            },
            "ResearchElementDefinition" to {
                ResearchElementDefinition(
                    id = ResearchElementDefinitionId("sample"),
                    publication = publication,
                    type = ResearchElementType.POPULATION,
                    characteristics = immutableListOf(StudyCharacteristic(canonical)),
                )
            },
            "ResearchStudy" to {
                ResearchStudy(
                    id = ResearchStudyId("sample"),
                    status = StudyStatus.ACTIVE,
                    title = "Example",
                )
            },
            "ResearchSubject" to {
                ResearchSubject(
                    id = ResearchSubjectId("sample"),
                    status = SubjectStatus.CANDIDATE,
                    study = ResearchStudyId("study"),
                    participant = PatientId("participant"),
                )
            },
            "RiskAssessment" to {
                RiskAssessment(
                    id = RiskAssessmentId("sample"),
                    patientId = PatientId("patientId"),
                    status = ObservationStatus.REGISTERED,
                )
            },
            "RiskEvidenceSynthesis" to {
                RiskEvidenceSynthesis(
                    id = RiskEvidenceSynthesisId("sample"),
                    publication = publication,
                    population = EvidenceVariableId("population"),
                    outcome = EvidenceVariableId("outcome"),
                )
            },
            "Schedule" to {
                AppointmentSchedule(
                    id = AppointmentScheduleId("sample"),
                    actors = immutableListOf(patient),
                )
            },
            "SearchParameter" to {
                SearchParameter(
                    id = SearchParameterId("sample"),
                    publication = publication,
                    description = "Example",
                    code = code,
                    bases = immutableListOf(Code("Patient")),
                    type = SearchType.NUMBER,
                )
            },
            "ServiceRequest" to {
                ServiceRequest(
                    id = ServiceRequestId("sample"),
                    patientId = PatientId("patientId"),
                    code = concept,
                    status = RequestStatus.DRAFT,
                    intent = RequestIntent.PROPOSAL,
                )
            },
            "Slot" to {
                Slot(
                    id = SlotId("sample"),
                    scheduleId = AppointmentScheduleId("scheduleId"),
                    window = window,
                    status = SlotStatus.FREE,
                )
            },
            "Specimen" to {
                Specimen(
                    id = SpecimenId("sample"),
                    patientId = PatientId("patientId"),
                    type = concept,
                )
            },
            "SpecimenDefinition" to {
                SpecimenDefinition(
                    id = SpecimenDefinitionId("sample"),
                    type = concept,
                )
            },
            "StructureDefinition" to {
                StructureDefinition(
                    id = StructureDefinitionId("sample"),
                    publication = publication,
                    kind = StructureKind.PRIMITIVE_TYPE,
                    abstractType = true,
                    type = code,
                )
            },
            "StructureMap" to {
                StructureMap(
                    id = StructureMapId("sample"),
                    publication = publication,
                    groups = immutableListOf(MappingGroup(code, canonical, canonical, immutableListOf(code))),
                )
            },
            "Subscription" to {
                Subscription(
                    id = SubscriptionId("sample"),
                    status = SubscriptionStatus.REQUESTED,
                    reason = "Example",
                    criteria = "Example",
                    channel = SubscriptionChannel.WEBSOCKET,
                )
            },
            "Substance" to {
                Substance(
                    id = SubstanceId("sample"),
                    code = concept,
                )
            },
            "SubstanceNucleicAcid" to {
                SubstanceNucleicAcid(
                    id = SubstanceNucleicAcidId("sample"),
                    sequenceType = concept,
                    subunitCount = 1,
                )
            },
            "SubstancePolymer" to {
                SubstancePolymer(
                    id = SubstancePolymerId("sample"),
                    classification = concept,
                    monomers = immutableListOf(concept),
                )
            },
            "SubstanceProtein" to {
                SubstanceProtein(
                    id = SubstanceProteinId("sample"),
                    type = concept,
                    chains = 1,
                )
            },
            "SubstanceReferenceInformation" to {
                SubstanceReferenceInformation(
                    id = SubstanceReferenceInformationId("sample"),
                    classification = concept,
                )
            },
            "SubstanceSourceMaterial" to {
                SubstanceSourceMaterial(
                    id = SubstanceSourceMaterialId("sample"),
                    type = concept,
                    organism = concept,
                )
            },
            "SubstanceSpecification" to {
                SubstanceSpecification(
                    id = SubstanceSpecificationId("sample"),
                    name = "Example",
                )
            },
            "SupplyDelivery" to {
                SupplyDelivery(
                    id = SupplyDeliveryId("sample"),
                    item = SupplyItem.Kind(concept),
                    quantity = amount,
                )
            },
            "SupplyRequest" to {
                SupplyRequest(
                    id = SupplyRequestId("sample"),
                    item = SupplyItem.Kind(concept),
                    quantity = amount,
                )
            },
            "Task" to {
                Task(
                    id = TaskId("sample"),
                    intent = TaskIntent.ORDER,
                    status = TaskStatus.DRAFT,
                    code = concept,
                )
            },
            "TerminologyCapabilities" to {
                TerminologyCapabilities(
                    id = TerminologyCapabilitiesId("sample"),
                    publication = publication,
                    date = time,
                    kind = CapabilityKind.INSTANCE,
                )
            },
            "TestReport" to {
                TestReport(
                    id = TestReportId("sample"),
                    status = TestReportStatus.COMPLETED,
                    script = TestScriptId("script"),
                    result = TestResult.PASS,
                )
            },
            "TestScript" to {
                TestScript(
                    id = TestScriptId("sample"),
                    publication = publication,
                    cases = immutableListOf(TestCase(code, immutableListOf(code))),
                )
            },
            "ValueSet" to {
                ValueSet(
                    id = ValueSetId("sample"),
                    publication = publication,
                    includes = immutableListOf(CodeSelection(system)),
                )
            },
            "VerificationResult" to {
                VerificationResult(
                    id = VerificationResultId("sample"),
                    targets = immutableListOf(patient),
                    status = VerificationStatus.ATTESTED,
                )
            },
            "VisionPrescription" to {
                VisionPrescription(
                    id = VisionPrescriptionId("sample"),
                    patientId = PatientId("patientId"),
                    status = FinancialStatus.ACTIVE,
                    created = time,
                    written = time,
                    prescriber = CareProvider.Individual(PractitionerId("staff")),
                    lenses = immutableListOf(LensSpecification(concept, Eye.LEFT)),
                )
            },
        )
}
