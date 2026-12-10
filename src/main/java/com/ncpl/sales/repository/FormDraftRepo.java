package com.ncpl.sales.repository;

import java.util.Date;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.ncpl.sales.model.FormDraft;

public interface FormDraftRepo extends JpaRepository<FormDraft, Long> {

	List<FormDraft> findByOwnerAndTypeOrderByUpdatedDesc(String owner, String type);

	List<FormDraft> findByOwnerOrderByUpdatedDesc(String owner);

	FormDraft findByIdAndOwnerAndType(Long id, String owner, String type);

	/** Returns 1 only for the one caller that gets to submit this draft. A claim older than {@code stale} is ignored. */
	@Transactional
	@Modifying(clearAutomatically = true)
	@Query("update FormDraft d set d.claimedAt = :now where d.id = :id and d.owner = :owner and d.type = :type "
			+ "and d.deletedAt is null and (d.claimedAt is null or d.claimedAt < :stale)")
	int claim(@Param("id") Long id, @Param("owner") String owner, @Param("type") String type,
			@Param("now") Date now, @Param("stale") Date stale);

	/** Claim before creating the document; a claim left by a crashed save expires after 10 minutes. */
	default boolean claimForSubmit(Long id, String owner, String type) {
		Date now = new Date();
		return claim(id, owner, type, now, new Date(now.getTime() - 600_000)) == 1;
	}

	@Transactional
	@Modifying(clearAutomatically = true)
	@Query("update FormDraft d set d.claimedAt = null where d.id = :id")
	int release(@Param("id") Long id);
}
