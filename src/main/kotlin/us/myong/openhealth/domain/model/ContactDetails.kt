package us.myong.openhealth.domain.model

public enum class NameUse { USUAL, OFFICIAL, TEMPORARY, NICKNAME, ANONYMOUS, OLD, MAIDEN }

public data class PersonName(
    public val text: String? = null,
    public val family: String? = null,
    public val given: ImmutableList<String> = immutableListOf(),
    public val prefixes: ImmutableList<String> = immutableListOf(),
    public val suffixes: ImmutableList<String> = immutableListOf(),
    public val use: NameUse? = null,
    public val period: ClinicalPeriod? = null,
) {
    init {
        require(text != null || family != null || given.isNotEmpty())
        require((listOfNotNull(text, family) + given + prefixes + suffixes).none(String::isBlank))
    }

    /** Prefer the supplied display form. Ordering is explicit when only components are available. */
    public fun display(order: NameOrder): String {
        text?.let { return it }
        val surname = listOfNotNull(family)
        val parts = if (order == NameOrder.FAMILY_FIRST) surname + given else given + surname
        return (prefixes + parts + suffixes).joinToString(" ")
    }
}

public enum class ContactSystem { PHONE, FAX, EMAIL, PAGER, URL, SMS, OTHER }

public enum class ContactUse { HOME, WORK, TEMPORARY, OLD, MOBILE }

public data class ContactPoint(
    public val system: ContactSystem,
    public val value: String,
    public val use: ContactUse? = null,
    public val rank: Int? = null,
    public val period: ClinicalPeriod? = null,
) {
    init {
        require(value.isNotBlank())
        require(rank == null || rank > 0)
    }
}

public enum class AddressUse { HOME, WORK, TEMPORARY, OLD, BILLING }

public enum class AddressType { POSTAL, PHYSICAL, BOTH }

public data class Address(
    public val lines: ImmutableList<String> = immutableListOf(),
    public val city: String? = null,
    public val district: String? = null,
    public val state: String? = null,
    public val postalCode: String? = null,
    public val country: String? = null,
    public val text: String? = null,
    public val use: AddressUse? = null,
    public val type: AddressType? = null,
    public val period: ClinicalPeriod? = null,
) {
    init {
        val parts = lines + listOfNotNull(city, district, state, postalCode, country, text)
        require(parts.isNotEmpty() && parts.none(String::isBlank))
    }
}
