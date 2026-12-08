package no.nav.dokarkivpleie.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

import static jakarta.persistence.GenerationType.SEQUENCE;

@Entity
@Table(name = "T_FIL_DETALJER")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(onlyExplicitlyIncluded = true)
public class FilDetaljer {

	private static final String FIL_DETALJER_SEQUENCE = "fil_detaljer_seq";
	private static final String DATABASE_FIL_DETALJER_SEQUENCE = "t_fil_detaljer_seq";

	@Id
	@GeneratedValue(strategy = SEQUENCE, generator = FIL_DETALJER_SEQUENCE)
	@SequenceGenerator(name = FIL_DETALJER_SEQUENCE, sequenceName = DATABASE_FIL_DETALJER_SEQUENCE, allocationSize = 1)
	@Column(name = "fil_detaljer_id", nullable = false)
	private Long fildetaljerId;

	@Column(name = "dokument_info_id")
	private Long dokumentInfoId;

	@Column(name = "fil_uuid", nullable = false, length = 36)
	@ToString.Include
	private String filUuid;

	@Column(name = "k_fil_t", nullable = false, length = 20)
	private String filtype;

	@Column(name = "k_variant_format", nullable = false, length = 20)
	private String variantFormat;

	@Column(name = "sha256_sjekksum")
	private byte[] sha256Sjekksum;

	@Column(name = "opprettet_kilde_navn", nullable = false, updatable = false, length = 40)
	private String opprettetKildeNavn;

	@Column(name = "endret_kilde_navn", length = 40)
	private String endretKildeNavn;

	@Column(name = "opprettet_av", updatable = false, nullable = false, length = 40)
	private String createdBy;

	@Column(name = "endret_av", length = 40)
	private String updatedBy;

	@Column(name = "dato_opprettet", updatable = false, nullable = false)
	private LocalDateTime createdDate;

	@UpdateTimestamp
	@Column(name = "dato_endret")
	private LocalDateTime updatedDate;

	@Version
	@Column(name = "versjon", nullable = false)
	private Long version;

	public void arkiver(byte[] sha256, String endretKildeNavn) {
		this.sha256Sjekksum = sha256;
		this.endretKildeNavn = endretKildeNavn;
		this.updatedBy = endretKildeNavn;
	}
}
