package com.training.keycloak.provider.service;

import com.training.keycloak.provider.entity.UserEntity;
import com.training.keycloak.provider.repository.UserRepository;
import com.training.keycloak.provider.util.PasswordUtil;
import org.jboss.logging.Logger;

import java.util.Optional;

public class UserValidationService {

    private static final Logger LOG = Logger.getLogger(UserValidationService.class);

    private final UserRepository userRepository;

    public UserValidationService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public boolean validatePassword(String username, String rawPassword) {
        Optional<UserEntity> foundUser = userRepository.findByUsername(username);
        if (foundUser.isEmpty()) {
            LOG.debugf("Login failed because user does not exist: %s", username);
            return false;
        }

        UserEntity user = foundUser.get();
        if (!user.isEnabled()) {
            LOG.debugf("Login failed because user is disabled: %s", username);
            return false;
        }

        boolean valid = PasswordUtil.matches(rawPassword, user.getPasswordHash());
        if (!valid) {
            LOG.debugf("Login failed because password is invalid: %s", username);
        }
        return valid;
    }
}

