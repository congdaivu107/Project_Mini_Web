package com.training.backend.service.impl;

import com.training.backend.domain.dto.ProfileResponse;
import com.training.backend.domain.entity.RoleEntity;
import com.training.backend.domain.entity.UserEntity;
import com.training.backend.exception.ResourceNotFoundException;
import com.training.backend.repository.UserRepository;
import com.training.backend.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;

    public UserServiceImpl(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileResponse getProfile(String username) {
        UserEntity user = userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResourceNotFoundException("User profile was not found"));

        return new ProfileResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.isEnabled(),
                user.isEmailVerified(),
                user.getRoles().stream()
                        .map(RoleEntity::getName)
                        .sorted()
                        .toList()
        );
    }
}

