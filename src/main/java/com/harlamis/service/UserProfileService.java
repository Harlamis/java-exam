package com.harlamis.service;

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
