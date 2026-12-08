package io.github.bgizdov.firestore.mapper.examples.docs;

import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.examples.entity.Invoice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class TypeExamples {

    public Invoice saveInvoice(final PersistenceService service) {
        // tag::save-invoice[]
        final Invoice invoice = new Invoice();
        invoice.setTotal(new BigDecimal("12.5"));
        invoice.setDueDate(LocalDate.of(2026, 12, 31));
        invoice.setPaidAt(LocalDateTime.of(2026, 12, 1, 9, 30));
        final Invoice created = service.create(invoice);
        // end::save-invoice[]
        return created;
    }

    public Invoice inexactTotal(final PersistenceService service) {
        // tag::inexact[]
        final Invoice invoice = new Invoice();
        invoice.setTotal(new BigDecimal("0.10000000000000000001"));
        return service.create(invoice); // throws EntityDeclarationException
        // end::inexact[]
    }
}
