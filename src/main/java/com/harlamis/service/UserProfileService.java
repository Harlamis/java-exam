package com.harlamis.service;

// TODO [T2-7] створення профілю при першому зверненні → tutorial/task-2-security-ii/T2-7-user-profile-provisioning.md

import com.harlamis.model.SubscriptionTier;
import com.harlamis.model.UserProfile;
import com.harlamis.repository.UserProfileRepository;
import com.harlamis.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class UserProfileService {
    private final UserProfileRepository userProfileRepository;

    @Transactional
    public UserProfile getOrCreate(CurrentUser user) {
        return userProfileRepository
                .findById(user.id())
                .orElseGet(() -> userProfileRepository.save(new UserProfile(user.id(), SubscriptionTier.FREE)));
    }
}
