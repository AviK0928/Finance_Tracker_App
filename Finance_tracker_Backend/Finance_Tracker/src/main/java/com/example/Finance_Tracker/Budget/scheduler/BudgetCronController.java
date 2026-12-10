package com.example.Finance_Tracker.Budget.scheduler;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Runs the daily budget expiry jobs on request, for hosts that scale the server to zero
 * (Vercel): the in-process {@code @Scheduled} jobs only fire while an instance happens to be up.
 * Vercel Cron calls this once a day with {@code Authorization: Bearer <CRON_SECRET>}.
 * Both jobs flag each budget once notified, so a run that overlaps a {@code @Scheduled} run
 * sends nothing twice.
 * Fails closed: with no secret configured every call gets 503, so an empty bearer never passes.
 */
@RestController
public class BudgetCronController {

    private final BudgetNotificationScheduler scheduler;
    private final byte[] expected;

    public BudgetCronController(BudgetNotificationScheduler scheduler,
                                @Value("${cron.secret:}") String secret) {
        this.scheduler = scheduler;
        this.expected = secret.isBlank() ? null : ("Bearer " + secret).getBytes(StandardCharsets.UTF_8);
    }

    @GetMapping("/api/internal/cron/budget-notifications")
    public ResponseEntity<String> run(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        if (expected == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("Cron secret not configured");
        }
        byte[] given = authorization == null ? new byte[0] : authorization.getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, given)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        scheduler.notifyExpiredBudgets();
        scheduler.notifyNearingExpiryBudgets();
        return ResponseEntity.ok("Budget notification jobs ran");
    }
}
