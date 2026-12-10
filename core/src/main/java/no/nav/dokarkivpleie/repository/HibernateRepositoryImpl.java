package no.nav.dokarkivpleie.repository;

import jakarta.persistence.EntityManager;

import java.util.ArrayList;
import java.util.List;

/// Kopiert og modifisiert fra HibernateRepositoryImpl.java i [hypersistence-utils-hibernate-71](https://github.com/vladmihalcea/hypersistence-utils)
///
/// @param <T> JPA entiteten.
public class HibernateRepositoryImpl<T> implements HibernateRepository<T> {

	private final EntityManager entityManager;

	public HibernateRepositoryImpl(EntityManager entityManager) {
		this.entityManager = entityManager;
	}

	@Override
	public <S extends T> S persist(S entity) {
		entityManager.persist(entity);
		return entity;
	}

	@Override
	public <S extends T> S persistAndFlush(S entity) {
		persist(entity);
		entityManager.flush();
		return entity;
	}

	@Override
	public <S extends T> List<S> persistAll(Iterable<S> entities) {
		List<S> result = new ArrayList<>();
		for(S entity : entities) {
			result.add(persist(entity));
		}
		return result;
	}

}