package us.myong.openhealth.domain.model

/** A defensive snapshot with structural equality, including when used in a value object's copy(). */
public class ImmutableList<out T>(
    elements: Iterable<T>,
) : AbstractList<T>() {
    private val snapshot = elements.toList()

    override val size: Int get() = snapshot.size

    override fun get(index: Int): T = snapshot[index]
}

public fun <T> immutableListOf(vararg values: T): ImmutableList<T> = ImmutableList(values.asIterable())
