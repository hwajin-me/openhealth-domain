package us.myong.openhealth.domain.model

import java.math.BigDecimal

/** The selected VOI window is display metadata. Pixel values and image files stay in the imaging adapter. */
public data class DicomWindow(
    public val center: BigDecimal,
    public val width: BigDecimal,
    public val label: String? = null,
) {
    init {
        require(width.signum() > 0)
        require(label == null || label.isNotBlank())
    }
}

/** A report may cite several images of the same finding. Frame numbers use the source SOP instance. */
public data class RadiologyFinding(
    public val finding: CodeableConcept,
    public val frames: ImmutableList<ImagingFrame>,
    public val site: CodeableConcept? = null,
    public val side: BodyLaterality? = null,
    public val size: Quantity? = null,
    public val annotation: ImageAnnotation? = null,
    public val window: DicomWindow? = null,
) {
    init {
        require(frames.isNotEmpty() && frames.distinct().size == frames.size)
        require(annotation == null || frames.size == 1)
        if (size != null) {
            size.requirePositiveAmount()
            val unit = requireNotNull(size.unit)
            require(
                ClinicalUnit.from(unit) in
                    setOf(
                        ClinicalUnit.MILLIMETRE,
                        ClinicalUnit.CENTIMETRE,
                        ClinicalUnit.SQUARE_MILLIMETRE,
                        ClinicalUnit.SQUARE_CENTIMETRE,
                        ClinicalUnit.CUBIC_MILLIMETRE,
                        ClinicalUnit.CUBIC_CENTIMETRE,
                        ClinicalUnit.MILLILITRE,
                    ),
            )
        }
    }
}
