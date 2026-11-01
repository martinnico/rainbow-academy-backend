package com.rainbow.api.service;

import com.rainbow.api.dto.EbookPurchaseRequestDTO;
import com.rainbow.api.dto.PaymentPreferenceRequestDTO;
import com.rainbow.api.dto.PaymentPreferenceResponseDTO;
import com.rainbow.api.dto.SubscriptionRequestDTO;
import com.rainbow.api.entity.Course;
import com.rainbow.api.entity.Ebook;
import com.rainbow.api.entity.Subscription;
import com.rainbow.api.entity.SubscriptionStatus;
import com.rainbow.api.entity.UserSec;
import com.rainbow.api.exception.ResourceNotFoundException;
import com.rainbow.api.repository.ICourseRepository;
import com.rainbow.api.repository.IEbookPurchaseRepository;
import com.rainbow.api.repository.IEbookRepository;
import com.rainbow.api.repository.ISubscriptionRepository;
import com.rainbow.api.repository.IUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class MercadoPagoPaymentService implements IPaymentService {

    private final IUserRepository userRepository;
    private final ICourseRepository courseRepository;
    private final IEbookRepository ebookRepository;
    private final ISubscriptionRepository subscriptionRepository;
    private final IEbookPurchaseRepository ebookPurchaseRepository;
    private final ISubscriptionService subscriptionService;
    private final IEbookPurchaseService ebookPurchaseService;
    private final String accessToken;
    private final String frontendUrl;
    private final RestClient restClient;

    public MercadoPagoPaymentService(
            IUserRepository userRepository,
            ICourseRepository courseRepository,
            IEbookRepository ebookRepository,
            ISubscriptionRepository subscriptionRepository,
            IEbookPurchaseRepository ebookPurchaseRepository,
            ISubscriptionService subscriptionService,
            IEbookPurchaseService ebookPurchaseService,
            @Value("${app.mercadopago.access-token:${MP_ACCESS_TOKEN:}}") String accessToken,
            @Value("${app.frontend.url:http://localhost:3000}") String frontendUrl
    ) {
        this.userRepository = userRepository;
        this.courseRepository = courseRepository;
        this.ebookRepository = ebookRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.ebookPurchaseRepository = ebookPurchaseRepository;
        this.subscriptionService = subscriptionService;
        this.ebookPurchaseService = ebookPurchaseService;
        this.accessToken = accessToken;
        this.frontendUrl = frontendUrl;
        this.restClient = RestClient.builder().baseUrl("https://api.mercadopago.com").build();
    }

    @Override
    @Transactional
    public PaymentPreferenceResponseDTO createPreference(PaymentPreferenceRequestDTO request) {
        UserSec student = userRepository.findById(request.studentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id: " + request.studentId()));

        String normalizedType = normalizeItemType(request.itemType());
        if ("COURSE".equals(normalizedType)) {
            Course course = courseRepository.findById(request.itemId())
                    .orElseThrow(() -> new ResourceNotFoundException("Course not found with id: " + request.itemId()));
            String externalReference = buildExternalReference(normalizedType, request.itemId(), request.studentId());
            if (StringUtils.hasText(accessToken)) {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("items", List.of(Map.of(
                        "title", course.getTitle(),
                        "quantity", 1,
                        "currency_id", "ARS",
                        "unit_price", course.getMonthlyPrice()
                )));
                payload.put("payer", Map.of(
                        "name", student.getFullName() != null ? student.getFullName() : student.getUsername(),
                        "email", student.getUsername(),
                        "identification", Map.of("type", "DNI", "number", safeDni(student))
                ));
                payload.put("back_urls", Map.of(
                        "success", frontendUrl,
                        "failure", frontendUrl,
                        "pending", frontendUrl
                ));
                payload.put("auto_return", "approved");
                payload.put("external_reference", externalReference);

                Map<String, Object> response = restClient.post()
                        .uri("/checkout/preferences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + accessToken)
                        .body(payload)
                        .retrieve()
                        .body(Map.class);

                String preferenceId = response != null && response.get("id") != null ? response.get("id").toString() : "";
                String initPoint = response != null && response.get("init_point") != null ? response.get("init_point").toString() : "";
                return new PaymentPreferenceResponseDTO(preferenceId, initPoint, false, "Preferencia de pago creada en Mercado Pago");
            }

            activatePurchase(normalizedType, request.itemId(), request.studentId());
            return new PaymentPreferenceResponseDTO(
                    "local-course-demo",
                    frontendUrl + "/dashboard?payment=success",
                    true,
                    "Pago simulado localmente. La suscripción quedó activada."
            );
        }

        if ("EBOOK".equals(normalizedType)) {
            Ebook ebook = ebookRepository.findById(request.itemId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ebook not found with id: " + request.itemId()));
            String externalReference = buildExternalReference(normalizedType, request.itemId(), request.studentId());
            if (StringUtils.hasText(accessToken)) {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("items", List.of(Map.of(
                        "title", ebook.getTitle(),
                        "quantity", 1,
                        "currency_id", "ARS",
                        "unit_price", ebook.getPrice()
                )));
                payload.put("payer", Map.of(
                        "name", student.getFullName() != null ? student.getFullName() : student.getUsername(),
                        "email", student.getUsername(),
                        "identification", Map.of("type", "DNI", "number", safeDni(student))
                ));
                payload.put("back_urls", Map.of(
                        "success", frontendUrl,
                        "failure", frontendUrl,
                        "pending", frontendUrl
                ));
                payload.put("auto_return", "approved");
                payload.put("external_reference", externalReference);

                Map<String, Object> response = restClient.post()
                        .uri("/checkout/preferences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + accessToken)
                        .body(payload)
                        .retrieve()
                        .body(Map.class);

                String preferenceId = response != null && response.get("id") != null ? response.get("id").toString() : "";
                String initPoint = response != null && response.get("init_point") != null ? response.get("init_point").toString() : "";
                return new PaymentPreferenceResponseDTO(preferenceId, initPoint, false, "Preferencia de pago creada en Mercado Pago");
            }

            activatePurchase(normalizedType, request.itemId(), request.studentId());
            return new PaymentPreferenceResponseDTO(
                    "local-ebook-demo",
                    frontendUrl + "/ebooks/" + request.itemId() + "?payment=success",
                    true,
                    "Pago simulado localmente. El ebook quedó activado."
            );
        }

        throw new IllegalArgumentException("Tipo de item inválido. Debe ser COURSE o EBOOK");
    }

    @Override
    @Transactional
    public void activatePurchase(String itemType, Long itemId, Long studentId) {
        String normalizedType = normalizeItemType(itemType);
        if ("COURSE".equals(normalizedType)) {
            Course course = courseRepository.findById(itemId)
                    .orElseThrow(() -> new ResourceNotFoundException("Course not found with id: " + itemId));
            boolean hasActiveSubscription = subscriptionRepository.findByStudentId(studentId).stream()
                    .anyMatch(subscription -> subscription.getCourse().getId().equals(itemId)
                            && subscription.getStatus() == SubscriptionStatus.ACTIVE
                            && !subscription.getEndDate().isBefore(LocalDate.now()));
            if (hasActiveSubscription) {
                return;
            }

            subscriptionService.create(new SubscriptionRequestDTO(
                    studentId,
                    itemId,
                    SubscriptionStatus.ACTIVE,
                    LocalDate.now(),
                    LocalDate.now().plusDays(30),
                    course.getMonthlyPrice()
            ));
            return;
        }

        if ("EBOOK".equals(normalizedType)) {
            if (ebookPurchaseRepository.existsByStudentIdAndEbookId(studentId, itemId)) {
                return;
            }

            Ebook ebook = ebookRepository.findById(itemId)
                    .orElseThrow(() -> new ResourceNotFoundException("Ebook not found with id: " + itemId));
            ebookPurchaseService.create(new EbookPurchaseRequestDTO(
                    studentId,
                    itemId,
                    LocalDateTime.now(),
                    ebook.getPrice()
            ));
            return;
        }

        throw new IllegalArgumentException("Tipo de item inválido. Debe ser COURSE o EBOOK");
    }

    private String buildExternalReference(String itemType, Long itemId, Long studentId) {
        return itemType + "_" + itemId + "_STUDENT_" + studentId;
    }

    private String normalizeItemType(String itemType) {
        if (itemType == null) {
            throw new IllegalArgumentException("El tipo de item es obligatorio");
        }
        String normalized = itemType.trim().toUpperCase();
        if (!"COURSE".equals(normalized) && !"EBOOK".equals(normalized)) {
            throw new IllegalArgumentException("Tipo de item inválido. Debe ser COURSE o EBOOK");
        }
        return normalized;
    }

    private String safeDni(UserSec student) {
        return student.getDni() != null && !student.getDni().isBlank() ? student.getDni() : "00000000";
    }
}
