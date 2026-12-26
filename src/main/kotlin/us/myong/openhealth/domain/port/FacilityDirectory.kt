package us.myong.openhealth.domain.port

import us.myong.openhealth.domain.model.HealthcareService
import us.myong.openhealth.domain.model.Identifier
import us.myong.openhealth.domain.model.Location
import us.myong.openhealth.domain.model.LocationId
import us.myong.openhealth.domain.model.Organization
import us.myong.openhealth.domain.model.OrganizationAffiliation
import us.myong.openhealth.domain.model.OrganizationId

public interface OrganizationRepository : AggregateRepository<Organization> {
    public fun byYkiho(identifier: Identifier): List<Versioned<Organization>>

    public fun children(parent: OrganizationId): List<Versioned<Organization>>
}

public interface OrganizationAffiliationRepository : AggregateRepository<OrganizationAffiliation> {
    public fun forOrganization(id: OrganizationId): List<Versioned<OrganizationAffiliation>>
}

public interface LocationRepository : AggregateRepository<Location> {
    public fun forOrganization(id: OrganizationId): List<Versioned<Location>>
}

public interface HealthcareServiceRepository : AggregateRepository<HealthcareService> {
    public fun atLocation(id: LocationId): List<Versioned<HealthcareService>>
}
