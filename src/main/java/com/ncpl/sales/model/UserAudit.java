package com.ncpl.sales.model;

import java.sql.Timestamp;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

@Entity
@Table(name = "tbl_user_audit")
public class UserAudit {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	// no FK to users: history must survive the user being deleted
	@Column(name = "user_id")
	private Long userId;

	private String username;
	private String action;

	@Column(name = "performed_by")
	private String performedBy;

	@Column(name = "action_performed")
	private Timestamp actionPerformed;

	@Column(columnDefinition = "TEXT")
	private String description;

	@Column(name = "ip_address")
	private String ipAddress;

	public Long getId() {
		return id;
	}

	public Long getUserId() {
		return userId;
	}

	public void setUserId(Long userId) {
		this.userId = userId;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getAction() {
		return action;
	}

	public void setAction(String action) {
		this.action = action;
	}

	public String getPerformedBy() {
		return performedBy;
	}

	public void setPerformedBy(String performedBy) {
		this.performedBy = performedBy;
	}

	public Timestamp getActionPerformed() {
		return actionPerformed;
	}

	public void setActionPerformed(Timestamp actionPerformed) {
		this.actionPerformed = actionPerformed;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public String getIpAddress() {
		return ipAddress;
	}

	public void setIpAddress(String ipAddress) {
		this.ipAddress = ipAddress;
	}
}
