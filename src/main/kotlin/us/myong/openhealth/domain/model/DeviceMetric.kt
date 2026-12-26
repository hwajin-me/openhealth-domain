package us.myong.openhealth.domain.model

public typealias DeviceMetricId = Id<DeviceMetric>

public enum class MetricOperationalStatus(
    wire: String,
) : BoundCode {
    ON("on"),
    OFF("off"),
    STANDBY("standby"),
    ENTERED_IN_ERROR("entered-in-error"),
    ;

    override val code: Code = Code(wire)
}

public enum class MetricColor(
    wire: String,
) : BoundCode {
    BLACK("black"),
    RED("red"),
    GREEN("green"),
    YELLOW("yellow"),
    BLUE("blue"),
    MAGENTA("magenta"),
    CYAN("cyan"),
    WHITE("white"),
    ;

    override val code: Code = Code(wire)
}

public enum class MetricCategory { MEASUREMENT, SETTING, CALCULATION, UNSPECIFIED }

public class DeviceMetric(
    id: DeviceMetricId = DeviceMetricId(),
    public val type: CodeableConcept,
    public val category: MetricCategory,
    public val unit: MeasurementUnit? = null,
    public val device: DeviceId? = null,
    public val source: DeviceId? = null,
    public val measurement: Schedule? = null,
    public val calibration: ClinicalTime? = null,
    public val color: MetricColor? = null,
    public val operationalStatus: MetricOperationalStatus? = null,
) : AggregateRoot<DeviceMetric>(id)
