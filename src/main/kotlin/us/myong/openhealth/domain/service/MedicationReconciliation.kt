package us.myong.openhealth.domain.service

import us.myong.openhealth.domain.model.ConditionMedication
import us.myong.openhealth.domain.model.ConditionMedicationId
import us.myong.openhealth.domain.model.MedicationChoice
import us.myong.openhealth.domain.model.MedicationStatement
import us.myong.openhealth.domain.model.MedicationStatementStatus
import us.myong.openhealth.domain.model.PatientId
import us.myong.openhealth.domain.model.includes
import java.time.LocalDate

public enum class ReconciliationFlag { POSSIBLE_DUPLICATE, MISSING_DOSAGE, REPORTED_NOT_TAKEN, MISSING_INDICATION }

/** Flags identify records to review. They never start or discontinue a therapy. */
public object MedicationReconciliation {
    public fun review(
        patientId: PatientId,
        entries: Collection<ConditionMedication>,
        statements: Collection<MedicationStatement>,
        on: LocalDate,
    ): Map<ConditionMedicationId, Set<ReconciliationFlag>> {
        require(entries.all { it.patientId == patientId } && statements.all { it.patientId == patientId })
        require(entries.distinctBy { it.id }.size == entries.size)
        require(statements.distinctBy { it.id }.size == statements.size)
        val active = entries.filter { it.isActiveOn(on) }
        val products = active.mapNotNull { it.medicationId }.groupingBy { it }.eachCount()
        val notTaken =
            statements
                .filter { it.status == MedicationStatementStatus.NOT_TAKEN && it.effective?.includes(on) != false }
                .mapNotNull { (it.medication as? MedicationChoice.Product)?.id }
                .toSet()
        return active.associate { entry ->
            entry.id to
                buildSet {
                    if (entry.dosage == null || entry.frequency == null) add(ReconciliationFlag.MISSING_DOSAGE)
                    if (entry.reason == null) add(ReconciliationFlag.MISSING_INDICATION)
                    val id = entry.medicationId
                    if (id != null && products.getValue(id) > 1) add(ReconciliationFlag.POSSIBLE_DUPLICATE)
                    if (id != null && id in notTaken) add(ReconciliationFlag.REPORTED_NOT_TAKEN)
                }
        }
    }
}
