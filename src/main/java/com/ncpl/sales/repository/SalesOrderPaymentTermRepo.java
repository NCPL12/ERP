package com.ncpl.sales.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ncpl.sales.model.SalesOrderPaymentTerm;

public interface SalesOrderPaymentTermRepo extends JpaRepository<SalesOrderPaymentTerm, Long> {
	Optional<SalesOrderPaymentTerm> findBySalesOrder_Id(String salesOrderId);
}
