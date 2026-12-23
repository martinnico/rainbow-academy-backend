package com.rainbow.api.service;

import com.rainbow.api.dto.EbookPurchaseRequestDTO;
import com.rainbow.api.dto.PaymentPreferenceRequestDTO;
import com.rainbow.api.dto.PaymentPreferenceResponseDTO;
import com.rainbow.api.dto.SubscriptionRequestDTO;
import com.rainbow.api.entity.Course;
import com.rainbow.api.entity.Ebook;
import com.rainbow.api.entity.SubscriptionPlanType;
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

    private static final BigDecimal MEMBERSHIP_MONTHLY_PRICE = new BigDecimal("35000.00");
    private static final BigDecimal MEMBERSHIP_ANNUAL_PRICE = new BigDecimal("350000.00");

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
        String title;
        BigDecimal amount;
        Long requestedItemId = request.itemId();
        Long resolvedItemId;

        if ("COURSE".equals(normalizedType)) {
            if (requestedItemId == null) {
                throw new IllegalArgumentException("itemId es obligatorio para COURSE");
            }
            Course course = courseRepository.findById(requestedItemId)
                    .orElseThrow(() -> new ResourceNotFoundException("Course not found with id: " + requestedItemId));
            title = course.getTitle();
            amount = course.getMonthlyPrice();
            resolvedItemId = requestedItemId;
        } else if ("EBOOK".equals(normalizedType)) {
            if (requestedItemId == null) {
                throw new IllegalArgumentException("itemId es obligatorio para EBOOK");
            }
            Ebook ebook = ebookRepository.findById(requestedItemId)
                    .orElseThrow(() -> new ResourceNotFoundException("Ebook not found with id: " + requestedItemId));
            title = ebook.getTitle();
            amount = ebook.getPrice();
            resolvedItemId = requestedItemId;
        } else if ("MEMBERSHIP_MONTHLY".equals(normalizedType)) {
            title = "Rainbow Academy Membership Monthly";
            amount = MEMBERSHIP_MONTHLY_PRICE;
            resolvedItemId = null;
        } else {
            title = "Rainbow Academy Membership Annual";
            amount = MEMBERSHIP_ANNUAL_PRICE;
            resolvedItemId = null;
        }

        String externalReference = buildExternalReference(normalizedType, resolvedItemId, request.studentId());
        if (StringUtils.hasText(accessToken)) {
            return createMercadoPagoPreference(student, title, amount, externalReference);
        }

        activatePurchase(normalizedType, resolvedItemId, request.studentId());
        return new PaymentPreferenceResponseDTO(
                "local-" + normalizedType.toLowerCase() + "-demo",
                buildLocalRedirect(normalizedType, request.itemId()),
                true,
                localMessage(normalizedType)
        );
    }

    @Override
    @Transactional
    public void activatePurchase(String itemType, Long itemId, Long studentId) {
        String normalizedType = normalizeItemType(itemType);
        if ("COURSE".equals(normalizedType)) {
            if (itemId == null) {
                throw new IllegalArgumentException("itemId es obligatorio para COURSE");
            }
            Course course = courseRepository.findById(itemId)
                    .orElseThrow(() -> new ResourceNotFoundException("Course not found with id: " + itemId));
            boolean hasActiveSubscription = subscriptionRepository.existsByStudentIdAndCourseIdAndStatusAndEndDateGreaterThanEqual(
                    studentId,
                    itemId,
                    SubscriptionStatus.ACTIVE,
                    LocalDate.now()
            );
            if (hasActiveSubscription) {
                return;
            }

            subscriptionService.create(new SubscriptionRequestDTO(
                    studentId,
                    itemId,
                    SubscriptionPlanType.SINGLE_COURSE,
                    SubscriptionStatus.ACTIVE,
                    LocalDate.now(),
                    LocalDate.now().plusDays(30),
                    course.getMonthlyPrice()
            ));
            return;
        }

        if ("EBOOK".equals(normalizedType)) {
            if (itemId == null) {
                throw new IllegalArgumentException("itemId es obligatorio para EBOOK");
            }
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

        activateMembership(normalizedType, studentId);
    }

    private String buildExternalReference(String itemType, Long itemId, Long studentId) {
        String resolvedItem = itemId != null ? itemId.toString() : "NULL";
        return itemType + "|ITEM|" + resolvedItem + "|STUDENT|" + studentId;
    }

    private String normalizeItemType(String itemType) {
        if (itemType == null) {
            throw new IllegalArgumentException("El tipo de item es obligatorio");
        }
        String normalized = itemType.trim().toUpperCase();
        if (!"COURSE".equals(normalized)
                && !"EBOOK".equals(normalized)
                && !"MEMBERSHIP_MONTHLY".equals(normalized)
                && !"MEMBERSHIP_ANNUAL".equals(normalized)) {
            throw new IllegalArgumentException("Tipo de item inválido. Debe ser COURSE, EBOOK, MEMBERSHIP_MONTHLY o MEMBERSHIP_ANNUAL");
        }
        return normalized;
    }

    private void activateMembership(String normalizedType, Long studentId) {
        SubscriptionPlanType planType = "MEMBERSHIP_MONTHLY".equals(normalizedType)
                ? SubscriptionPlanType.MEMBERSHIP_MONTHLY
                : SubscriptionPlanType.MEMBERSHIP_ANNUAL;
        BigDecimal price = "MEMBERSHIP_MONTHLY".equals(normalizedType) ? MEMBERSHIP_MONTHLY_PRICE : MEMBERSHIP_ANNUAL_PRICE;
        int days = "MEMBERSHIP_MONTHLY".equals(normalizedType) ? 30 : 365;

        boolean hasActivePlan = subscriptionRepository.existsByStudentIdAndStatusAndEndDateGreaterThanEqualAndPlanType(
                studentId,
                SubscriptionStatus.ACTIVE,
                LocalDate.now(),
                planType
        );
        if (hasActivePlan) {
            return;
        }

        subscriptionService.create(new SubscriptionRequestDTO(
                studentId,
                null,
                planType,
                SubscriptionStatus.ACTIVE,
                LocalDate.now(),
                LocalDate.now().plusDays(days),
                price
        ));
    }

    private PaymentPreferenceResponseDTO createMercadoPagoPreference(UserSec student, String title, BigDecimal unitPrice, String externalReference) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("items", List.of(Map.of(
                "title", title,
                "quantity", 1,
                "currency_id", "ARS",
                "unit_price", unitPrice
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

    private String buildLocalRedirect(String itemType, Long itemId) {
        if ("EBOOK".equals(itemType) && itemId != null) {
            return frontendUrl + "/ebooks/" + itemId + "?payment=success";
        }
        return frontendUrl + "/dashboard?payment=success";
    }

    private String localMessage(String itemType) {
        if ("COURSE".equals(itemType)) {
            return "Pago simulado localmente. La suscripción quedó activada.";
        }
        if ("EBOOK".equals(itemType)) {
            return "Pago simulado localmente. El ebook quedó activado.";
        }
        return "Pago simulado localmente. La membresía quedó activada.";
    }

    private String safeDni(UserSec student) {
        return student.getDni() != null && !student.getDni().isBlank() ? student.getDni() : "00000000";
    }
}
