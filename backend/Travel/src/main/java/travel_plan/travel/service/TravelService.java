package travel_plan.travel.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import travel_plan.travel.client.SearchIndexingClient;
import travel_plan.travel.client.SearchServiceClient;
import travel_plan.travel.dto.request.CreateTravelRequest;
import travel_plan.travel.dto.request.UpdateDiscountRequest;
import travel_plan.travel.dto.request.UpdateTravelRequest;
import travel_plan.travel.dto.response.DiscountResponse;
import travel_plan.travel.dto.response.PageResponse;
import travel_plan.travel.dto.response.TravelDetailResponse;
import travel_plan.travel.dto.response.TravelResponse;
import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.dto.response.ManagerStatsResponse;
import travel_plan.travel.dto.response.TravelSuggestionDto;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.mapper.TravelMapper;
import travel_plan.travel.model.Accommodation;
import travel_plan.travel.model.Activity;
import travel_plan.travel.model.Transportation;
import travel_plan.travel.model.Travel;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.SubscriptionStatus;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.MediaRepository;
import travel_plan.travel.repository.SubscriptionRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.TravelIndexDocument;
import travel_plan.travel.search.TravelIndexDocumentMapper;
import travel_plan.travel.service.client.UserPaypalEmailResponse;
import travel_plan.travel.service.client.UserServiceFeignClient;

@Service
@RequiredArgsConstructor
public class TravelService {
    private final TravelRepository travelRepository;
    private final TravelMapper travelMapper;
    private final MediaRepository mediaRepository;
    private final DestinationRepository destinationRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final TravelEventOutboxService travelEventOutboxService;
    private final TravelIndexDocumentMapper travelIndexDocumentMapper;
    private final SearchServiceClient searchServiceClient;
    private final SearchIndexingClient searchIndexingClient;
    private final SubscriptionService subscriptionService;
    private final UserServiceFeignClient userServiceClient;

    @Transactional
    public int archiveEndedTravels(LocalDate today) {
        List<Travel> endedTravels = travelRepository.findByStatusAndEndDateLessThanEqual(
                TravelStatus.PUBLISHED, today);
        for (Travel travel : endedTravels) {
            travel.setStatus(TravelStatus.ARCHIVED);
            travel.setUpdatedBy("system");
            Travel savedTravel = travelRepository.save(travel);
            travelEventOutboxService.enqueueUpsert(savedTravel);
            TravelIndexDocument document = travelIndexDocumentMapper.toDocument(savedTravel);
            searchIndexingClient.indexTravel(savedTravel.getId(), document);
        }
        return endedTravels.size();
    }

    @Transactional(readOnly = true)
    public PageResponse<TravelSummaryDto> getTravels(
            String q, TravelStatus status, LocalDate startDate, LocalDate endDate,
            TransportType transportType, int page, int size) {
        return getTravels(q, status, startDate, endDate, transportType,
                null, null, "date", page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<TravelSummaryDto> getTravels(
            String q,
            TravelStatus status,
            LocalDate startDate,
            LocalDate endDate,
            TransportType transportType,
            java.math.BigDecimal minPrice,
            java.math.BigDecimal maxPrice,
            String sort,
            int page,
            int size) {
        String currentUserId = getCurrentUserId();
        String currentRole = getCurrentRole();

        // Managers' "All" view shows every travel they own (drafts included).
        // Public browsing passes status=PUBLISHED explicitly and searches all published travels.
        if ("TRAVEL_MANAGER".equals(currentRole) && status == null) {
            List<UUID> ownedIds = travelRepository.findByCreatedBy(currentUserId).stream()
                    .map(Travel::getId)
                    .toList();
            if (ownedIds.isEmpty()) {
                return new PageResponse<>(List.of(), page, size, 0, 0);
            }
            return searchServiceClient.searchTravelsByIds(ownedIds, q, null, startDate, endDate,
                    transportType, minPrice, maxPrice, sort, page, size);
        }

        // Managers can browse published travels like travelers and filter their own private travels.
        if ("TRAVEL_MANAGER".equals(currentRole) && status != TravelStatus.PUBLISHED) {
            List<UUID> ownedIds = travelRepository.findByCreatedBy(currentUserId).stream()
                    .map(Travel::getId)
                    .toList();
            if (ownedIds.isEmpty()) {
                return new PageResponse<>(List.of(), page, size, 0, 0);
            }
            return searchServiceClient.searchTravelsByIds(ownedIds, q, status, startDate, endDate,
                    transportType, minPrice, maxPrice, sort, page, size);
        }

        // Travelers and managers browsing published travels see only published travels.
        if ("TRAVELER".equals(currentRole)) {
            status = TravelStatus.PUBLISHED;
        }

        return searchServiceClient.searchTravels(q, status, startDate, endDate,
                transportType, minPrice, maxPrice, sort, page, size);
    }

    @Transactional(readOnly = true)
    public List<TravelSuggestionDto> getSuggestions(String q) {
        return searchServiceClient.getSuggestions(q);
    }

    @Transactional(readOnly = true)
    public TravelDetailResponse getById(UUID id) {
        Travel travel = travelRepository.findDetailById(id)
                .orElseThrow(() -> ApiException.notFound("Travel not found"));
        checkTravelAccess(travel);
        return travelMapper.toDetailResponse(
                travel,
                mediaRepository.findByTravelIdOrderByIdAsc(travel.getId()));
    }

    @Transactional(readOnly = true)
    public List<UUID> getTravelIdsForInternal(String managerId) {
        return travelRepository.findByCreatedBy(managerId).stream().map(Travel::getId).toList();
    }

    @Transactional
    public void cleanupManagerTravels(UUID managerId, LocalDate today) {
        List<Travel> travels = travelRepository.findByCreatedBy(managerId.toString());
        boolean hasTravelInProgress = travels.stream()
                .anyMatch(travel -> travel.getStatus() == TravelStatus.PUBLISHED
                        && !today.isBefore(travel.getStartDate())
                        && !today.isAfter(travel.getEndDate()));
        if (hasTravelInProgress) {
            throw ApiException.conflict("Cannot delete an account while a travel is in progress");
        }

        for (Travel travel : travels) {
            if (travel.getStatus() == TravelStatus.DRAFT) {
                travelRepository.delete(travel);
                travelEventOutboxService.enqueueDelete(travel.getId());
                searchIndexingClient.deleteTravelFromIndex(travel.getId());
            } else if (travel.getStatus() == TravelStatus.PUBLISHED
                    && travel.getStartDate().isAfter(today)) {
                travel.setStatus(TravelStatus.CANCELLED);
                travel.setUpdatedBy("account-deletion");
                travelRepository.save(travel);
                travelEventOutboxService.enqueueUpsert(travel);
                subscriptionService.cancelAllForTravel(travel.getId(), "account-deletion");
                searchIndexingClient.indexTravel(travel.getId(), travelIndexDocumentMapper.toDocument(travel));
            }
        }
    }

    @Transactional(readOnly = true)
    public List<TravelIndexDocument> getAllIndexDocuments() {
        return travelRepository.findAll().stream()
                .map(travelIndexDocumentMapper::toDocument)
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean hasPublishedTravels(String managerId) {
        return travelRepository.existsByCreatedByAndStatus(managerId, TravelStatus.PUBLISHED);
    }

    @Transactional(readOnly = true)
    public ManagerStatsResponse getManagerStats(String managerId) {
        LocalDate today = LocalDate.now();
        return new ManagerStatsResponse(
                travelRepository.countByCreatedByAndStatus(managerId, TravelStatus.PUBLISHED),
                travelRepository.countCompletedByManager(managerId, TravelStatus.DRAFT,
                        TravelStatus.CANCELLED, today),
                subscriptionService.countDistinctTravelersServed(managerId, today),
                travelRepository.countByCreatedBy(managerId),
                travelRepository.countByCreatedByAndStatus(managerId, TravelStatus.CANCELLED));
    }

    @Transactional(readOnly = true)
    public List<TravelResponse> getManagerTravels(String managerId) {
        return travelRepository.findByCreatedBy(managerId).stream()
                .map(travelMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TravelSummaryDto> getTravelSummariesByIds(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        Map<UUID, Travel> travelsById = travelRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Travel::getId, travel -> travel));
        List<Travel> travels = ids.stream()
                .map(travelsById::get)
                .filter(java.util.Objects::nonNull)
                .toList();
        Map<UUID, Long> destinationCounts = destinationRepository.countByTravelIds(ids).stream()
                .collect(Collectors.toMap(
                        DestinationRepository.TravelCount::getTravelId,
                        DestinationRepository.TravelCount::getTotal));
        Map<UUID, String> mediaUrls = mediaRepository.findTravelMediaByTravelIds(ids).stream()
                .collect(Collectors.toMap(
                        MediaRepository.TravelMedia::getTravelId,
                        MediaRepository.TravelMedia::getMediaUrl,
                        (first, ignored) -> first));
        return ids.stream()
                .map(travelsById::get)
                .filter(Objects::nonNull)
                .map(travel -> new TravelSummaryDto(
                        travel.getId(),
                        travel.getTitle(),
                        travel.getStartDate(),
                        travel.getEndDate(),
                        travel.getBasePrice(),
                        travel.getDiscountPercent(),
                        travel.getStatus(),
                        destinationCounts.getOrDefault(travel.getId(), 0L),
                        mediaUrls.get(travel.getId())))
                .toList();
    }

    @Transactional
    public TravelResponse create(CreateTravelRequest request, String adminId) {
        if (!travelRepository.existsByCreatedBy(adminId)) {
            UserPaypalEmailResponse payoutProfile;
            try {
                payoutProfile = userServiceClient.getPaypalEmail(UUID.fromString(adminId));
            } catch (FeignException exception) {
                throw ApiException.serviceUnavailable(
                        "Unable to verify your PayPal payout email. Please try again.");
            }
            if (payoutProfile == null || payoutProfile.paypalEmail() == null
                    || payoutProfile.paypalEmail().isBlank()) {
                throw ApiException.preconditionRequired(
                        "Add a PayPal payout email before creating your first travel.");
            }
        }
        Travel travel = travelMapper.toEntity(request);
        travel.setStatus(TravelStatus.DRAFT);
        travel.setCreatedBy(adminId);
        Travel savedTravel = travelRepository.save(travel);
        travelEventOutboxService.enqueueUpsert(savedTravel);
        TravelIndexDocument document = travelIndexDocumentMapper.toDocument(savedTravel);
        searchIndexingClient.indexTravel(savedTravel.getId(), document);
        return travelMapper.toResponse(savedTravel);
    }

    @Transactional
    public TravelResponse update(String id, UpdateTravelRequest request, String adminId) {
        Travel travel = travelRepository.findById(UUID.fromString(id))
                .orElseThrow(() -> ApiException.notFound("Travel not found with id: " + id));
        checkTravelModification(travel);
        boolean datesChange =
                (request.startDate() != null && !request.startDate().equals(travel.getStartDate()))
                        || (request.endDate() != null && !request.endDate().equals(travel.getEndDate()));
        if (datesChange && subscriptionService.availability(travel.getId()).taken() > 0) {
            throw ApiException.conflict("Dates cannot change while there are active subscriptions");
        }
        travelMapper.updateEntity(travel, request);
        travel.setUpdatedBy(adminId);
        Travel updatedTravel = travelRepository.save(travel);
        travelEventOutboxService.enqueueUpsert(updatedTravel);
        TravelIndexDocument document = travelIndexDocumentMapper.toDocument(updatedTravel);
        searchIndexingClient.indexTravel(updatedTravel.getId(), document);
        return travelMapper.toResponse(updatedTravel);
    }

    @Transactional
    public String cancelTravel(String id, String adminId) {
        Travel travel = travelRepository.findById(UUID.fromString(id))
                .orElseThrow(() -> ApiException.notFound("Travel not found with id: " + id));
        checkTravelModification(travel);
        if (travel.getStatus() == TravelStatus.CANCELLED) {
            throw ApiException.badRequest("Travel is already cancelled");
        }
        if (travel.getStatus() != TravelStatus.PUBLISHED
                || !travel.getStatus().canMoveTo(TravelStatus.CANCELLED)) {
            throw ApiException.badRequest(
                    "Cannot move from " + travel.getStatus() + " to " + TravelStatus.CANCELLED);
        }
        travel.setStatus(TravelStatus.CANCELLED);
        travel.setUpdatedBy(adminId);
        travelRepository.save(travel);
        travelEventOutboxService.enqueueUpsert(travel);
        TravelIndexDocument document = travelIndexDocumentMapper.toDocument(travel);
        searchIndexingClient.indexTravel(travel.getId(), document);
        subscriptionService.cancelAllForTravel(travel.getId(), adminId);
        return "Travel canceled successfully";
    }

    @Transactional
    public DiscountResponse discountTravel(String id, String adminId, UpdateDiscountRequest request) {
        Travel travel = travelRepository.findById(UUID.fromString(id))
                .orElseThrow(() -> ApiException.notFound("Travel not found with id: " + id));
        checkTravelModification(travel);

        travel.setDiscountPercent(request.discountPercent());
        travel.setUpdatedBy(adminId);
        Travel updatedTravel = travelRepository.save(travel);
        travelEventOutboxService.enqueueUpsert(updatedTravel);
        TravelIndexDocument document = travelIndexDocumentMapper.toDocument(updatedTravel);
        searchIndexingClient.indexTravel(updatedTravel.getId(), document);
        return new DiscountResponse(updatedTravel.getBasePrice(), updatedTravel.getDiscountPercent(),
                updatedTravel.getFinalPrice());
    }

    @Transactional
    public void changeStatus(
            UUID id,
            String adminId,
            TravelStatus nextStatus) {

        Travel travel = travelRepository.findByIdForUpdate(id)
                .orElseThrow(() -> ApiException.notFound("Travel not found with id: " + id));
        checkTravelModification(travel);

        if (!travel.getStatus().canMoveTo(nextStatus)) {
            throw ApiException.badRequest(
                    "Cannot move from " + travel.getStatus() + " to " + nextStatus);
        }
        if (nextStatus == TravelStatus.PUBLISHED) {
            validateReadyToPublish(travel);
        }
        travel.setStatus(nextStatus);
        travel.setUpdatedBy(adminId);
        travelEventOutboxService.enqueueUpsert(travel);
        TravelIndexDocument document = travelIndexDocumentMapper.toDocument(travel);
        searchIndexingClient.indexTravel(travel.getId(), document);
        if (nextStatus == TravelStatus.CANCELLED) {
            subscriptionService.cancelAllForTravel(travel.getId(), adminId);
        }
    }

    private void validateReadyToPublish(Travel travel) {
        if (travel.getDestinations().isEmpty()) {
            throw ApiException.badRequest("Add at least one destination before publishing");
        }

        BigDecimal transportationTotal = travel.getTransportations().stream()
                .map(Transportation::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal accommodationTotal = travel.getDestinations().stream()
                .flatMap(d -> d.getAccommodations().stream())
                .map(Accommodation::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal includedActivitiesTotal = travel.getDestinations().stream()
                .flatMap(d -> d.getActivities().stream())
                .filter(a -> !a.isOptional())
                .map(Activity::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal includedCosts = transportationTotal
                .add(accommodationTotal)
                .add(includedActivitiesTotal);

        if (includedCosts.compareTo(travel.getFinalPrice()) > 0) {
            throw ApiException.conflict("Included costs (" + includedCosts
                    + ") exceed the selling price (" + travel.getFinalPrice() + ")");
        }
    }

    @Transactional
    public void deleteTravel(UUID id) {
        Travel travel = travelRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Travel not found with id: " + id));
        checkTravelModification(travel);

        if (travel.getStatus() != TravelStatus.DRAFT) {
            throw ApiException.forbidden(
                    "Only draft travels can be deleted");
        }

        travelRepository.delete(travel);
        travelEventOutboxService.enqueueDelete(id);
        searchIndexingClient.deleteTravelFromIndex(id);
    }

    /* ----------------------------- ownership helpers ----------------------------- */

    private String getCurrentUserId() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw ApiException.unauthorized("Authentication required");
        }
        return authentication.getName();
    }

    private String getCurrentRole() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw ApiException.unauthorized("Authentication required");
        }
        return authentication.getAuthorities().stream()
                .map(a -> a.getAuthority())
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring(5))
                .findFirst()
                .orElseThrow(() -> ApiException.forbidden("User role is missing"));
    }

    private void checkTravelAccess(Travel travel) {
        String role = getCurrentRole();
        String userId = getCurrentUserId();

        if ("ADMIN".equals(role)) {
            return;
        }
        if ("TRAVEL_MANAGER".equals(role)) {
            if (userId.equals(travel.getCreatedBy())) {
                return;
            }
        }
        if (travel.getStatus() == TravelStatus.ARCHIVED
                && subscriptionRepository.findByTravel_IdAndTravelerIdAndStatus(
                        travel.getId(), userId, SubscriptionStatus.CONFIRMED).isPresent()) {
            return;
        }
        // Travelers and managers can access published travels; managers also retain access to their own.
        if (travel.getStatus() != TravelStatus.PUBLISHED) {
            throw ApiException.forbidden("Travel is not publicly available");
        }
    }

    private void checkTravelModification(Travel travel) {
        String role = getCurrentRole();
        String userId = getCurrentUserId();

        if ("ADMIN".equals(role)) {
            return;
        }
        if ("TRAVEL_MANAGER".equals(role)) {
            if (!userId.equals(travel.getCreatedBy())) {
                throw ApiException.forbidden("You can only modify your own travels");
            }
            return;
        }
        throw ApiException.forbidden("Travelers cannot modify travels");
    }
}
