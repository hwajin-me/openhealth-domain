package us.myong.openhealth.domain.model

public typealias BinaryId = Id<Binary>

public class Binary(
    id: BinaryId = BinaryId(),
    public val contentType: Code,
    public val storage: Identifier,
    public val securityContext: RecordLink<*>? = null,
    public val sizeBytes: Long? = null,
) : AggregateRoot<Binary>(id) {
    init {
        require(contentType.isMediaType())
        require(sizeBytes == null || sizeBytes >= 0)
    }
}
