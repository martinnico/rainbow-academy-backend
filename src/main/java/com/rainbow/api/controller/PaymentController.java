package com.rainbow.api.controller;

import com.rainbow.api.dto.PaymentPreferenceRequestDTO;
import com.rainbow.api.dto.PaymentPreferenceResponseDTO;
import com.rainbow.api.service.IPaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final IPaymentService paymentService;

    public PaymentController(IPaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/create-preference")
    @PreAuthorize("hasAnyRole('TEACHER', 'STUDENT')")
    public ResponseEntity<PaymentPreferenceResponseDTO> createPreference(@Valid @RequestBody PaymentPreferenceRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(paymentService.createPreference(request));
    }

    @PostMapping("/webhook")
    public ResponseEntity<String> webhook(@RequestBody(required = false) Map<String, Object> payload,
                                         @RequestParam(required = false) String external_reference) {
        String resolvedReference = external_reference;
        if (payload != null && resolvedReference == null) {
            Object reference = payload.get("external_reference");
            if (reference != null) {
                resolvedReference = reference.toString();
            }
        }

        if (resolvedReference != null && !resolvedReference.isBlank()) {
            parseAndActivatePurchase(resolvedReference);
        }

        return ResponseEntity.ok("OK");
    }

    private void parseAndActivatePurchase(String reference) {
        if (reference.contains("|ITEM|") && reference.contains("|STUDENT|")) {
            String[] studentSplit = reference.split("\\|STUDENT\\|");
            if (studentSplit.length != 2) {
                return;
            }
            String[] itemSplit = studentSplit[0].split("\\|ITEM\\|");
            if (itemSplit.length != 2) {
                return;
            }
            String itemType = itemSplit[0];
            Long itemId = "NULL".equalsIgnoreCase(itemSplit[1]) ? null : Long.parseLong(itemSplit[1]);
            Long studentId = Long.parseLong(studentSplit[1]);
            paymentService.activatePurchase(itemType, itemId, studentId);
            return;
        }

        String[] referenceParts = reference.split("_STUDENT_");
        if (referenceParts.length != 2) {
            return;
        }
        String itemReference = referenceParts[0];
        String[] itemParts = itemReference.split("_", 2);
        if (itemParts.length != 2) {
            return;
        }
        String itemType = itemParts[0];
        Long itemId = Long.parseLong(itemParts[1]);
        Long studentId = Long.parseLong(referenceParts[1]);
        paymentService.activatePurchase(itemType, itemId, studentId);
    }
}
