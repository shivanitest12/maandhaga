package com.maandhaga.service.impl;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.maandhaga.entity.Role;
import com.maandhaga.entity.User;
import com.maandhaga.entity.enums.RoleName;
import com.maandhaga.exception.BadRequestException;

class StaffPasswordsTest {

    private static User with(RoleName name) {
        Role role = new Role();
        role.setName(name);
        User user = new User();
        user.getRoles().add(role);
        return user;
    }

    @Test
    void onlyStaffNeedAStrongPassword() {
        assertThatCode(() -> StaffPasswords.check(with(RoleName.CUSTOMER), "1")).doesNotThrowAnyException();
        assertThatThrownBy(() -> StaffPasswords.check(with(RoleName.ADMIN), "1")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> StaffPasswords.check(with(RoleName.SUPER_ADMIN), "1"))
                .isInstanceOf(BadRequestException.class);
        assertThatCode(() -> StaffPasswords.check(with(RoleName.ADMIN), "Str0ngEnough")).doesNotThrowAnyException();
    }
}
