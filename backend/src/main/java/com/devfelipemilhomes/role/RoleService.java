package com.devfelipemilhomes.role;

import com.devfelipemilhomes.exception.ResourceNotFoundException;
import com.devfelipemilhomes.role.dto.RoleRequestDTO;
import com.devfelipemilhomes.role.dto.RoleResponseDTO;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class RoleService {
    private final RoleRepository repository;
    private final RoleValidator validator;
    private final RoleMapper mapper;


    public RoleService(RoleRepository repository, RoleValidator validator, RoleMapper mapper){
        this.repository = repository;
        this.validator = validator;
        this.mapper = mapper;
    }
    @PreAuthorize("hasRole('GERENTE')")
    public RoleResponseDTO create(RoleRequestDTO dto){
        Role role = mapper.toEntity(dto);

        validator.validate(role);
        repository.save(role);

        return mapper.toResponse(role);
    }

    @PreAuthorize("hasAnyRole('GERENTE')")
    public RoleResponseDTO findById(Long id){
        Role role = repository.findById(id).orElseThrow(()-> new ResourceNotFoundException("Role not found"));
        return mapper.toResponse(role);
    }

    @PreAuthorize("hasAnyRole('GERENTE')")
    public void update(Long id, RoleRequestDTO dto){
        Role role = repository.findById(id).orElseThrow(()-> new ResourceNotFoundException("Role not found"));
        mapper.toUpdate(dto, role);
        validator.validate(role);
        repository.save(role);
    }

    @PreAuthorize("hasAnyRole('GERENTE')")
    public List<RoleResponseDTO> findAll(){
        return repository.findAll().stream().map(mapper::toResponse).toList();
    }

    @PreAuthorize("hasAnyRole('GERENTE')")
    public void delete(Long id){
        Role role = repository.findById(id).orElseThrow(()-> new ResourceNotFoundException("Role not found"));
        repository.delete(role);
    }

    public boolean existsRoleGerente(){
        return repository.existsByName("GERENTE");
    }

    public void createInitialRoles(){
        Role roleGerente = new Role();
        roleGerente.setName("GERENTE");
        Role roleMecanico = new Role();
        roleMecanico.setName("MECANICO");

        repository.save(roleGerente);
        repository.save(roleMecanico);
    }
}
