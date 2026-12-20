package com.devfelipemilhomes.appUser;

import com.devfelipemilhomes.appUser.dto.UserResponseDTO;
import com.devfelipemilhomes.appUser.exception.UsernameAlreadyExistsException;
import com.devfelipemilhomes.exception.ResourceNotFoundException;
import com.devfelipemilhomes.appUser.dto.UserRequestDTO;
import com.devfelipemilhomes.professional.Professional;
import com.devfelipemilhomes.professional.ProfessionalRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class UserService {
    private final UserRepository repository;
    private final PasswordEncoder encoder;
    private final UserMapper mapper;
    private final ProfessionalRepository professionalRepository;

    public UserService(
            UserRepository repository,
            PasswordEncoder encoder,
            ProfessionalRepository professionalRepository,
            UserMapper mapper
            ){
        this.repository = repository;
        this.encoder = encoder;
        this.professionalRepository = professionalRepository;
        this.mapper = mapper;
    }

    @PreAuthorize("hasRole('GERENTE')")
    @Transactional
    public UserResponseDTO create(UserRequestDTO dto){
        Professional professional = professionalRepository.findById(dto.ProfessionalId()).orElseThrow(
                ()-> new ResourceNotFoundException("Professional not found")
        );

        if (repository.existsByUsername(normalizeUsername(dto.username()))) {
            throw new UsernameAlreadyExistsException(
                    "Username already registered"
            );
        }

        String password = encoder.encode(dto.password());
        AppUser user = mapper.toEntity(dto, password, professional);
        repository.save(user);
        return mapper.toResponse(user);
    }

    @PreAuthorize("hasRole('GERENTE')")
    public UserResponseDTO findByUsername(String username){
        AppUser user = repository.findByUsername(normalizeUsername(username))
                .orElseThrow(()->new UsernameNotFoundException("User not found"));
        return mapper.toResponse(user);
    }

    @PreAuthorize("hasRole('GERENTE')")
    public UserResponseDTO findById(Long id){
        AppUser user = repository.findById(id)
                .orElseThrow(()->new UsernameNotFoundException("User not found"));
        return mapper.toResponse(user);
    }

    @PreAuthorize("hasRole('GERENTE')")
    public String normalizeUsername(String username){
        return username
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    public void createAdminBootstrap(String username, String password, Long professionalId){
        AppUser user = new AppUser();
        String encodePassword = encoder.encode(password);
        Professional professional = professionalRepository.findById(professionalId)
                .orElseThrow(()->new ResourceNotFoundException("Professional not found"));
        user.setUsername(username);
        user.setPassword(encodePassword);
        user.setEmail(professional.getEmail());
        user.setProfessional(professional);
        repository.save(user);

    }
}
