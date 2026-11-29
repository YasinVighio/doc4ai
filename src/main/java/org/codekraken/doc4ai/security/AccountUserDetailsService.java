package org.codekraken.doc4ai.security;

import org.codekraken.doc4ai.user.UserAccountService;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class AccountUserDetailsService implements UserDetailsService {

    static final String SUPER_USER_ROLE = "SUPER_USER";

    private final UserAccountService userAccounts;

    @Override
    public UserDetails loadUserByUsername(String username) {
        return userAccounts.findByUsername(username)
                .map(account -> User.withUsername(account.username())
                        .password(account.passwordHash())
                        .roles(account.superUser() ? new String[] {SUPER_USER_ROLE} : new String[0])
                        .disabled(!account.active())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
    }
}
