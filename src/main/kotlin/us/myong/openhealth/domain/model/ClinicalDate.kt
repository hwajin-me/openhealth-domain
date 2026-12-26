package us.myong.openhealth.domain.model

import java.time.DateTimeException
import java.time.LocalDate

public data class ClinicalDate(
    public val year: Int,
    public val month: Int? = null,
    public val day: Int? = null,
) {
    init {
        require(year in 1..9999) { "Year must be between 1 and 9999" }
        require(day == null || month != null) { "Day requires a month" }
        try {
            LocalDate.of(year, month ?: 1, day ?: 1)
        } catch (exception: DateTimeException) {
            throw IllegalArgumentException("Invalid clinical date", exception)
        }
    }

    public val earliest: LocalDate
        get() = LocalDate.of(year, month ?: 1, day ?: 1)

    public val latest: LocalDate
        get() {
            val start = LocalDate.of(year, month ?: 12, day ?: 1)
            return if (day != null) start else start.withDayOfMonth(start.lengthOfMonth())
        }
}
