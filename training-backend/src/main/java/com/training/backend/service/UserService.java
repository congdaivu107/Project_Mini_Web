package com.training.backend.service;

import com.training.backend.domain.dto.ProfileResponse;

public interface UserService {

    ProfileResponse getProfile(String username);
}

