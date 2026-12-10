package com.deliveryflow.delivery.security;

import com.deliveryflow.delivery.dbForEnter.StaffAccountRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class StaffUserDetailsService implements UserDetailsService {
    private final StaffAccountRepository accounts;

    public StaffUserDetailsService(StaffAccountRepository accounts) { this.accounts = accounts; }

    @Override
    public UserDetails loadUserByUsername(String login) {
        var account = accounts.findByLogin(login)
            .orElseThrow(() -> new UsernameNotFoundException("Сотрудник не найден"));
        return User.withUsername(account.getLogin()).password(account.getPasswordHash())
            .roles(account.getAssignedRole().name()).disabled(!account.isActive()).build();
    }
}
