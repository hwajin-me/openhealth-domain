package us.myong.openhealth.domain.port

import us.myong.openhealth.domain.model.ImmutableList

/** One-based page number. Storage adapters translate to their own indexing scheme. */
public data class PageRequest(
    public val number: Int,
    public val size: Int,
) {
    init {
        require(number > 0) { "Page numbers start at one" }
        require(size > 0) { "Page size must be positive" }
    }

    public val offset: Long get() = (number - 1).toLong() * size
}

/** A complete window of the filtered rows. A position beyond the end is retained with no items. */
public data class PageResult<out T>(
    public val request: PageRequest,
    public val items: ImmutableList<T>,
    public val totalItems: Long,
) {
    init {
        require(totalItems >= 0)
        val expected = (totalItems - request.offset).coerceIn(0L, request.size.toLong())
        require(items.size.toLong() == expected) { "Page content does not match the filtered count" }
    }

    public val totalPages: Long get() = if (totalItems == 0L) 0 else 1 + (totalItems - 1) / request.size
    public val hasNext: Boolean get() = request.number < totalPages
    public val hasPrevious: Boolean get() = request.number > 1 && totalItems > 0

    public fun <R> map(transform: (T) -> R): PageResult<R> =
        PageResult(request, ImmutableList(items.map(transform)), totalItems)
}

/** Compatibility for an already ordered snapshot. Persistent adapters should page at the data source. */
public fun <T> List<T>.page(request: PageRequest): PageResult<T> {
    val start = minOf(request.offset, size.toLong()).toInt()
    val end = start + minOf(request.size, size - start)
    return PageResult(request, ImmutableList(subList(start, end)), size.toLong())
}
