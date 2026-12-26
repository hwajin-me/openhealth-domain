package us.myong.openhealth.domain.model

public typealias CarePlanId = Id<CarePlan>

public enum class CarePlanIntent { PROPOSAL, PLAN, ORDER, OPTION }

public sealed interface PlannedActivity {
    public data class Service(
        public val requestId: ServiceRequestId,
    ) : PlannedActivity

    public data class Medication(
        public val requestId: MedicationRequestId,
    ) : PlannedActivity

    public data class Instruction(
        public val code: CodeableConcept,
        public val schedule: Schedule? = null,
        public val performer: CareProvider? = null,
        public val doNotPerform: Boolean? = null,
    ) : PlannedActivity
}

public class CarePlan(
    id: CarePlanId = CarePlanId(),
    public val patientId: PatientId,
    status: RequestStatus,
    public val intent: CarePlanIntent,
    public val title: String? = null,
    public val description: String? = null,
    public val period: ClinicalPeriod? = null,
    public val author: InformationSource? = null,
    public val encounterId: EncounterId? = null,
    public val addresses: ImmutableList<ConditionId> = immutableListOf(),
    goalIds: ImmutableList<GoalId> = immutableListOf(),
    activities: ImmutableList<PlannedActivity> = immutableListOf(),
) : AggregateRoot<CarePlan>(id) {
    init {
        require(title == null || title.isNotBlank())
        require(description == null || description.isNotBlank())
        require(goalIds.distinct().size == goalIds.size)
    }

    public var status: RequestStatus = status
        private set

    public var goalIds: ImmutableList<GoalId> = goalIds
        private set

    public var activities: ImmutableList<PlannedActivity> = activities
        private set

    public fun include(goal: Goal) {
        checkEditable()
        require(goal.patientId == patientId) { "Goal belongs to another patient" }
        if (goal.id !in goalIds) goalIds = ImmutableList(goalIds + goal.id)
    }

    public fun schedule(activity: PlannedActivity) {
        checkEditable()
        activities = ImmutableList(activities + activity)
    }

    public fun complete() {
        check(status == RequestStatus.ACTIVE)
        status = RequestStatus.COMPLETED
    }

    private fun checkEditable() {
        check(status == RequestStatus.DRAFT || status == RequestStatus.ACTIVE || status == RequestStatus.ON_HOLD)
    }
}
