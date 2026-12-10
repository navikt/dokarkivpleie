package no.nav.dokarkivpleie.arkiverdokumentfiler;

import lombok.extern.slf4j.Slf4j;
import no.nav.dokarkivpleie.bucket.DokarkivmellomlagerConsumer;
import no.nav.dokarkivpleie.bucket.DokarkivmellomlagerTechnicalException;
import no.nav.dokarkivpleie.domain.DokumentFil;
import no.nav.dokarkivpleie.domain.DokumentFilOpplasting;
import no.nav.dokarkivpleie.domain.FilDetaljer;
import no.nav.dokarkivpleie.repository.DokumentFilOpplastingRepository;
import no.nav.dokarkivpleie.repository.DokumentFilRepository;
import no.nav.dokarkivpleie.repository.FilDetaljerRepository;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import java.util.zip.CheckedInputStream;

import static no.nav.dokarkivpleie.arkiverdokumentfiler.ArkiverDokumentFilResultat.ALLEREDE_ARKIVERT;
import static no.nav.dokarkivpleie.arkiverdokumentfiler.ArkiverDokumentFilResultat.ARKIVERT;
import static no.nav.dokarkivpleie.arkiverdokumentfiler.ArkiverDokumentFilResultat.IKKE_TATT;
import static no.nav.dokarkivpleie.arkiverdokumentfiler.Digest.crc32c;
import static no.nav.dokarkivpleie.arkiverdokumentfiler.Digest.getSha256Instance;
import static no.nav.dokarkivpleie.arkiverdokumentfiler.Digest.hex;
import static no.nav.dokarkivpleie.domain.DokumentFilOpplastingTilstand.ARKIVERES;

@Slf4j
@Component
public class DokumentFilArkiverer {

	public static final String KILDE = "teamdokumenthandtering:dokarkivpleie";

	private final DokumentFilOpplastingRepository dokumentFilOpplastingRepository;
	private final FilDetaljerRepository filDetaljerRepository;
	private final DokumentFilRepository dokumentFilRepository;
	private final DokarkivmellomlagerConsumer dokarkivmellomlagerConsumer;

	DokumentFilArkiverer(DokumentFilOpplastingRepository dokumentFilOpplastingRepository,
						 DokumentFilRepository dokumentFilRepository,
						 DokarkivmellomlagerConsumer dokarkivmellomlagerConsumer,
						 FilDetaljerRepository filDetaljerRepository) {
		this.dokumentFilOpplastingRepository = dokumentFilOpplastingRepository;
		this.dokumentFilRepository = dokumentFilRepository;
		this.dokarkivmellomlagerConsumer = dokarkivmellomlagerConsumer;
		this.filDetaljerRepository = filDetaljerRepository;
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW, timeoutString = "${dokarkivpleie.arkiverdokumentfiler.transaksjon-timeout}")
	public ArkiverDokumentFilResultat arkiver(UUID dokumentFilId) {
		Optional<DokumentFilOpplasting> laastOpplasting = dokumentFilOpplastingRepository.findAndLockByDokumentFilIdAndTilstand(dokumentFilId, ARKIVERES);
		if (laastOpplasting.isEmpty()) {
			return IKKE_TATT;
		}

		DokumentFilOpplasting opplasting = laastOpplasting.get();
		if (dokumentFilRepository.existsByFilUuid(dokumentFilId)) {
			opplasting.arkivert(KILDE);
			log.info("dokumentFilId={} finnes allerede som dokumentFil. Setter tilstand={}", dokumentFilId, opplasting.getTilstand());
			return ALLEREDE_ARKIVERT;
		}

		if (!filDetaljerRepository.existsByFilUuid(dokumentFilId.toString())) {
			throw new DokumentFilIntegritetException("dokumentFilId=%s finnes ikke i FilDetaljer".formatted(dokumentFilId));
		}

		if (opplasting.getAntallBytes() == null) {
			throw new DokumentFilIntegritetException("antallBytes mangler for dokumentFilId=%s".formatted(dokumentFilId));
		}

		MessageDigest sha256 = getSha256Instance();
		try (CheckedInputStream crc32cStream = dokarkivmellomlagerConsumer.hentDokument(dokumentFilId, opplasting.getCrc32cSjekksum());
			 DigestInputStream stream = new DigestInputStream(crc32cStream, sha256)) {

			DokumentFil dokumentFil = opprettNyDokumentFil(opplasting, stream);
			byte[] sha256Digest = sha256.digest();
			oppdaterFilDetaljer(dokumentFilId, opplasting, sha256Digest);

			validerSjekksum("CRC32C", dokumentFilId, opplasting.getCrc32cSjekksum(), crc32c(crc32cStream));

			opplasting.arkivert(sha256Digest, KILDE);
			log.info("Arkiverte dokumentFilId={} som dokumentFil med id={}", dokumentFilId, dokumentFil.getDokumentFilId());
			return ARKIVERT;
		} catch (IOException e) {
			throw new DokarkivmellomlagerTechnicalException("Lesing av dokumentFilId=%s fra dokarkivmellomlager feilet".formatted(dokumentFilId), e);
		}
	}

	private DokumentFil opprettNyDokumentFil(DokumentFilOpplasting opplasting, DigestInputStream stream) {
		DokumentFil dokumentFil = lagDokumentFil(opplasting, stream);
		dokumentFilRepository.persistAndFlush(dokumentFil);
		return dokumentFil;
	}

	private void oppdaterFilDetaljer(UUID dokumentFilId, DokumentFilOpplasting opplasting, byte[] sha256) {
		if (opplasting.getSha256Sjekksum() == null) {
			FilDetaljer filDetaljer = filDetaljerRepository.findByFilUuid(dokumentFilId.toString());
			filDetaljer.arkiver(sha256, KILDE);
		}
	}

	private static DokumentFil lagDokumentFil(DokumentFilOpplasting opplasting, DigestInputStream stream) {
		return DokumentFil.builder()
				.filUuid(opplasting.getDokumentFilId())
				.fil(Hibernate.getLobHelper().createBlob(stream, opplasting.getAntallBytes()))
				.opprettetKildeNavn(KILDE)
				.opprettetAv(KILDE)
				.build();
	}

	private static void validerSjekksum(String algoritme, UUID dokumentFilId, byte[] forventet, byte[] faktisk) {
		if (!Arrays.equals(forventet, faktisk)) {
			throw new DokumentFilIntegritetException("%s for dokumentFilId=%s matcher ikke. forventet=%s, faktisk=%s"
					.formatted(algoritme, dokumentFilId, hex(forventet), hex(faktisk)));
		}
	}
}
