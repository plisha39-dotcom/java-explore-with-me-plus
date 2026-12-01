package ewm.service;

import ewm.dto.EventRequestStatusUpdateRequest;
import ewm.dto.EventRequestStatusUpdateResult;
import ewm.dto.ParticipationRequestDto;
import ewm.exception.BadRequestException;
import ewm.exception.ConflictException;
import ewm.exception.NotFoundException;
import ewm.mapper.RequestMapper;
import ewm.model.Event;
import ewm.model.EventState;
import ewm.model.ParticipationRequest;
import ewm.model.RequestStatus;
import ewm.model.User;
import ewm.repository.EventRepository;
import ewm.repository.RequestRepository;
import ewm.repository.UserRepository;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@AllArgsConstructor
@Transactional
public class RequestService {
    private final RequestRepository requestRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;

    public ParticipationRequestDto createRequest(Long userId, Long eventId) {
        User requester = userRepository.findById(userId)
                                       .orElseThrow(() -> new NotFoundException("User with id=" + userId + "was not found"));
        Event event = eventRepository.findById(eventId)
                                     .orElseThrow(() -> new NotFoundException("Event with id=" + eventId + "was not found"));
        if (requestRepository.existsByRequesterIdAndEventId(userId, eventId)) {
            throw new ConflictException("The user has already applied for the event");
        }
        if (Objects.equals(event.getInitiator().getId(), requester.getId())) {
            throw new ConflictException("The user cannot apply for their own event");
        }
        if (event.getState() != EventState.PUBLISHED) {
            throw new ConflictException("Event with id=" + eventId + " was not found");
        }
        int limit = event.getParticipantLimit();
        long confirmedCount = requestRepository.countByEventIdAndStatus(eventId, RequestStatus.CONFIRMED);
        if (limit != 0 && confirmedCount >= limit) {
            throw new ConflictException("The limit of participants has been reached");
        }

        RequestStatus status = (limit == 0 || !event.isRequestModeration())
                ? RequestStatus.CONFIRMED
                : RequestStatus.PENDING;

        ParticipationRequest request = ParticipationRequest.builder()
                                                           .event(event)
                                                           .requester(requester)
                                                           .created(LocalDateTime.now())
                                                           .status(status)
                                                           .build();

        return RequestMapper.toDto(requestRepository.save(request));
    }

    @Transactional(readOnly = true)
    public List<ParticipationRequestDto> getUserRequests(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new NotFoundException("User with id=" + userId + "was not found");
        }

        List<ParticipationRequest> requests = requestRepository.findByRequesterId(userId);

        return requests.stream()
                       .map(RequestMapper::toDto)
                       .toList();
    }

    @Transactional
    public ParticipationRequestDto cancelRequest(Long userId, Long requestId) {
        ParticipationRequest request = requestRepository.findById(requestId)
                                                        .orElseThrow(() -> new NotFoundException("Request with id=" + requestId + " was not found"));
        if (!Objects.equals(userId, request.getRequester().getId())) {
            throw new NotFoundException("Request with id=" + requestId + " is not allowed");
        }

        request.setStatus(RequestStatus.CANCELED);

        return RequestMapper.toDto(request);
    }

    @Transactional(readOnly = true)
    public List<ParticipationRequestDto> getEventRequests(
            Long userId, Long eventId) {
        Event event = eventRepository.findById(eventId)
                                     .orElseThrow(() -> new NotFoundException("Event with id=" + eventId + "was not found"));
        if (!event.getInitiator().getId().equals(userId)) {
            throw new ConflictException("The user is not the initiator of the event");
        }

        List<ParticipationRequest> requests = requestRepository.findByEventId(eventId);

        return requests.stream()
                       .map(RequestMapper::toDto)
                       .toList();
    }

    @Transactional
    public EventRequestStatusUpdateResult updateRequestStatus(
            Long userId,
            Long eventId,
            EventRequestStatusUpdateRequest updateRequest) {
        Event event = eventRepository.findById(eventId)
                                     .orElseThrow(() -> new NotFoundException("Event with id=" + eventId + "was not found"));
        if (!event.getInitiator().getId().equals(userId)) {
            throw new ConflictException("The user is not the initiator of the event");
        }
        if (!(updateRequest.getStatus() == RequestStatus.CONFIRMED
                || updateRequest.getStatus() == RequestStatus.REJECTED)) {
            throw new BadRequestException("Status must be either CONFIRMED or REJECTED");
        }

        Set<Long> uniqueIds = new LinkedHashSet<>(updateRequest.getRequestIds());

        List<ParticipationRequest> requests =
                requestRepository.findAllById(uniqueIds);

        boolean hasWrongEvent = requests.stream()
                                        .anyMatch(r -> !r.getEvent().getId().equals(eventId));

        boolean hasInvalidStatus = requests.stream()
                                           .anyMatch(r -> r.getStatus() != RequestStatus.PENDING);

        if (hasWrongEvent) {
            throw new NotFoundException(
                    "One or more applications are not related to the event " + eventId
            );
        }

        if (hasInvalidStatus) {
            throw new ConflictException(
                    "Request must have status PENDING"
            );
        }

        if (requests.size() != uniqueIds.size()) {
            throw new NotFoundException("Не все заявки были найдены");
        }

        EventRequestStatusUpdateResult result = new EventRequestStatusUpdateResult();

        List<ParticipationRequestDto> confirmedDtoRequests = new ArrayList<>();
        List<ParticipationRequestDto> rejectedDtoRequests = new ArrayList<>();

        if (updateRequest.getStatus() == RequestStatus.REJECTED) {
            requests.forEach(r -> r.setStatus(RequestStatus.REJECTED));
            rejectedDtoRequests = requests.stream()
                                          .map(RequestMapper::toDto)
                                          .toList();
        } else {
            long limit = event.getParticipantLimit();
            long acceptedRequests = requestRepository.countByEventIdAndStatus(eventId, RequestStatus.CONFIRMED);

            if (limit == 0) {
                requests.forEach(r -> r.setStatus(RequestStatus.CONFIRMED));
                confirmedDtoRequests = requests.stream()
                                               .map(RequestMapper::toDto)
                                               .toList();
            } else {

                if (acceptedRequests >= limit) {
                    throw new ConflictException("The limit of participants has been reached");
                }

                for (ParticipationRequest request : requests) {
                    if (limit > acceptedRequests) {
                        request.setStatus(RequestStatus.CONFIRMED);
                        confirmedDtoRequests.add(RequestMapper.toDto(request));
                        acceptedRequests++;
                    } else {
                        break;
                    }
                }

                if (acceptedRequests >= limit) {
                    List<ParticipationRequest> pendingRequests =
                            requestRepository.findByEventIdAndStatus(eventId, RequestStatus.PENDING);
                    pendingRequests.forEach(r -> r.setStatus(RequestStatus.REJECTED));
                    rejectedDtoRequests = pendingRequests.stream()
                                                         .map(RequestMapper::toDto)
                                                         .toList();
                }
            }
        }

        result.setConfirmedRequests(confirmedDtoRequests);
        result.setRejectedRequests(rejectedDtoRequests);

        return result;
    }
}
