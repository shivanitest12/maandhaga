package com.maandhaga.service.impl;

import com.maandhaga.entity.User;
import com.maandhaga.entity.enums.RoleName;
import com.maandhaga.exception.BadRequestException;
import com.maandhaga.validation.StrongPasswordValidator;

/** Admin and super admin accounts see customer data, so their passwords stay strong. */
final class StaffPasswords {

    private StaffPasswords() {
    }

    static void check(User user, String newPassword) {
        boolean staff = user.getRoles().stream().anyMatch(r -> r.getName() != RoleName.CUSTOMER);
        if (staff && !new StrongPasswordValidator().isValid(newPassword, null)) {
            throw new BadRequestException("WEAK_PASSWORD",
                    "Staff passwords need 8+ characters with an upper-case letter, a lower-case letter and a digit");
        }
    }
}
