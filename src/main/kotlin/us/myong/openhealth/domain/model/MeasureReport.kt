package us.myong.openhealth.domain.model

public typealias MeasureReportId = Id<MeasureReport>

public enum class MeasureReportStatus { COMPLETE, PENDING, ERROR }

public enum class MeasureReportType { INDIVIDUAL, SUBJECT_LIST, SUMMARY, DATA_COLLECTION }

public data class PopulationCount(
    public val code: CodeableConcept,
    public val count: Int,
) {
    init {
        require(count >= 0)
    }
}

public class MeasureReport(
    id: MeasureReportId = MeasureReportId(),
    public val status: MeasureReportStatus,
    public val type: MeasureReportType,
    public val measure: Canonical,
    public val period: ClinicalPeriod,
    public val subject: RecordLink<*>? = null,
    public val date: ClinicalTime? = null,
    public val reporter: CareProvider? = null,
    public val populations: ImmutableList<PopulationCount> = immutableListOf(),
    public val score: Quantity? = null,
    public val evaluated: ImmutableList<RecordLink<*>> = immutableListOf(),
    public val improvement: ImprovementNotation? = null,
) : AggregateRoot<MeasureReport>(id) {
    init {
        require(type != MeasureReportType.INDIVIDUAL || subject != null)
    }
}
