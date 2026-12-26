package us.myong.openhealth.domain.model

import java.time.LocalDate

/** Historical attribution retains the exact role and workplace, even when the clinician later moves. */
@ConsistentCopyVisibility
public data class DoctorAssignment internal constructor(
    public val practitionerId: PractitionerId,
    public val roleId: PractitionerRoleId,
    public val facilityId: OrganizationId,
    public val departmentId: OrganizationId?,
    public val on: LocalDate,
)
