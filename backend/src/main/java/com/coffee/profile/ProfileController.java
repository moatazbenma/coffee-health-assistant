package com.coffee.profile;

import com.coffee.auth.CurrentUser;
import com.coffee.profile.ProfileDtos.ProfileDto;
import com.coffee.profile.ProfileDtos.ProfileUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** CUSTOMER only (see SecurityConfig). The profile is always the logged-in user's, never taken from an id. */
@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ProfileService profileService;
    private final CurrentUser currentUser;

    public ProfileController(ProfileService profileService, CurrentUser currentUser) {
        this.profileService = profileService;
        this.currentUser = currentUser;
    }

    @GetMapping
    public ProfileDto get() {
        return profileService.get(currentUser.id());
    }

    @PutMapping
    public ProfileDto update(@Valid @RequestBody ProfileUpdateRequest request) {
        return profileService.update(currentUser.id(), request);
    }
}
