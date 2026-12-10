package no.nav.dokarkivpleie.repository;

import no.nav.dokarkivpleie.domain.FilDetaljer;

public interface FilDetaljerRepository extends BaseJpaRepository<FilDetaljer, Long>, HibernateRepository<FilDetaljer> {
	boolean existsByFilUuid(String filUuid);

	FilDetaljer findByFilUuid(String filUuid);
}