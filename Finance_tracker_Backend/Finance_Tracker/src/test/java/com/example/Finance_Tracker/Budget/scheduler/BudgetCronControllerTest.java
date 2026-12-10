package com.example.Finance_Tracker.Budget.scheduler;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Pins the auth contract of the Vercel Cron endpoint. */
class BudgetCronControllerTest {

    private static final String PATH = "/api/internal/cron/budget-notifications";

    private final BudgetNotificationScheduler scheduler = mock(BudgetNotificationScheduler.class);

    private MockMvc mvc(String secret) {
        return MockMvcBuilders.standaloneSetup(new BudgetCronController(scheduler, secret)).build();
    }

    @Test
    void correctSecret_runsBothJobs() throws Exception {
        mvc("s3cret").perform(get(PATH).header("Authorization", "Bearer s3cret"))
                .andExpect(status().isOk());

        verify(scheduler).notifyExpiredBudgets();
        verify(scheduler).notifyNearingExpiryBudgets();
    }

    @Test
    void wrongOrMissingSecret_401AndNoJobs() throws Exception {
        MockMvc mvc = mvc("s3cret");
        mvc.perform(get(PATH).header("Authorization", "Bearer nope")).andExpect(status().isUnauthorized());
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());

        verifyNoInteractions(scheduler);
    }

    @Test
    void noSecretConfigured_503EvenWithEmptyBearer() throws Exception {
        mvc("").perform(get(PATH).header("Authorization", "Bearer ")).andExpect(status().isServiceUnavailable());

        verifyNoInteractions(scheduler);
    }
}
