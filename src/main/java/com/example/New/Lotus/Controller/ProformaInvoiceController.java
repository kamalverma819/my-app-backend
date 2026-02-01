package com.example.New.Lotus.Controller;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.io.*;
import java.time.format.DateTimeFormatter;
import com.example.New.Lotus.Model.Item;
import com.example.New.Lotus.Model.SalesItem;
import com.example.New.Lotus.Repository.ItemRepository;
import com.example.New.Lotus.Repository.ProformaInvoiceRepository;
import com.example.New.Lotus.entity.ProformaInvoice;

import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.java.Log;


@Log
@RestController
@RequestMapping("/api/proforma-invoices")
public class ProformaInvoiceController {

    @Autowired
    private ProformaInvoiceRepository proformaInvoiceRepo;
    
    @Autowired
    private ItemRepository itemRepo;

    @PostMapping
    public ResponseEntity<?> createProformaInvoice(@RequestBody ProformaInvoice invoice) {
        for (SalesItem saleItem : invoice.getItems()) {
            String itemId = saleItem.getItemId();
            int quantitySold = saleItem.getQuantity();

            Optional<Item> optionalItem = itemRepo.findById(itemId);
            if (optionalItem.isEmpty()) {
                return ResponseEntity.badRequest().body("Item not found with ID: " + itemId);
            }

            Item item = optionalItem.get();
            if (quantitySold > item.getStock()) {
                return ResponseEntity.badRequest().body("Not enough stock for item: " + item.getName());
            }
        }

        // Calculate GST based on state code
        String customerStateCode = invoice.getGstin() != null && invoice.getGstin().length() >= 2
            ? invoice.getGstin().substring(0, 2)
            : "";
        String companyStateCode = "23"; // Madhya Pradesh

        double cgst = 0, sgst = 0, igst = 0, subtotal = 0;

        for (SalesItem item : invoice.getItems()) {
            double itemTotal = item.getQuantity() * item.getPrice() * (1 - item.getDiscount() / 100);
            double gstAmount = itemTotal * item.getGstRate() / 100;

            item.setTotal(itemTotal);
            item.setGstAmount(gstAmount);

            subtotal += itemTotal;

            if (customerStateCode.equals(companyStateCode)) {
                cgst += gstAmount / 2;
                sgst += gstAmount / 2;
            } else {
                igst += gstAmount;
            }
        }

        invoice.setSubtotal(subtotal);
        invoice.setCgst(cgst);
        invoice.setSgst(sgst);
        invoice.setIgst(igst);
        invoice.setTotal(subtotal + cgst + sgst + igst + invoice.getFreight());

        ProformaInvoice savedInvoice = proformaInvoiceRepo.save(invoice);

        for (SalesItem saleItem : invoice.getItems()) {
            String itemId = saleItem.getItemId();
            int quantitySold = saleItem.getQuantity();

            Item item = itemRepo.findById(itemId).get();
            item.setStock(item.getStock() - quantitySold);
            itemRepo.save(item);
        }

        return ResponseEntity.ok(savedInvoice);
    }

    @GetMapping
    public ResponseEntity<List<ProformaInvoice>> getAllProformaInvoices() {
        return ResponseEntity.ok(proformaInvoiceRepo.findAll());
    }   
    
    @PutMapping("/{id}")
    public ResponseEntity<?> updateProformaInvoice(@PathVariable String id, @RequestBody ProformaInvoice updatedInvoice) {
        Optional<ProformaInvoice> existingOpt = proformaInvoiceRepo.findById(id);
        if (existingOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        ProformaInvoice existingInvoice = existingOpt.get();

        // Step 1: Restore stock from original sale
        for (SalesItem oldItem : existingInvoice.getItems()) {
            Optional<Item> itemOpt = itemRepo.findById(oldItem.getItemId());
            itemOpt.ifPresent(item -> {
                item.setStock(item.getStock() + oldItem.getQuantity()); // restore stock
                itemRepo.save(item);
            });
        }

        // Step 2: Check new stock availability
        for (SalesItem newItem : updatedInvoice.getItems()) {
            Optional<Item> itemOpt = itemRepo.findById(newItem.getItemId());
            if (itemOpt.isEmpty()) {
                return ResponseEntity.badRequest().body("Item not found: " + newItem.getItemId());
            }
            Item item = itemOpt.get();
            if (newItem.getQuantity() > item.getStock()) {
                return ResponseEntity.badRequest().body("Not enough stock for item: " + item.getName());
            }
        }

        // Step 3: Calculate GST and totals
        String customerStateCode = updatedInvoice.getGstin() != null && updatedInvoice.getGstin().length() >= 2
            ? updatedInvoice.getGstin().substring(0, 2)
            : "";
        String companyStateCode = "23"; // MP

        double subtotal = 0, cgst = 0, sgst = 0, igst = 0;

        for (SalesItem item : updatedInvoice.getItems()) {
            double itemTotal = item.getQuantity() * item.getPrice() * (1 - item.getDiscount() / 100);
            double gstAmount = itemTotal * item.getGstRate() / 100;

            item.setTotal(itemTotal);
            item.setGstAmount(gstAmount);

            subtotal += itemTotal;

            if (companyStateCode.equals(customerStateCode)) {
                cgst += gstAmount / 2;
                sgst += gstAmount / 2;
            } else {
                igst += gstAmount;
            }
        }

        updatedInvoice.setId(id); // Ensure ID is preserved
        updatedInvoice.setSubtotal(subtotal);
        updatedInvoice.setCgst(cgst);
        updatedInvoice.setSgst(sgst);
        updatedInvoice.setIgst(igst);
        updatedInvoice.setTotal(subtotal + cgst + sgst + igst + updatedInvoice.getFreight());

        // Step 4: Save invoice
        ProformaInvoice saved = proformaInvoiceRepo.save(updatedInvoice);

        // Step 5: Deduct stock as per new sale
        for (SalesItem item : updatedInvoice.getItems()) {
            Item dbItem = itemRepo.findById(item.getItemId()).get();
            dbItem.setStock(dbItem.getStock() - item.getQuantity());
            itemRepo.save(dbItem);
        }

        // Step 6: Enrich items with originalQuantity and currentStock (for frontend)
        List<SalesItem> enrichedItems = updatedInvoice.getItems().stream().map(i -> {
            itemRepo.findById(i.getItemId()).ifPresent(dbItem -> {
                i.setOriginalQuantity(i.getQuantity()); // For edit tracking
                i.setCurrentStock(dbItem.getStock());   // Stock after update
            });
            return i;
        }).collect(Collectors.toList());

        saved.setItems(enrichedItems);

        return ResponseEntity.ok(saved);
    }

    
    @PutMapping("/{id}/status")
    public ResponseEntity<?> updateStatus(@PathVariable String id, @RequestBody Map<String, String> payload) {
        String newStatus = payload.get("status");
        Optional<ProformaInvoice> optional = proformaInvoiceRepo.findById(id);
        if (optional.isPresent()) {
            ProformaInvoice invoice = optional.get();
            invoice.setStatus(newStatus);
            proformaInvoiceRepo.save(invoice);
            return ResponseEntity.ok("Status updated");
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Proforma invoice not found");
    }

    @GetMapping("/profit/{itemId}")
    public ResponseEntity<?> calculateProfit(@PathVariable String itemId) {
        List<ProformaInvoice> allInvoices = proformaInvoiceRepo.findAll();
        Optional<Item> optionalItem = itemRepo.findById(itemId);

        if (optionalItem.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Item not found");
        }

        Item item = optionalItem.get();
        double buyingPrice = item.getBuyingPrice();
        double commissionValue = item.getCommission();
        boolean isPercent = item.isCommissionPercent();

        int totalQty = 0;
        double totalProfit = 0;
        double totalSelling = 0;
        double totalCommission = 0;

        for (ProformaInvoice invoice : allInvoices) {
            for (SalesItem saleItem : invoice.getItems()) {
                if (!saleItem.getItemId().equals(itemId)) continue;

                int qty = saleItem.getQuantity();
                double sp = saleItem.getPrice();

                double commission = isPercent
                    ? (sp * qty * commissionValue / 100.0)  // percentage of total sale
                    : commissionValue; // one-time fixed commission

                totalQty += qty;
                totalSelling += sp * qty;
                totalCommission += commission;
                totalProfit += ((sp - buyingPrice) * qty) - commission;
            }
        }

        double averageSellingPrice = totalQty > 0 ? totalSelling / totalQty : 0;

        return ResponseEntity.ok(Map.of(
            "itemId", itemId,
            "itemName", item.getName(),
            "buyingPrice", buyingPrice,
            "totalQuantitySold", totalQty,
            "averageSellingPrice", averageSellingPrice,
            "totalCommission", totalCommission,
            "totalProfit", totalProfit
        ));
    }


    @GetMapping("/profit/all")
    public ResponseEntity<?> getAllItemProfits(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {

        List<Item> items = itemRepo.findAll();
        List<ProformaInvoice> allInvoices = proformaInvoiceRepo.findAll();

        LocalDate fromDate = (from != null) ? LocalDate.parse(from) : null;
        LocalDate toDate = (to != null) ? LocalDate.parse(to) : null;

        List<Map<String, Object>> result = new ArrayList<>();

        for (Item item : items) {
            String itemId = item.getId();
            double buyingPrice = item.getBuyingPrice();
            double commissionValue = item.getCommission();
            boolean isPercent = item.isCommissionPercent();

            int totalQty = 0;
            double totalSelling = 0;
            double totalCommission = 0;
            double totalProfit = 0;

            for (ProformaInvoice invoice : allInvoices) {
                LocalDate saleDate = invoice.getDate(); // assuming it's LocalDate
                if ((fromDate != null && saleDate.isBefore(fromDate)) ||
                    (toDate != null && saleDate.isAfter(toDate))) {
                    continue;
                }

                for (SalesItem saleItem : invoice.getItems()) {
                    if (!saleItem.getItemId().equals(itemId)) continue;

                    int qty = saleItem.getQuantity();
                    double sp = saleItem.getPrice();

                    double commission = isPercent
                        ? (sp * qty * commissionValue / 100.0)  // percent on total selling
                        : commissionValue; // fixed one-time commission per invoice

                    totalQty += qty;
                    totalSelling += sp * qty;
                    totalCommission += commission;
                    totalProfit += ((sp - buyingPrice) * qty) - commission;
                }
            }

            double avgSp = totalQty > 0 ? totalSelling / totalQty : 0;

            result.add(Map.of(
                    "itemId", itemId,
                    "itemName", item.getName(),
                    "buyingPrice", buyingPrice,
                    "quantitySold", totalQty,
                    "averageSellingPrice", avgSp,
                    "totalCommission", totalCommission,
                    "totalProfit", totalProfit
            ));
        }

        return ResponseEntity.ok(result);
    }
}
