package com.ncpl.sales.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.ncpl.sales.model.UserAudit;

@Repository
public interface UserAuditRepo extends JpaRepository<UserAudit, Long> {

	// shortcut: newest 1000 only, add server-side paging when older rows must be browsable
	List<UserAudit> findTop1000ByOrderByIdDesc();
}
