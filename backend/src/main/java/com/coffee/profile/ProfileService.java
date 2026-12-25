package com.coffee.profile;

import com.coffee.auth.User;
import com.coffee.auth.UserRepository;
import com.coffee.common.ApiException;
import com.coffee.profile.ProfileDtos.ProfileDto;
import com.coffee.profile.ProfileDtos.ProfileUpdateRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads and changes the logged-in customer's own profile. Never logs profile values. */
@Service
public class ProfileService {

    private final ProfileRepository profiles;
    private final UserRepository users;

    public ProfileService(ProfileRepository profiles, UserRepository users) {
        this.profiles = profiles;
        this.users = users;
    }

    @Transactional
    public Profile createDefault(long userId) {
        return profiles.save(Profile.defaults(userId));
    }

    /** For other modules (recommendation, caffeine): the profile entity of a user. */
    @Transactional(readOnly = true)
    public Profile getEntity(long userId) {
        return profiles.findById(userId).orElseThrow(() -> ApiException.notFound("Profile not found"));
    }

    @Transactional(readOnly = true)
    public ProfileDto get(long userId) {
        return ProfileDto.from(loadUser(userId).getName(), getEntity(userId));
    }

    @Transactional
    public ProfileDto update(long userId, ProfileUpdateRequest r) {
        User user = loadUser(userId);
        Profile profile = getEntity(userId);
        user.setName(r.name().trim());
        profile.update(r.age(), r.caffeineSensitivity(), r.pregnant(), r.lactoseIntolerant(), r.limitsSugar(),
                r.dailyCaffeineLimitMg(), r.sweetness(), r.bitterness(), r.acidity(), r.milkiness());
        return ProfileDto.from(user.getName(), profile);
    }

    private User loadUser(long userId) {
        return users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found"));
    }
}
