package us.myong.openhealth.domain.model

import java.math.BigDecimal
import java.time.LocalDate

public typealias ConditionMedicationId = Id<ConditionMedication>

public class ConditionMedication(
    id: ConditionMedicationId = ConditionMedicationId(),
    public val patientId: PatientId,
    public val condition: MemberConditionId,
    public val name: String,
    public val source: RecordSource,
    public val medicationId: MedicationId? = null,
    public val code: Coding? = null,
    public val dosage: String? = null,
    public val frequency: String? = null,
    public val route: String? = null,
    public val start: LocalDate? = null,
    public val end: LocalDate? = null,
    public val active: Boolean = true,
    public val prescribedBy: String? = null,
    public val reason: String? = null,
    public val notes: String? = null,
    public val confidence: BigDecimal? = null,
    public val prescriber: DoctorAssignment? = null,
) : AggregateRoot<ConditionMedication>(id) {
    init {
        require(name.isNotBlank())
        require(start == null || end == null || start <= end)
        require(confidence == null || confidence in BigDecimal.ZERO..BigDecimal.ONE)
        require(listOfNotNull(dosage, frequency, route, prescribedBy, reason, notes).none(String::isBlank))
    }

    public fun isActiveOn(date: LocalDate): Boolean =
        active && (start == null || date >= start) && (end == null || date <= end)
}
