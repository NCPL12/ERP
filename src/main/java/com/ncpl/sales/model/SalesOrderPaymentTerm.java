package com.ncpl.sales.model;

import java.math.BigDecimal;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.OneToOne;
import javax.persistence.Table;

/** Payment terms of one sales order: seven stage percentages (total 100), payment period in days and PDC flag. */
@Entity
@Table(name = "tbl_so_payment_terms")
public class SalesOrderPaymentTerm extends TimeStampEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "sales_order_id", unique = true, nullable = false)
	private SalesOrder salesOrder;

	@Column(precision = 5, scale = 2) private BigDecimal advance;
	@Column(precision = 5, scale = 2) private BigDecimal tdsDrawing;
	@Column(precision = 5, scale = 2) private BigDecimal againstSupply;
	@Column(precision = 5, scale = 2) private BigDecimal againstInstallation;
	@Column(precision = 5, scale = 2) private BigDecimal againstTesting;
	@Column(precision = 5, scale = 2) private BigDecimal handover;
	@Column(precision = 5, scale = 2) private BigDecimal retention;
	private int paymentPeriodDays;
	private boolean pdc;

	public Long getId() { return id; }
	public SalesOrder getSalesOrder() { return salesOrder; }
	public void setSalesOrder(SalesOrder salesOrder) { this.salesOrder = salesOrder; }
	public BigDecimal getAdvance() { return advance; }
	public void setAdvance(BigDecimal advance) { this.advance = advance; }
	public BigDecimal getTdsDrawing() { return tdsDrawing; }
	public void setTdsDrawing(BigDecimal tdsDrawing) { this.tdsDrawing = tdsDrawing; }
	public BigDecimal getAgainstSupply() { return againstSupply; }
	public void setAgainstSupply(BigDecimal againstSupply) { this.againstSupply = againstSupply; }
	public BigDecimal getAgainstInstallation() { return againstInstallation; }
	public void setAgainstInstallation(BigDecimal againstInstallation) { this.againstInstallation = againstInstallation; }
	public BigDecimal getAgainstTesting() { return againstTesting; }
	public void setAgainstTesting(BigDecimal againstTesting) { this.againstTesting = againstTesting; }
	public BigDecimal getHandover() { return handover; }
	public void setHandover(BigDecimal handover) { this.handover = handover; }
	public BigDecimal getRetention() { return retention; }
	public void setRetention(BigDecimal retention) { this.retention = retention; }
	public int getPaymentPeriodDays() { return paymentPeriodDays; }
	public void setPaymentPeriodDays(int paymentPeriodDays) { this.paymentPeriodDays = paymentPeriodDays; }
	public boolean isPdc() { return pdc; }
	public void setPdc(boolean pdc) { this.pdc = pdc; }
}
