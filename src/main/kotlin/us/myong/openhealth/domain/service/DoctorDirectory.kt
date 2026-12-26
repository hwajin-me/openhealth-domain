package us.myong.openhealth.domain.service

import us.myong.openhealth.domain.model.ClinicalPeriod
import us.myong.openhealth.domain.model.CodeableConcept
import us.myong.openhealth.domain.model.Coding
import us.myong.openhealth.domain.model.DoctorAssignment
import us.myong.openhealth.domain.model.Organization
import us.myong.openhealth.domain.model.OrganizationType
import us.myong.openhealth.domain.model.Practitioner
import us.myong.openhealth.domain.model.PractitionerRole
import us.myong.openhealth.domain.model.immutableListOf
import us.myong.openhealth.domain.model.includes
import us.myong.openhealth.domain.model.overlaps
import java.time.LocalDate
import java.time.OffsetDateTime

/** A directory assignment identifies where a doctor is recorded as working. It does not grant access. */
public object DoctorDirectory {
    public fun assignment(
        practitioner: Practitioner,
        role: PractitionerRole,
        facility: Organization,
        on: LocalDate,
        department: Organization? = null,
        qualification: Coding? = null,
    ): DoctorAssignment = resolve(practitioner, role, facility, on, department, qualification) { it.includes(on) }

    internal fun forVisit(
        practitioner: Practitioner,
        role: PractitionerRole,
        facility: Organization,
        start: OffsetDateTime,
        last: OffsetDateTime,
        department: Organization?,
        qualification: Coding?,
    ): DoctorAssignment =
        resolve(practitioner, role, facility, start.toLocalDate(), department, qualification) {
            it.includes(start) && it.includes(last)
        }

    private fun resolve(
        practitioner: Practitioner,
        role: PractitionerRole,
        facility: Organization,
        on: LocalDate,
        department: Organization?,
        qualification: Coding?,
        covers: (ClinicalPeriod) -> Boolean,
    ): DoctorAssignment {
        require(facility.active != false && !facility.hasType(OrganizationType.DEPARTMENT))
        require(facility.facility != null || facility.hasType(OrganizationType.HEALTHCARE_PROVIDER))
        if (department != null) {
            require(department.active != false && department.parent == facility.id)
            require(department.hasType(OrganizationType.DEPARTMENT))
        }
        require(role.organizationId == (department?.id ?: facility.id))
        require(role.isDoctor && role.practitionerId == practitioner.id)
        require(role.active != false && practitioner.active != false)
        role.period?.let { require(covers(it)) }
        if (qualification != null) {
            requireNotNull(qualification.system)
            val required = CodeableConcept(immutableListOf(qualification))
            require(
                practitioner.qualifications.any {
                    it.code.overlaps(required) &&
                        (it.validDuring == null || covers(it.validDuring))
                },
            )
        }
        return DoctorAssignment(practitioner.id, role.id, facility.id, department?.id, on)
    }
}
