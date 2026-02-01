package com.example.New.Lotus.Repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import com.example.New.Lotus.entity.ProformaInvoice;

public interface ProformaInvoiceRepository extends MongoRepository<ProformaInvoice, String> {
	@Query("{ 'invoiceDate': { $gte: ?0, $lt: ?1 } }")
	List<ProformaInvoice> findInvoicesBetweenDates(LocalDate from, LocalDate toExclusive);
}
