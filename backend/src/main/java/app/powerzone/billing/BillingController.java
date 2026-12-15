package app.powerzone.billing;

import app.powerzone.billing.dto.CheckoutRequest;
import app.powerzone.billing.dto.CheckoutResponse;
import app.powerzone.billing.dto.MembershipResponse;
import app.powerzone.billing.dto.PageResponse;
import app.powerzone.billing.dto.PaymentMethodResponse;
import app.powerzone.billing.dto.PaymentResponse;
import app.powerzone.billing.dto.PlanResponse;
import app.powerzone.billing.dto.SandboxFailureRequest;
import app.powerzone.billing.receipt.ReceiptDocument;
import app.powerzone.billing.receipt.ReceiptService;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import app.powerzone.common.SecurityUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/billing")
public class BillingController {

    private final PaymentService paymentService;
    private final MembershipService membershipService;
    private final ReceiptService receiptService;

    public BillingController(PaymentService paymentService,
                             MembershipService membershipService,
                             ReceiptService receiptService) {
        this.paymentService = paymentService;
        this.membershipService = membershipService;
        this.receiptService = receiptService;
    }

    @GetMapping("/plans")
    public List<PlanResponse> plans() {
        return paymentService.plans(SecurityUtils.currentGymId());
    }

    @GetMapping("/payment-methods")
    public List<PaymentMethodResponse> paymentMethods() {
        return paymentService.paymentMethods(SecurityUtils.currentGymId());
    }

    @GetMapping("/plans/admin")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public List<PlanResponse> adminPlans() {
        return paymentService.adminPlans(SecurityUtils.currentGymId());
    }

    @PostMapping("/plans")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ResponseEntity<PlanResponse> createPlan(@Valid @RequestBody app.powerzone.billing.dto.PlanUpsertRequest request) {
        return ResponseEntity.status(201).body(paymentService.createPlan(SecurityUtils.currentGymId(), request));
    }

    @org.springframework.web.bind.annotation.PutMapping("/plans/{planId}")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public PlanResponse updatePlan(@PathVariable long planId, @Valid @RequestBody app.powerzone.billing.dto.PlanUpsertRequest request) {
        return paymentService.updatePlan(SecurityUtils.currentGymId(), planId, request);
    }

    @PostMapping("/checkout")
    public ResponseEntity<CheckoutResponse> checkout(
            
            @Valid @RequestBody CheckoutRequest request) {
        CheckoutResponse response = paymentService.createCheckout(
                SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), request);
        return ResponseEntity.created(URI.create("/api/v1/billing/payments/" + response.paymentId()))
                .body(response);
    }

    @GetMapping("/payments")
    public PageResponse<PaymentResponse> history(
            
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return paymentService.history(
                SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), SecurityUtils.isStaff(), userId, from, to, status, page, size);
    }

    @GetMapping("/payments/{paymentId}")
    public PaymentResponse payment(
                                   @PathVariable long paymentId) {
        return paymentService.payment(
                paymentId, SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), SecurityUtils.isStaff());
    }

    @GetMapping("/membership")
    public MembershipResponse membership() {
        return membershipService.status(SecurityUtils.currentGymId(), SecurityUtils.currentUserId());
    }

    @GetMapping("/payments/{paymentId}/receipt")
    public ResponseEntity<byte[]> receipt(
                                          @PathVariable long paymentId) {
        ReceiptDocument document = receiptService.receipt(
                paymentId, SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), SecurityUtils.isStaff());
        String filename = "comprobante-" + document.number() + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .contentLength(document.content().length)
                .body(document.content());
    }

    @PostMapping("/payments/{paymentId}/sandbox/pay")
    public PaymentResponse sandboxPay(
                                      @PathVariable long paymentId) {
        return paymentService.sandboxPay(SecurityUtils.currentUserId(), paymentId);
    }

    @PostMapping("/payments/{paymentId}/sandbox/fail")
    public PaymentResponse sandboxFail(
            
            @PathVariable long paymentId,
            @RequestBody(required = false) SandboxFailureRequest request) {
        String code = request == null ? null : request.failureCode();
        return paymentService.sandboxFail(SecurityUtils.currentUserId(), paymentId, code);
    }

}
