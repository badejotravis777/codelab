package com.codelab.security;

import com.codelab.domain.User;
import com.codelab.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Tells Spring Security how to look up the account behind a username at login. */
@Service
public class AccountDetailsService implements UserDetailsService {

    private final UserRepository users;

    public AccountDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return users.findByUsername(User.normalizeUsername(username))
                .map(CurrentUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("No account for " + username));
    }
}
