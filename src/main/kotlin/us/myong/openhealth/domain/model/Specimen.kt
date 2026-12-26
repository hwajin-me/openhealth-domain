package us.myong.openhealth.domain.model

import java.time.OffsetDateTime

public typealias SpecimenId = Id<Specimen>

public enum class SpecimenStatus { AVAILABLE, UNAVAILABLE, UNSATISFACTORY, ENTERED_IN_ERROR }

public data class SpecimenCollection(
    public val collected: ClinicalTiming,
    public val collector: CareProvider? = null,
    public val bodySite: CodeableConcept? = null,
    public val method: CodeableConcept? = null,
    public val quantity: Quantity? = null,
) {
    init {
        quantity?.requirePositiveAmount()
    }
}

public class Specimen(
    id: SpecimenId = SpecimenId(),
    public val patientId: PatientId,
    public val type: CodeableConcept,
    public val status: SpecimenStatus? = null,
    public val accessionIdentifier: Identifier? = null,
    public val collection: SpecimenCollection? = null,
    public val receivedAt: OffsetDateTime? = null,
    public val parents: ImmutableList<SpecimenId> = immutableListOf(),
    public val requests: ImmutableList<ServiceRequestId> = immutableListOf(),
    public val conditions: ImmutableList<CodeableConcept> = immutableListOf(),
) : AggregateRoot<Specimen>(id) {
    init {
        require(id !in parents)
        val collected =
            when (val time = collection?.collected) {
                is ClinicalPeriod -> time.end ?: time.start
                is ClinicalTime -> time
                null -> null
            }
        require(receivedAt == null || collected == null || !ClinicalTime.At(receivedAt).precedes(collected))
    }
}
