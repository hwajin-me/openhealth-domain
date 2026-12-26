package us.myong.openhealth.domain.model

import java.time.Instant
import java.time.LocalDate

public typealias MemberConditionId = Id<MemberCondition>

public enum class TrackingStatus(
    public val code: String,
) {
    SUSPECTED("suspected"),
    CLINICALLY_ESTIMATED("clinically_estimated"),
    DIAGNOSED("diagnosed"),
    IMPROVING("improving"),
    IN_REMISSION("in_remission"),
    CURED("cured"),
    CHRONIC_MANAGED("chronic_managed"),
    INACTIVE("inactive"),
}

public enum class TrackingSeverity { CRITICAL, CHRONIC, MODERATE, MINOR, SYMPTOM }

public enum class RelationshipType {
    COMORBID,
    CAUSAL,
    COMPLICATION,
    DIFFERENTIAL,
    AGGRAVATING,
    RECURRENCE,
    PROGRESSION,
}

public enum class ConditionLinkType {
    IMAGING_STUDY,
    LAB_RESULT,
    MEDICATION,
    VISIT_DOCUMENT,
    CLINICAL_NOTE,
    HEALTH_NOTE,
    ORGANIZATION,
    ENCOUNTER,
    FHIR_CONDITION,
    CHECKUP_SCHEDULE,
}

public data class ConditionLink(
    public val type: ConditionLinkType,
    public val target: Identifier,
    public val date: LocalDate? = null,
    public val note: String? = null,
)

public data class ConditionRelationship(
    public val related: MemberConditionId,
    public val type: RelationshipType,
    public val note: String? = null,
)

public data class SymptomLog(
    public val recordedAt: Instant,
    public val severity: Int? = null,
    public val description: String? = null,
    public val symptoms: ImmutableList<CodeableConcept> = immutableListOf(),
    public val notes: String? = null,
    public val entries: ImmutableList<SymptomEntry> = immutableListOf(),
    public val checkInId: DailyCheckInId? = null,
) {
    public val severityLevel: SymptomSeverity? get() = severity?.let(SymptomSeverity::from)

    init {
        require(severity == null || severity in 1..10)
        require(description == null || description.isNotBlank())
        require(notes == null || notes.isNotBlank())
        require(entries.isEmpty() || entries.map { it.symptom } == symptoms)
        require(checkInId == null || entries.isNotEmpty())
        require(severity != null || description != null || symptoms.isNotEmpty() || notes != null)
    }
}

public data class TreatingFacility(
    public val name: String,
    public val organization: OrganizationId? = null,
    public val ykiho: Identifier? = null,
    public val physicianName: String? = null,
    public val doctor: DoctorAssignment? = null,
) {
    init {
        require(name.isNotBlank())
        require(physicianName == null || physicianName.isNotBlank())
        require(doctor == null || organization == doctor.facilityId)
    }
}

public data class FollowUp(
    public val nextVisit: LocalDate,
    public val notes: String? = null,
) {
    public fun isOverdue(on: LocalDate): Boolean = nextVisit < on
}

public data class DiseaseMilestones(
    public val onset: LocalDate? = null,
    public val firstVisit: LocalDate? = null,
    public val estimated: LocalDate? = null,
    public val diagnosed: LocalDate? = null,
    public val improvement: LocalDate? = null,
    public val remission: LocalDate? = null,
    public val cured: LocalDate? = null,
    public val followUpUntil: LocalDate? = null,
) {
    init {
        val outcomes = listOfNotNull(improvement, remission, cured)
        require(onset == null || outcomes.none { it < onset })
        require(outcomes.zipWithNext().all { (first, second) -> first <= second })
    }
}

/** Member tracking and clinical verification have separate lifecycles in legacy OpenHealth. */
public class MemberCondition(
    id: MemberConditionId = MemberConditionId(),
    public val patientId: PatientId,
    public val memberId: MemberId,
    public val conditionId: ConditionId? = null,
    public val primaryDiagnosis: Coding? = null,
    public val secondaryDiagnoses: ImmutableList<Coding> = immutableListOf(),
    public val status: TrackingStatus = TrackingStatus.SUSPECTED,
    public val severity: TrackingSeverity = TrackingSeverity.MINOR,
    public val milestones: DiseaseMilestones = DiseaseMilestones(),
    public val diagnosisFacility: TreatingFacility? = null,
    public val treatmentFacility: TreatingFacility? = null,
    public val treatmentPeriod: ClinicalPeriod? = null,
    public val treatmentPlan: String? = null,
    public val parent: MemberConditionId? = null,
    public val recurrenceCount: Int = 0,
    public val links: ImmutableList<ConditionLink> = immutableListOf(),
    followUp: FollowUp? = null,
) : AggregateRoot<MemberCondition>(id) {
    public val diagnosis: KcdDiagnosis? get() = primaryDiagnosis?.knownTerm as? KcdDiagnosis

    init {
        require(parent != id && recurrenceCount >= 0)
        require(links.distinctBy { it.type to it.target }.size == links.size)
    }

    public var followUp: FollowUp? = followUp
        private set

    public var relationships: ImmutableList<ConditionRelationship> = immutableListOf()
        private set

    public var symptomLogs: ImmutableList<SymptomLog> = immutableListOf()
        private set

    public fun scheduleFollowUp(visit: FollowUp) {
        followUp = visit
    }

    public fun recordSymptoms(entry: SymptomLog) {
        require(entry.checkInId == null) { "Use the member-checked path for a check-in" }
        symptomLogs = ImmutableList(symptomLogs + entry)
    }

    /** Take a snapshot only after the owner explicitly associates the check-in with this condition. */
    public fun recordSymptoms(
        profile: PersonalProfile,
        checkIn: DailyCheckIn,
        at: java.time.OffsetDateTime,
    ) {
        profile.requireOwner(PersonalSubject(memberId, patientId))
        require(checkIn.memberId == memberId && checkIn.date == at.toLocalDate())
        require(symptomLogs.none { it.checkInId == checkIn.id })
        val entries = checkIn.entry.symptoms
        val log =
            SymptomLog(
                at.toInstant(),
                symptoms = ImmutableList(entries.map { it.symptom }),
                entries = entries,
                checkInId = checkIn.id,
            )
        symptomLogs = ImmutableList(symptomLogs + log)
    }

    public fun relate(
        other: MemberCondition,
        type: RelationshipType,
        note: String? = null,
    ) {
        require(id != other.id && other.patientId == patientId && other.memberId == memberId)
        require(relationships.none { it.related == other.id })
        relationships = ImmutableList(relationships + ConditionRelationship(other.id, type, note))
    }
}
