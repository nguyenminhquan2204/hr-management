package com.hrmanagement.feature.user.dto;

import com.hrmanagement.util.constant.GenderEnum;

public record UserFilterRequest(
        String name,
        String email,
        String address,
        Integer ageFrom,
        Integer ageTo,
        GenderEnum gender) {
}
