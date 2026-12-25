package com.coffee.caffeine;

import com.coffee.auth.CurrentUser;
import com.coffee.caffeine.CaffeineDtos.CaffeineSummary;
import com.coffee.profile.ProfileService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** CUSTOMER only (see SecurityConfig). The logged-in customer's own caffeine. */
@RestController
@RequestMapping("/api/caffeine")
public class CaffeineController {

    private final CaffeineService caffeineService;
    private final ProfileService profileService;
    private final CurrentUser currentUser;

    public CaffeineController(CaffeineService caffeineService, ProfileService profileService,
                              CurrentUser currentUser) {
        this.caffeineService = caffeineService;
        this.profileService = profileService;
        this.currentUser = currentUser;
    }

    @GetMapping
    public CaffeineSummary get() {
        long userId = currentUser.id();
        return caffeineService.summary(userId, profileService.getEntity(userId));
    }
}
