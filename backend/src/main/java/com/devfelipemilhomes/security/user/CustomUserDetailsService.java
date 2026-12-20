package com.devfelipemilhomes.security.user;

import com.devfelipemilhomes.appUser.AppUser;
import com.devfelipemilhomes.appUser.UserRepository;
import com.devfelipemilhomes.professional.Professional;
import com.devfelipemilhomes.role.Role;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class CustomUserDetailsService implements UserDetailsService {
    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository){
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        AppUser user = userRepository.findByUsername(normalizeUsername(username))
                .orElseThrow(()-> new UsernameNotFoundException("User not found"));

        Professional professional = user.getProfessional();

        List<String> roleNames = professional
                .getRoles()
                .stream()
                .map(Role::getName)
                .map(role -> role.trim().toUpperCase(Locale.ROOT))
                .distinct()
                .toList();

        return new CustomUserDetails(
                professional.getId(),
                user.getId(),
                user.getUsername(),
                user.getPassword(),
                roleNames,
                user.isEnabled()
        );
    }

    public String normalizeUsername(String username){
        return username
                .trim()
                .toLowerCase(Locale.ROOT);
    }
}
