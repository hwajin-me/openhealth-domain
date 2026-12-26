package us.myong.openhealth.domain.model

import java.math.BigDecimal
import java.util.Currency

public enum class FinancialStatus { ACTIVE, CANCELLED, DRAFT, ENTERED_IN_ERROR }

public enum class ClaimUse { CLAIM, PREAUTHORIZATION, PREDETERMINATION }

public enum class ProcessingOutcome { QUEUED, COMPLETE, ERROR, PARTIAL }

public enum class EligibilityPurpose { AUTH_REQUIREMENTS, BENEFITS, DISCOVERY, VALIDATION }

public data class Money(
    public val amount: BigDecimal,
    public val currency: Currency,
) {
    public operator fun plus(other: Money): Money {
        require(currency == other.currency)
        return copy(amount = amount + other.amount)
    }
}

public data class ClaimInsurance(
    public val sequence: Int,
    public val focal: Boolean,
    public val coverage: CoverageId,
    public val authorization: Identifier? = null,
) {
    init {
        require(sequence > 0)
    }
}

internal fun List<ClaimInsurance>.hasPrimaryCoverage(): Boolean =
    count { it.focal } == 1 && distinctBy { it.sequence }.size == size

public data class ClaimLine(
    public val sequence: Int,
    public val service: CodeableConcept,
    public val serviced: ClinicalTiming? = null,
    public val encounter: EncounterId? = null,
    public val quantity: Quantity? = null,
    public val unitPrice: Money? = null,
    public val net: Money? = null,
) {
    init {
        require(sequence > 0)
        quantity?.requirePositiveAmount()
        require(unitPrice == null || net == null || unitPrice.currency == net.currency)
    }
}

public data class Adjudication(
    public val category: CodeableConcept,
    public val amount: Money,
    public val reason: CodeableConcept? = null,
    public val itemSequence: Int? = null,
) {
    init {
        require(itemSequence == null || itemSequence > 0)
    }
}
