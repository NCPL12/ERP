package com.ncpl.sales.service;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.ncpl.sales.model.UserAudit;
import com.ncpl.sales.repository.UserAuditRepo;
import com.ncpl.sales.security.User;

@Service
public class UserAuditService {

	@Autowired
	private UserAuditRepo auditRepo;

	/** The audited fields of a user. The password is deliberately left out. */
	public static Map<String, String> snapshot(User user) {
		Map<String, String> values = new LinkedHashMap<>();
		values.put("Username", user.getUsername());
		values.put("Name", user.getName());
		values.put("Email", user.getEmailId());
		values.put("Mobile", user.getNumber());
		values.put("Role", user.getRole());
		values.put("Status", user.isEnabled() ? "ACTIVE" : "INACTIVE");
		return values;
	}

	/** "Role: SALES -> ADMIN; Status: ACTIVE -> INACTIVE", or "" when nothing changed. */
	public static String changes(Map<String, String> before, User after) {
		List<String> changed = new ArrayList<>();
		snapshot(after).forEach((field, value) -> {
			String old = Objects.toString(before.get(field), "");
			String now = Objects.toString(value, "");
			if (!old.equals(now)) {
				changed.add(field + ": " + old + " -> " + now);
			}
		});
		return String.join("; ", changed);
	}

	public void log(User target, String action, String description) {
		try {
			UserAudit audit = new UserAudit();
			audit.setUserId(target.getId());
			audit.setUsername(target.getUsername());
			audit.setAction(action);
			audit.setDescription(description);
			audit.setActionPerformed(new Timestamp(System.currentTimeMillis()));
			Authentication auth = SecurityContextHolder.getContext().getAuthentication();
			audit.setPerformedBy(auth != null ? auth.getName() : "SYSTEM");
			ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
			if (attrs != null) {
				audit.setIpAddress(attrs.getRequest().getRemoteAddr());
			}
			auditRepo.save(audit);
		} catch (Exception e) {
			// a failed audit write must not fail the user change itself
			System.err.println("Error logging user audit: " + e.getMessage());
			e.printStackTrace();
		}
	}

	public List<UserAudit> history() {
		return auditRepo.findTop1000ByOrderByIdDesc();
	}
}
