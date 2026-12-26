package us.myong.openhealth.domain.model

public typealias ObservationDefinitionId = Id<ObservationDefinition>

public enum class ObservationDataType(
    wire: String,
) : BoundCode {
    QUANTITY("Quantity"),
    CODEABLE_CONCEPT("CodeableConcept"),
    STRING("string"),
    BOOLEAN("boolean"),
    INTEGER("integer"),
    RANGE("Range"),
    RATIO("Ratio"),
    SAMPLED_DATA("SampledData"),
    TIME("time"),
    DATE_TIME("dateTime"),
    PERIOD("Period"),
    ;

    override val code: Code = Code(wire)
}

public class ObservationDefinition(
    id: ObservationDefinitionId = ObservationDefinitionId(),
    public val code: CodeableConcept,
    public val categories: ImmutableList<CodeableConcept> = immutableListOf(),
    public val preferredUnit: MeasurementUnit? = null,
    public val method: CodeableConcept? = null,
    public val referenceRanges: ImmutableList<ReferenceRange> = immutableListOf(),
    public val validValues: ValueSetId? = null,
    public val multipleResultsAllowed: Boolean? = null,
    public val permittedDataTypes: ImmutableList<ObservationDataType> = immutableListOf(),
) : AggregateRoot<ObservationDefinition>(id) {
    init {
        require(permittedDataTypes.distinct().size == permittedDataTypes.size)
    }

    /** Missing results carry no value[x]. A definition with no declared types leaves this check open. */
    public fun permits(result: ObservationResult?): Boolean {
        if (permittedDataTypes.isEmpty()) return true
        val type =
            when (result) {
                null, is ObservationResult.Absent -> return true
                is ObservationResult.Measured -> ObservationDataType.QUANTITY
                is ObservationResult.Coded -> ObservationDataType.CODEABLE_CONCEPT
                is ObservationResult.Text -> ObservationDataType.STRING
                is ObservationResult.Flag -> ObservationDataType.BOOLEAN
                is ObservationResult.Count -> ObservationDataType.INTEGER
                is ObservationResult.Range -> ObservationDataType.RANGE
                is ObservationResult.Proportion -> ObservationDataType.RATIO
                is ObservationResult.Sampled -> ObservationDataType.SAMPLED_DATA
                is ObservationResult.TimeOfDay -> ObservationDataType.TIME
                is ObservationResult.Timed ->
                    when (result.time) {
                        is ClinicalTime -> ObservationDataType.DATE_TIME
                        is ClinicalPeriod -> ObservationDataType.PERIOD
                    }
            }
        return type in permittedDataTypes
    }
}
