package com.devfelipemilhomes.serviceOrder;

import com.devfelipemilhomes.client.ClientRepository;
import com.devfelipemilhomes.exception.DuplicateFieldException;
import com.devfelipemilhomes.exception.ResourceNotFoundException;
import com.devfelipemilhomes.part.Part;
import com.devfelipemilhomes.part.PartRepository;
import com.devfelipemilhomes.professional.ProfessionalRepository;
import com.devfelipemilhomes.serviceItem.ServiceItem;
import com.devfelipemilhomes.serviceItem.ServiceItemRepository;
import com.devfelipemilhomes.serviceOrder.exception.ReservationNotYetReturned;
import com.devfelipemilhomes.serviceOrder.dto.ServiceOrderRequestDTO;
import com.devfelipemilhomes.serviceOrder.dto.ServiceOrderResponseDTO;
import com.devfelipemilhomes.serviceOrder.dto.ServiceOrderUpdateDTO;
import com.devfelipemilhomes.serviceOrder.exception.StatusReturnNotAllowed;
import com.devfelipemilhomes.serviceOrder.serviceOrderPart.*;
import com.devfelipemilhomes.serviceOrder.serviceOrderPart.dto.ServiceOrderPartConsumeDTO;
import com.devfelipemilhomes.serviceOrder.serviceOrderPart.dto.ServiceOrderPartReleaseDTO;
import com.devfelipemilhomes.serviceOrder.serviceOrderPart.dto.ServiceOrderPartReserveDTO;
import com.devfelipemilhomes.serviceOrder.serviceOrderPart.dto.ServiceOrderPartReserveMoreDTO;
import com.devfelipemilhomes.serviceOrder.serviceOrderServiceItem.ServiceOrderServiceItem;
import com.devfelipemilhomes.serviceOrder.serviceOrderServiceItem.ServiceOrderServiceItemRepository;
import com.devfelipemilhomes.serviceOrder.serviceOrderServiceItem.AuthorizationStatus;
import com.devfelipemilhomes.serviceOrder.serviceOrderServiceItem.dto.ServiceItemDecisionDTO;
import com.devfelipemilhomes.serviceOrder.serviceOrderServiceItem.dto.ServiceOrderServiceItemAddDTO;
import com.devfelipemilhomes.serviceOrder.serviceOrderServiceItem.dto.ServiceOrderServiceItemRemoveDTO;
import com.devfelipemilhomes.stock.StockService;
import com.devfelipemilhomes.stock.exception.ConsumptionExceedingReserves;
import com.devfelipemilhomes.stock.exception.QuantityReleaseExceedingUnconsumed;
import com.devfelipemilhomes.vehicle.VehicleRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.OffsetDateTime;
import java.util.Set;

@Service
public class ServiceOrderService {
    private final ServiceOrderMapper mapper;
    private final ServiceOrderRepository repository;
    private final ClientRepository clientRepository;
    private final ProfessionalRepository professionalRepository;
    private final VehicleRepository vehicleRepository;
    private final ServiceOrderPartRepository serviceOrderPartRepository;
    private final ServiceOrderServiceItemRepository serviceOrderServiceItemRepository;
    private final PartRepository partRepository;
    private final ServiceItemRepository serviceItemRepository;
    private final StockService stockService;

    public ServiceOrderService(
            ServiceOrderMapper mapper,
            ServiceOrderRepository repository,
            ClientRepository clientRepository,
            ProfessionalRepository professionalRepository,
            VehicleRepository vehicleRepository,
            ServiceOrderPartRepository serviceOrderPartRepository,
            ServiceOrderServiceItemRepository serviceOrderServiceItemRepository,
            PartRepository partRepository,
            ServiceItemRepository serviceItemRepository,
            StockService stockService
    ){
        this.mapper = mapper;
        this.repository = repository;
        this.clientRepository = clientRepository;
        this.professionalRepository = professionalRepository;
        this.vehicleRepository = vehicleRepository;
        this.serviceOrderPartRepository = serviceOrderPartRepository;
        this.serviceOrderServiceItemRepository = serviceOrderServiceItemRepository;
        this.partRepository = partRepository;
        this.stockService = stockService;
        this.serviceItemRepository = serviceItemRepository;
    }

    @PreAuthorize("hasRole('MECANICO')")
    public ServiceOrderResponseDTO create(ServiceOrderRequestDTO dto){
        Long professionalId = currentProfessionalId();
        ServiceOrder serviceOrder = mapper.toEntity(
                dto,
                clientRepository.findById(dto.clientId()).orElseThrow(()->new ResourceNotFoundException("Client not found")),
                professionalRepository.findById(professionalId).orElseThrow(()-> new ResourceNotFoundException("Professional not found")),
                vehicleRepository.findById(dto.vehicleId()).orElseThrow(()->new ResourceNotFoundException("Vehicle not found"))
        );
        repository.save(serviceOrder);
        return mapper.toResponse(serviceOrder);
    }

    @PreAuthorize("hasAnyRole('GERENTE', 'MECANICO', 'RECEPCIONISTA')")
    public ServiceOrderResponseDTO findById(Long id){
        return mapper.toResponse(repository.findById(id).orElseThrow(()-> new ResourceNotFoundException("Service order not found")));
    }

    @PreAuthorize("hasAnyRole('GERENTE', 'MECANICO', 'RECEPCIONISTA')")
    @Transactional(readOnly = true)
    public Page<ServiceOrderResponseDTO> search(ServiceOrderStatus status, Long vehicleId,
                                                Long professionalId, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Page must be non-negative and size must be between 1 and 100");
        }
        return repository.search(status, vehicleId, professionalId,
                        PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")))
                .map(mapper::toResponse);
    }

    @PreAuthorize("hasRole('MECANICO')")
    @Transactional
    public void update(Long id, ServiceOrderUpdateDTO dto){
        ServiceOrder serviceOrder = repository.findByIdForUpdate(id).orElseThrow(()-> new ResourceNotFoundException("Service order not found"));
        ServiceOrderStatus status = serviceOrder.getStatus();

        verifyAccessServiceOrder(serviceOrder.getProfessional().getId());

        validateModifyStatus(dto.status(), status);

        if (dto.status() == ServiceOrderStatus.IN_PROGRESS
                && !serviceOrder.getServiceOrderServiceItems().isEmpty()
                && serviceOrder.getServiceOrderServiceItems().stream()
                        .noneMatch(item -> item.getAuthorizationStatus() == AuthorizationStatus.AUTHORIZED)) {
            throw new StatusReturnNotAllowed("At least one service must be authorized before execution.");
        }

        if (dto.status() == ServiceOrderStatus.COMPLETED
                && serviceOrder.getServiceOrderServiceItems().stream().anyMatch(item ->
                        item.getAuthorizationStatus() == AuthorizationStatus.PROPOSED
                        || (item.getAuthorizationStatus() == AuthorizationStatus.AUTHORIZED
                            && item.getExecutedAt() == null))) {
            throw new StatusReturnNotAllowed("All proposed services must be decided and authorized services executed.");
        }

        if (dto.status() == ServiceOrderStatus.IN_PROGRESS) {
            serviceOrder.setStatus(dto.status());
            repository.save(serviceOrder);
            return;
        }

        if((dto.status()==ServiceOrderStatus.CANCELLED)&&(status!=ServiceOrderStatus.CANCELLED)){
            serviceOrder.setCancelledAt(OffsetDateTime.now());
            serviceOrder.setCancellationReason(dto.cancellationReason());
            releaseUnusedReservations(serviceOrder);
            serviceOrder.setStatus(dto.status());
            repository.save(serviceOrder);
        }

        if((dto.status()==ServiceOrderStatus.COMPLETED)&&(status!=ServiceOrderStatus.COMPLETED)){
            serviceOrder.setCompletedAt(OffsetDateTime.now());
            verifyReleaseToStock(serviceOrder.getServiceOrderParts());
            serviceOrder.setStatus(dto.status());
            repository.save(serviceOrder);
        }
    }

    @PreAuthorize("hasRole('MECANICO')")
    @Transactional
    public void addPart(Long id, ServiceOrderPartReserveDTO dto){
        ServiceOrder serviceOrder = repository.findByIdForUpdate(id).orElseThrow(()-> new ResourceNotFoundException("Service order not found"));
        verifyAccessServiceOrder(serviceOrder.getProfessional().getId());
        verifyModifiable(serviceOrder);
        Part part = partRepository.findById(dto.partId()).orElseThrow(()->new ResourceNotFoundException("Part not found"));
        if(serviceOrderPartRepository.existsByServiceOrderAndPart(serviceOrder, part)){
            throw new DuplicateFieldException("Part already added to the service order.");
        }
        ServiceOrderPart serviceOrderPart = new ServiceOrderPart();
        serviceOrderPart.setPart(part);
        serviceOrderPart.setServiceOrder(serviceOrder);
        serviceOrderPart.setQuantityReserved(dto.quantityReserved());
        serviceOrderPart.setQuantityUsed(0);
        serviceOrderPart.setUnitPrice(part.getUnitPrice());
        serviceOrderPartRepository.save(serviceOrderPart);
        stockService.reserve(dto.quantityReserved(), dto.partId(), serviceOrderPart);
    }

    @PreAuthorize("hasRole('MECANICO')")
    @Transactional
    public void reserveMoreParts(Long id, ServiceOrderPartReserveMoreDTO dto){
        ServiceOrder serviceOrder = repository.findByIdForUpdate(id).orElseThrow(()-> new ResourceNotFoundException("Service order not found"));
        verifyAccessServiceOrder(serviceOrder.getProfessional().getId());
        verifyModifiable(serviceOrder);
        ServiceOrderPart serviceOrderPart = serviceOrderPartRepository.findById(dto.ServiceOrderPartId())
                .orElseThrow(()->new ResourceNotFoundException("Part related to the service order not found"));
        if (!serviceOrderPart.getServiceOrder().getId().equals(id)) {
            throw new ResourceNotFoundException(
                    "Part does not belong to this service order"
            );
        }
        serviceOrderPart.setQuantityReserved(serviceOrderPart.getQuantityReserved()+dto.quantityReserved());
        serviceOrderPartRepository.save(serviceOrderPart);
        stockService.reserve(dto.quantityReserved(), serviceOrderPart.getPart().getId(), serviceOrderPart);
    }

    @PreAuthorize("hasRole('MECANICO')")
    @Transactional
    public void consumePart(Long id, ServiceOrderPartConsumeDTO dto){
        ServiceOrder serviceOrder = repository.findByIdForUpdate(id).orElseThrow(()-> new ResourceNotFoundException("Service order not found"));
        verifyAccessServiceOrder(serviceOrder.getProfessional().getId());
        verifyModifiable(serviceOrder);
        ServiceOrderPart serviceOrderPart = serviceOrderPartRepository.findById(dto.ServiceOrderPartId())
                .orElseThrow(()->new ResourceNotFoundException("Part related to the service order not found"));
        if (!serviceOrderPart.getServiceOrder().getId().equals(id)) {
            throw new ResourceNotFoundException(
                    "Part does not belong to this service order"
            );
        }
        Integer unconsumedQuantity = serviceOrderPart.getQuantityReserved() - serviceOrderPart.getQuantityUsed();
        if(dto.quantityConsume()>unconsumedQuantity){
            throw new ConsumptionExceedingReserves("The amount used cannot exceed the reserved amount.");
        }
        serviceOrderPart.setQuantityUsed(serviceOrderPart.getQuantityUsed()+dto.quantityConsume());
        serviceOrderPartRepository.save(serviceOrderPart);
        stockService.consume(dto.quantityConsume(), serviceOrderPart.getPart().getId(), serviceOrderPart);
    }

    @PreAuthorize("hasRole('MECANICO')")
    @Transactional
    public void releaseToStock(Long id, ServiceOrderPartReleaseDTO dto){
        ServiceOrder serviceOrder = repository.findByIdForUpdate(id).orElseThrow(()-> new ResourceNotFoundException("Service order not found"));
        verifyAccessServiceOrder(serviceOrder.getProfessional().getId());
        verifyModifiable(serviceOrder);
        ServiceOrderPart serviceOrderPart = serviceOrderPartRepository.findById(dto.ServiceOrderPartId())
                .orElseThrow(()->new ResourceNotFoundException("Part related to the service order not found"));
        if (!serviceOrderPart.getServiceOrder().getId().equals(id)) {
            throw new ResourceNotFoundException(
                    "Part does not belong to this service order"
            );
        }
        Integer unconsumedQuantity = serviceOrderPart.getQuantityReserved() - serviceOrderPart.getQuantityUsed();
        if(unconsumedQuantity>0){

            boolean releaseAll = dto.quantityRelease() == null
                    || dto.quantityRelease().compareTo(unconsumedQuantity) == 0;
            boolean nothingUsed = serviceOrderPart.getQuantityUsed().equals(0);

            if(releaseAll && nothingUsed){
                stockService.release(unconsumedQuantity, serviceOrderPart.getPart().getId(), null);
                serviceOrderPartRepository.delete(serviceOrderPart);
                return;

            } else if(releaseAll){
                stockService.release(unconsumedQuantity, serviceOrderPart.getPart().getId(), serviceOrderPart);
                serviceOrderPart.setQuantityReserved(serviceOrderPart.getQuantityUsed());

            } else if (dto.quantityRelease().compareTo(unconsumedQuantity)<0){
                stockService.release(dto.quantityRelease(), serviceOrderPart.getPart().getId(), serviceOrderPart);
                serviceOrderPart.setQuantityReserved(serviceOrderPart.getQuantityReserved()-dto.quantityRelease());

            } else {
                throw new QuantityReleaseExceedingUnconsumed("The quantity to be released exceeds the unconsumed quantity.");
            }

            serviceOrderPartRepository.save(serviceOrderPart);
        }

    }

    @PreAuthorize("hasRole('MECANICO')")
    @Transactional
    public void addServiceItem(Long id, ServiceOrderServiceItemAddDTO dto){
        ServiceOrder serviceOrder = repository.findByIdForUpdate(id)
                .orElseThrow(()-> new ResourceNotFoundException("Service order not found"));
        verifyAccessServiceOrder(serviceOrder.getProfessional().getId());
        verifyModifiable(serviceOrder);
        ServiceItem serviceItem = serviceItemRepository.findById(dto.serviceItemId())
                .orElseThrow(()-> new ResourceNotFoundException("Service item not found"));
        if(serviceOrderServiceItemRepository.existsByServiceOrderAndServiceItem(serviceOrder,serviceItem)){
            throw new DuplicateFieldException("Service item already added to the service order.");
        }
        ServiceOrderServiceItem serviceOrderServiceItem = new ServiceOrderServiceItem();
        serviceOrderServiceItem.setServiceOrder(serviceOrder);
        serviceOrderServiceItem.setServiceItem(serviceItem);
        serviceOrderServiceItem.setUnitPrice(serviceItem.getBasePrice());
        serviceOrderServiceItemRepository.save(serviceOrderServiceItem);
    }

    @PreAuthorize("hasRole('MECANICO')")
    @Transactional
    public void removeServiceItem(Long id, ServiceOrderServiceItemRemoveDTO dto){
        ServiceOrder serviceOrder = repository.findByIdForUpdate(id)
                .orElseThrow(()-> new ResourceNotFoundException("Service order not found"));
        verifyAccessServiceOrder(serviceOrder.getProfessional().getId());
        verifyModifiable(serviceOrder);
        ServiceItem serviceItem = serviceItemRepository.findById(dto.serviceItemId())
                .orElseThrow(()-> new ResourceNotFoundException("Service item not found"));
        ServiceOrderServiceItem serviceOrderServiceItem = serviceOrderServiceItemRepository
                .findByServiceOrderAndServiceItem(serviceOrder, serviceItem)
                .orElseThrow(()->new ReservationNotYetReturned("Service item does not belong to this service order"));

        if (serviceOrderServiceItem.getAuthorizationStatus() != AuthorizationStatus.PROPOSED) {
            throw new StatusReturnNotAllowed("A decided service cannot be removed.");
        }

        serviceOrderServiceItemRepository.delete(serviceOrderServiceItem);
    }

    @PreAuthorize("hasRole('MECANICO')")
    @Transactional
    public void decideServiceItem(Long orderId, Long serviceItemId, ServiceItemDecisionDTO dto) {
        ServiceOrder order = repository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Service order not found"));
        verifyAccessServiceOrder(order.getProfessional().getId());
        verifyModifiable(order);
        ServiceOrderServiceItem item = serviceOrderServiceItemRepository
                .findByServiceOrderAndServiceItem(order, serviceItemRepository.findById(serviceItemId)
                        .orElseThrow(() -> new ResourceNotFoundException("Service item not found")))
                .orElseThrow(() -> new ResourceNotFoundException("Service item does not belong to this order"));
        if (item.getAuthorizationStatus() != AuthorizationStatus.PROPOSED) {
            throw new StatusReturnNotAllowed("Service decision is already recorded.");
        }
        item.setAuthorizationStatus(dto.decision());
        item.setClientDecisionReference(dto.clientDecisionReference());
        item.setDecisionRecordedBy(currentProfessionalId());
        item.setDecidedAt(OffsetDateTime.now());
        serviceOrderServiceItemRepository.save(item);
    }

    @PreAuthorize("hasRole('MECANICO')")
    @Transactional
    public void markServiceExecuted(Long orderId, Long serviceItemId) {
        ServiceOrder order = repository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Service order not found"));
        verifyAccessServiceOrder(order.getProfessional().getId());
        if (order.getStatus() != ServiceOrderStatus.IN_PROGRESS) {
            throw new StatusReturnNotAllowed("Order must be in progress.");
        }
        ServiceOrderServiceItem item = serviceOrderServiceItemRepository
                .findByServiceOrderAndServiceItem(order, serviceItemRepository.findById(serviceItemId)
                        .orElseThrow(() -> new ResourceNotFoundException("Service item not found")))
                .orElseThrow(() -> new ResourceNotFoundException("Service item does not belong to this order"));
        if (item.getAuthorizationStatus() != AuthorizationStatus.AUTHORIZED || item.getExecutedAt() != null) {
            throw new StatusReturnNotAllowed("Service is not authorized or has already been executed.");
        }
        item.setExecutedAt(OffsetDateTime.now());
        serviceOrderServiceItemRepository.save(item);
    }

    public static void validateModifyStatus(ServiceOrderStatus requestStatus, ServiceOrderStatus currentStatus){
        boolean allowed = switch (currentStatus) {
            case OPEN -> requestStatus == ServiceOrderStatus.IN_PROGRESS
                    || requestStatus == ServiceOrderStatus.CANCELLED;
            case IN_PROGRESS -> requestStatus == ServiceOrderStatus.COMPLETED
                    || requestStatus == ServiceOrderStatus.CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
        if (!allowed) throw new StatusReturnNotAllowed("Invalid service order status transition.");
    }

    private void releaseUnusedReservations(ServiceOrder order) {
        for (ServiceOrderPart association : order.getServiceOrderParts()) {
            int unused = association.getQuantityReserved() - association.getQuantityUsed();
            if (unused > 0) {
                if (association.getQuantityUsed() == 0) {
                    stockService.release(unused, association.getPart().getId(), null);
                    serviceOrderPartRepository.delete(association);
                } else {
                    stockService.release(unused, association.getPart().getId(), association);
                    association.setQuantityReserved(association.getQuantityUsed());
                    serviceOrderPartRepository.save(association);
                }
            }
        }
    }

    private static void verifyReleaseToStock(Set<ServiceOrderPart> serviceOrderParts){
        for (ServiceOrderPart sp : serviceOrderParts) {
            int quantityToRelease =
                    sp.getQuantityReserved() - sp.getQuantityUsed();

            if (quantityToRelease > 0) {
                throw new ReservationNotYetReturned("It is not permitted to cancel or complete an order with unused part reservations.");
            }
        }
    }

    private static void verifyModifiable(ServiceOrder serviceOrder) {
        if (serviceOrder.getStatus() == ServiceOrderStatus.COMPLETED
                || serviceOrder.getStatus() == ServiceOrderStatus.CANCELLED) {
            throw new StatusReturnNotAllowed("It is not permitted to modify a completed or cancelled order.");
        }
    }

    private static void verifyAccessServiceOrder(Long professionalIdServiceOrder){
        Long professionalId = currentProfessionalId();
        if(!professionalId.equals(professionalIdServiceOrder)){
            throw new AccessDeniedException("Access denied");
        }
    }

    private static Long currentProfessionalId() {
        Authentication authentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new AccessDeniedException("Access denied");
        }
        Object claim = jwtAuthentication.getToken().getClaim("professional_id");
        if (claim instanceof Number number && number.longValue() > 0) {
            return number.longValue();
        }
        throw new AccessDeniedException("Access denied");
    }
}
