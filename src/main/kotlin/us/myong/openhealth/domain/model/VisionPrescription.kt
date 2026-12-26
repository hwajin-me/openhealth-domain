package us.myong.openhealth.domain.model

import java.math.BigDecimal

public typealias VisionPrescriptionId = Id<VisionPrescription>

public enum class Eye { RIGHT, LEFT }

public data class LensSpecification(
    public val product: CodeableConcept,
    public val eye: Eye,
    public val sphere: BigDecimal? = null,
    public val cylinder: BigDecimal? = null,
    public val axis: Int? = null,
    public val addition: BigDecimal? = null,
) {
    init {
        require(axis == null || axis in 0..180)
    }
}

public class VisionPrescription(
    id: VisionPrescriptionId = VisionPrescriptionId(),
    public val patientId: PatientId,
    public val status: FinancialStatus,
    public val created: ClinicalTime,
    public val written: ClinicalTime,
    public val prescriber: CareProvider,
    public val lenses: ImmutableList<LensSpecification>,
    public val encounterId: EncounterId? = null,
) : AggregateRoot<VisionPrescription>(id) {
    init {
        require(lenses.isNotEmpty())
    }
}
