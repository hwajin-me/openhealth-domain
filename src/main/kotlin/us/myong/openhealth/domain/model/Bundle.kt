package us.myong.openhealth.domain.model

import java.time.Instant

public typealias BundleId = Id<Bundle>

public enum class BundleType {
    DOCUMENT,
    MESSAGE,
    TRANSACTION,
    TRANSACTION_RESPONSE,
    BATCH,
    BATCH_RESPONSE,
    HISTORY,
    SEARCHSET,
    COLLECTION,
}

public data class BundleEntry(
    public val resource: RecordLink<*>,
    public val fullUrl: Namespace? = null,
    public val version: String? = null,
) {
    init {
        require(version == null || version.isNotBlank())
        require(fullUrl == null || "/_history/" !in fullUrl.value) { "Use a version-independent entry URL" }
    }
}

public class Bundle(
    id: BundleId = BundleId(),
    public val type: BundleType,
    public val entries: ImmutableList<BundleEntry> = immutableListOf(),
    public val identifier: Identifier? = null,
    public val timestamp: Instant? = null,
    public val total: Int? = null,
) : AggregateRoot<Bundle>(id) {
    init {
        require(total == null || (total >= 0 && type in setOf(BundleType.HISTORY, BundleType.SEARCHSET)))
    }

    init {
        val first = entries.firstOrNull()?.resource?.type
        if (type == BundleType.DOCUMENT) {
            require(identifier?.system != null && timestamp != null && first == Composition::class)
        }
        if (type == BundleType.MESSAGE) require(first == MessageHeader::class)
        if (type != BundleType.HISTORY) {
            val keys = entries.filter { it.fullUrl != null }.map { it.fullUrl to it.version }
            require(keys.distinct().size == keys.size)
        }
    }
}
