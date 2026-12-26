package us.myong.openhealth.domain.model

public typealias InvoiceId = Id<Invoice>

public enum class InvoiceStatus { DRAFT, ISSUED, BALANCED, CANCELLED, ENTERED_IN_ERROR }

public data class InvoiceLine(
    public val chargeId: ChargeItemId,
    public val net: Money,
    public val tax: Money? = null,
) {
    init {
        require(tax == null || tax.currency == net.currency)
    }

    public val gross: Money get() = tax?.let { net + it } ?: net
}

public class Invoice(
    id: InvoiceId = InvoiceId(),
    status: InvoiceStatus,
    public val patientId: PatientId,
    public val account: AccountId,
    public val lines: ImmutableList<InvoiceLine>,
    public val issuer: OrganizationId? = null,
    public val date: ClinicalTime? = null,
    public val paymentTerms: String? = null,
) : AggregateRoot<Invoice>(id) {
    init {
        require(lines.isNotEmpty())
        require(paymentTerms == null || paymentTerms.isNotBlank())
        require(lines.distinctBy { it.chargeId }.size == lines.size)
        require(lines.all { it.net.currency == lines.first().net.currency })
    }

    public var status: InvoiceStatus = status
        private set

    public val totalNet: Money get() = lines.map { it.net }.reduce(Money::plus)
    public val totalGross: Money get() = lines.map { it.gross }.reduce(Money::plus)

    public fun issue() {
        check(status == InvoiceStatus.DRAFT)
        status = InvoiceStatus.ISSUED
    }

    public fun settle(paid: Money) {
        check(status == InvoiceStatus.ISSUED)
        require(paid.currency == totalGross.currency && paid.amount.compareTo(totalGross.amount) == 0)
        status = InvoiceStatus.BALANCED
    }
}
