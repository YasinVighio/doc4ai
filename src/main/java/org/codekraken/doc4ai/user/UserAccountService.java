package org.codekraken.doc4ai.user;

import org.codekraken.doc4ai.user.domain.AppUser;
import org.codekraken.doc4ai.user.dto.UserAccount;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserAccountService {

    private final AppUserRepository repository;

    @Transactional(readOnly = true)
    public Optional<UserAccount> findByUsername(String username) {
        if (username == null) {
            return Optional.empty();
        }
        return repository.findByUsernameKey(username.strip().toLowerCase(Locale.ROOT))
                .map(UserAccountService::toAccount);
    }

    @Transactional(readOnly = true)
    public Optional<UserAccount> findById(long userId) {
        return repository.findById(userId).map(UserAccountService::toAccount);
    }

    @Transactional(readOnly = true)
    public List<UserAccount> findAllActive() {
        return repository.findByActiveTrueOrderByIdAsc().stream().map(UserAccountService::toAccount).toList();
    }

    @Transactional(readOnly = true)
    public boolean exists(long userId) {
        return repository.existsById(userId);
    }

    private static UserAccount toAccount(AppUser user) {
        return new UserAccount(user.getId(), user.getUsername(), user.getPasswordHash(), user.isActive(),
                user.isSuperUser());
    }
}
