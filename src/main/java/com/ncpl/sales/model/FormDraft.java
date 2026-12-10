package com.ncpl.sales.model;

import java.util.Date;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Lob;
import javax.persistence.PrePersist;
import javax.persistence.PreUpdate;
import javax.persistence.Table;
import javax.persistence.Version;

/**
 * An unfinished form saved as JSON. Deliberately has no relation to SalesOrder / SalesItem,
 * so a draft never shows up in lists, reports, stock or audit.
 */
@Entity
@Table(name = "tbl_draft")
public class FormDraft {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 10)
	private String type;

	@Column(nullable = false)
	private String owner;

	private String title;

	// id of the document being edited; for a new one the column reads e.g. "SO not created yet"
	private String refId;

	// set when the user deletes the draft; the row is kept so it can be restored
	private Date deletedAt;

	@Lob
	@Column(nullable = false, length = 16000000)
	private String payload;

	private Date updated;

	// set while the draft is being submitted, so a second submit cannot create a second order
	private Date claimedAt;

	@Version
	private Long version;

	private static final String NOT_CREATED = " not created yet";

	// so that a person reading the table can tell new drafts apart
	@PrePersist
	@PreUpdate
	void markNotCreated() {
		if (refId == null) {
			refId = type + NOT_CREATED;
		}
	}

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public String getType() { return type; }
	public void setType(String type) { this.type = type; }
	public String getOwner() { return owner; }
	public void setOwner(String owner) { this.owner = owner; }
	public String getTitle() { return title; }
	public void setTitle(String title) { this.title = title; }
	/** Null for a draft of a new document. */
	public String getRefId() { return refId == null || refId.endsWith(NOT_CREATED) ? null : refId; }
	public void setRefId(String refId) { this.refId = refId; }
	public Date getDeletedAt() { return deletedAt; }
	public void setDeletedAt(Date deletedAt) { this.deletedAt = deletedAt; }
	public String getPayload() { return payload; }
	public void setPayload(String payload) { this.payload = payload; }
	public Date getUpdated() { return updated; }
	public void setUpdated(Date updated) { this.updated = updated; }
	public Date getClaimedAt() { return claimedAt; }
	public void setClaimedAt(Date claimedAt) { this.claimedAt = claimedAt; }
	public Long getVersion() { return version; }
	public void setVersion(Long version) { this.version = version; }
}
