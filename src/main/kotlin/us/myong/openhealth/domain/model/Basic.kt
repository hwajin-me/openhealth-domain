package us.myong.openhealth.domain.model

public typealias BasicId = Id<Basic>

public class Basic(
    id: BasicId = BasicId(),
    public val code: CodeableConcept,
    public val subject: RecordLink<*>? = null,
    public val created: ClinicalDate? = null,
    public val author: RecordLink<*>? = null,
) : AggregateRoot<Basic>(id)
