package com.rainbow.api.service;

import com.rainbow.api.dto.PaymentPreferenceRequestDTO;
import com.rainbow.api.dto.PaymentPreferenceResponseDTO;

public interface IPaymentService {
    PaymentPreferenceResponseDTO createPreference(PaymentPreferenceRequestDTO request);
    void activatePurchase(String itemType, Long itemId, Long studentId);
}
