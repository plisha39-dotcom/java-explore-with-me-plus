package ewm.service;

import ewm.dto.EventRequestStatusUpdateRequest;
import ewm.dto.EventRequestStatusUpdateResult;
import ewm.dto.ParticipationRequestDto;
import ewm.exception.NotFoundException;
import ewm.exception.ConflictException;
import ewm.model.User;
import ewm.model.Event;
import ewm.model.ParticipationRequest;
import ewm.model.RequestStatus;
import ewm.model.EventState;
import ewm.repository.EventRepository;
import ewm.repository.RequestRepository;
import ewm.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.anyLong;
import static org.mockito.Mockito.eq;

@ExtendWith(MockitoExtension.class)
class RequestServiceTest {

    @Mock
    private RequestRepository requestRepository;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private RequestService requestService;

    @Test
    void updateRequestStatus_shouldRejectPendingRequests() {
        long userId = 1L;
        long eventId = 10L;

        User user1 = new User();
        user1.setId(userId);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");
        User user2 = new User();
        user2.setId(userId + 1);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");
        User user3 = new User();
        user3.setId(userId + 2);
        user3.setEmail("test3@testmail.com");
        user3.setName("Test Name3");
        Event event = Event.builder()
                .id(eventId)
                .initiator(user1)
                .build();

        ParticipationRequest request1 = ParticipationRequest.builder()
                .id(100L)
                .event(event)
                .requester(user2)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        ParticipationRequest request2 = ParticipationRequest.builder()
                .id(101L)
                .event(event)
                .requester(user3)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        List<ParticipationRequest> requests = List.of(request1, request2);

        when(requestRepository.findAllById(anySet()))
                .thenReturn(requests);

        EventRequestStatusUpdateRequest updateRequest = new EventRequestStatusUpdateRequest();
        updateRequest.setRequestIds(List.of(100L, 101L));
        updateRequest.setStatus(RequestStatus.REJECTED);

        EventRequestStatusUpdateResult result = requestService.updateRequestStatus(userId, eventId, updateRequest);

        assertEquals(RequestStatus.REJECTED, request1.getStatus());
        assertEquals(2, result.getRejectedRequests().size());
        assertTrue(result.getConfirmedRequests().isEmpty());
    }

    @Test
    void updateRequestStatus_shouldConfirmUntilLimitAndRejectRemaining() {
        long userId = 1L;
        long eventId = 10L;

        User user1 = new User();
        user1.setId(userId);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");
        User user2 = new User();
        user2.setId(userId + 1);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");
        User user3 = new User();
        user3.setId(userId + 2);
        user3.setEmail("test3@testmail.com");
        user3.setName("Test Name3");
        User user4 = new User();
        user4.setId(userId + 3);
        user4.setEmail("test4@testmail.com");
        user4.setName("Test Name4");

        Event event = Event.builder()
                .id(eventId)
                .initiator(user1)
                .participantLimit(3)
                .build();

        ParticipationRequest request1 = ParticipationRequest.builder()
                .id(100L)
                .event(event)
                .requester(user2)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        ParticipationRequest request2 = ParticipationRequest.builder()
                .id(101L)
                .event(event)
                .requester(user3)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        ParticipationRequest request3 = ParticipationRequest.builder()
                .id(102L)
                .event(event)
                .requester(user4)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        when(requestRepository.countByEventIdAndStatus(eventId, RequestStatus.CONFIRMED))
                .thenReturn(1L);

        when(requestRepository.findByEventIdAndStatus(eventId, RequestStatus.PENDING))
                .thenReturn(List.of(request3));

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        List<ParticipationRequest> requests = List.of(request1, request2, request3);

        when(requestRepository.findAllById(anySet()))
                .thenReturn(requests);

        EventRequestStatusUpdateRequest updateRequest = new EventRequestStatusUpdateRequest();
        updateRequest.setRequestIds(List.of(100L, 101L, 102L));
        updateRequest.setStatus(RequestStatus.CONFIRMED);

        EventRequestStatusUpdateResult result = requestService.updateRequestStatus(userId, eventId, updateRequest);

        assertEquals(2, result.getConfirmedRequests().size());
        assertEquals(1, result.getRejectedRequests().size());
        assertEquals(RequestStatus.CONFIRMED, request1.getStatus());
        assertEquals(RequestStatus.CONFIRMED, request2.getStatus());
        assertEquals(RequestStatus.REJECTED, request3.getStatus());
    }

    @Test
    void updateRequestStatus_shouldThrowWhenParticipantLimitReached() {
        Long creatorId = 1L;
        long userId = 2L;
        long eventId = 10L;

        User user1 = new User();
        user1.setId(creatorId);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");
        User user2 = new User();
        user2.setId(userId);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");

        Event event = Event.builder()
                .id(eventId)
                .initiator(user1)
                .participantLimit(3)
                .build();

        ParticipationRequest request = ParticipationRequest.builder()
                .id(100L)
                .event(event)
                .requester(user2)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        when(requestRepository.findAllById(anySet()))
                .thenReturn(List.of(request));

        when(requestRepository.countByEventIdAndStatus(eventId, RequestStatus.CONFIRMED))
                .thenReturn(3L);

        EventRequestStatusUpdateRequest updateRequest = new EventRequestStatusUpdateRequest();
        updateRequest.setRequestIds(List.of(100L));
        updateRequest.setStatus(RequestStatus.CONFIRMED);

        assertThrows(ConflictException.class,
                () -> requestService.updateRequestStatus(creatorId, eventId, updateRequest));
        assertEquals(RequestStatus.PENDING, request.getStatus());
    }

    @Test
    void updateRequestStatus_shouldThrowWhenUserNotOrganizer() {
        long userId1 = 1L;
        long userId2 = 2L;
        long eventId = 10L;

        User user1 = new User();
        user1.setId(userId1);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");

        Event event = Event.builder()
                .id(eventId)
                .initiator(user1)
                .participantLimit(3)
                .build();

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        EventRequestStatusUpdateRequest updateRequest = new EventRequestStatusUpdateRequest();
        updateRequest.setRequestIds(List.of(100L));
        updateRequest.setStatus(RequestStatus.CONFIRMED);

        assertThrows(ConflictException.class,
                () -> requestService.updateRequestStatus(userId2, eventId, updateRequest));
        verifyNoInteractions(requestRepository);
    }

    @Test
    void updateRequestStatus_shouldThrowWhenEventNotFound() {
        long userId = 1L;
        long eventId = 10L;

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.empty());

        EventRequestStatusUpdateRequest updateRequest = new EventRequestStatusUpdateRequest();
        updateRequest.setRequestIds(List.of(100L));
        updateRequest.setStatus(RequestStatus.CONFIRMED);

        assertThrows(NotFoundException.class,
                () -> requestService.updateRequestStatus(userId, eventId, updateRequest));
        verifyNoInteractions(requestRepository);
    }

    @Test
    void updateRequestStatus_shouldThrowWhenRequestAlreadyProcessed() {
        Long creatorId = 1L;
        long userId = 2L;
        long eventId = 10L;

        User creator = new User();
        creator.setId(creatorId);
        creator.setEmail("test@testmail.com");
        creator.setName("Test Name");
        User user = new User();
        user.setId(userId);
        user.setEmail("test2@testmail.com");
        user.setName("Test Name2");

        Event event = Event.builder()
                .id(eventId)
                .initiator(creator)
                .participantLimit(3)
                .build();

        ParticipationRequest request = ParticipationRequest.builder()
                .id(100L)
                .event(event)
                .requester(user)
                .status(RequestStatus.CONFIRMED)
                .created(LocalDateTime.now())
                .build();

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        when(requestRepository.findAllById(anySet()))
                .thenReturn(List.of(request));

        EventRequestStatusUpdateRequest updateRequest = new EventRequestStatusUpdateRequest();
        updateRequest.setRequestIds(List.of(100L));
        updateRequest.setStatus(RequestStatus.REJECTED);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> requestService.updateRequestStatus(creatorId, eventId, updateRequest)
        );

        assertEquals("Request must have status PENDING", exception.getMessage());

        assertEquals(RequestStatus.CONFIRMED, request.getStatus());
    }

    @Test
    void updateRequestStatus_shouldThrowWhenRequestBelongsToAnotherEvent() {
        long userId1 = 1L;
        long userId2 = 2L;
        long eventId1 = 10L;
        long eventId2 = 20L;

        User user1 = new User();
        user1.setId(userId1);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");

        User user2 = new User();
        user2.setId(userId2);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");

        Event event1 = Event.builder()
                .id(eventId1)
                .initiator(user1)
                .participantLimit(3)
                .build();

        Event event2 = Event.builder()
                .id(eventId2)
                .initiator(user2)
                .participantLimit(3)
                .build();

        ParticipationRequest request = ParticipationRequest.builder()
                .id(100L)
                .event(event2)
                .requester(user1)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        when(eventRepository.findById(eventId1))
                .thenReturn(Optional.of(event1));

        when(requestRepository.findAllById(anySet()))
                .thenReturn(List.of(request));

        EventRequestStatusUpdateRequest updateRequest = new EventRequestStatusUpdateRequest();
        updateRequest.setRequestIds(List.of(100L));
        updateRequest.setStatus(RequestStatus.CONFIRMED);

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> requestService.updateRequestStatus(userId1, eventId1, updateRequest)
        );

        assertEquals("One or more applications are not related to the event 10", exception.getMessage());

        assertEquals(RequestStatus.PENDING, request.getStatus());
    }

    @Test
    void updateRequestStatus_shouldConfirmWhenParticipantLimitIsZero() {
        long userId = 1L;
        long eventId = 10L;

        User user1 = new User();
        user1.setId(userId);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");
        User user2 = new User();
        user2.setId(userId + 1);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");
        User user3 = new User();
        user3.setId(userId + 2);
        user3.setEmail("test3@testmail.com");
        user3.setName("Test Name3");
        Event event = Event.builder()
                .id(eventId)
                .initiator(user1)
                .participantLimit(0)
                .build();

        ParticipationRequest request1 = ParticipationRequest.builder()
                .id(100L)
                .event(event)
                .requester(user2)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        ParticipationRequest request2 = ParticipationRequest.builder()
                .id(101L)
                .event(event)
                .requester(user3)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        List<ParticipationRequest> requests = List.of(request1, request2);

        when(requestRepository.findAllById(anySet()))
                .thenReturn(requests);

        EventRequestStatusUpdateRequest updateRequest = new EventRequestStatusUpdateRequest();
        updateRequest.setRequestIds(List.of(100L, 101L));
        updateRequest.setStatus(RequestStatus.CONFIRMED);

        EventRequestStatusUpdateResult result = requestService.updateRequestStatus(userId, eventId, updateRequest);

        assertEquals(2, result.getConfirmedRequests().size());
        assertTrue(result.getRejectedRequests().isEmpty());
        assertEquals(RequestStatus.CONFIRMED, request1.getStatus());
        assertEquals(RequestStatus.CONFIRMED, request2.getStatus());

        verify(requestRepository, never())
                .findByEventIdAndStatus(eventId, RequestStatus.PENDING);
    }

    @Test
    void createRequest_shouldCreateConfirmedRequestWhenLimitIsZero() {
        Long userId1 = 1L;
        Long userId2 = 2L;
        Long eventId = 10L;

        User user1 = new User();
        user1.setId(userId1);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");
        User user2 = new User();
        user2.setId(userId2);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");

        Event event = Event.builder()
                .id(eventId)
                .initiator(user1)
                .participantLimit(0)
                .state(EventState.PUBLISHED)
                .build();

        when(userRepository.findById(userId2))
                .thenReturn(Optional.of(user2));

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        when(requestRepository.existsByRequesterIdAndEventId(userId2, eventId))
                .thenReturn(false);

        when(requestRepository.save(any(ParticipationRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ParticipationRequestDto result =
                requestService.createRequest(userId2, eventId);

        verify(requestRepository, times(1))
                .save(any(ParticipationRequest.class));
        assertEquals(userId2, result.getRequester());
        assertEquals(RequestStatus.CONFIRMED, result.getStatus());
        assertEquals(eventId, result.getEvent());
        assertNotNull(result.getCreated());
    }

    @Test
    void createRequest_shouldThrowWhenRequestAlreadyExists() {
        Long userId1 = 1L;
        Long userId2 = 2L;
        Long eventId = 10L;

        User user1 = new User();
        user1.setId(userId1);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");
        User user2 = new User();
        user2.setId(userId2);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");

        Event event = Event.builder()
                .id(eventId)
                .initiator(user1)
                .participantLimit(0)
                .state(EventState.PUBLISHED)
                .build();

        when(userRepository.findById(userId2))
                .thenReturn(Optional.of(user2));

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        when(requestRepository.existsByRequesterIdAndEventId(userId2, eventId))
                .thenReturn(true);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> requestService.createRequest(userId2, eventId)
        );

        assertEquals("The user has already applied for the event",
                exception.getMessage());

        verify(requestRepository, never())
                .save(any(ParticipationRequest.class));
    }

    @Test
    void createRequest_shouldThrowWhenUserIsEventInitiator() {
        Long userId = 1L;
        Long eventId = 10L;

        User user = new User();
        user.setId(userId);
        user.setEmail("test@testmail.com");
        user.setName("Test Name");

        Event event = Event.builder()
                .id(eventId)
                .initiator(user)
                .participantLimit(0)
                .state(EventState.PUBLISHED)
                .build();

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        when(requestRepository.existsByRequesterIdAndEventId(userId, eventId))
                .thenReturn(false);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> requestService.createRequest(userId, eventId)
        );

        assertEquals("The user cannot apply for their own event",
                exception.getMessage());

        verify(requestRepository, never())
                .save(any(ParticipationRequest.class));
    }

    @Test
    void createRequest_shouldThrowWhenEventNotPublished() {
        Long userId1 = 1L;
        Long userId2 = 2L;
        Long eventId = 10L;

        User user1 = new User();
        user1.setId(userId1);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");
        User user2 = new User();
        user2.setId(userId2);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");

        Event event = Event.builder()
                .id(eventId)
                .initiator(user1)
                .participantLimit(0)
                .state(EventState.PENDING)
                .build();

        when(userRepository.findById(userId2))
                .thenReturn(Optional.of(user2));

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        when(requestRepository.existsByRequesterIdAndEventId(userId2, eventId))
                .thenReturn(false);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> requestService.createRequest(userId2, eventId)
        );

        assertEquals("Event with id=" + eventId + " was not found",
                exception.getMessage());

        verify(requestRepository, never())
                .save(any(ParticipationRequest.class));
    }

    @Test
    void createRequest_shouldThrowWhenParticipantLimitReached() {
        Long userId1 = 1L;
        Long userId2 = 2L;
        Long eventId = 10L;

        User user1 = new User();
        user1.setId(userId1);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");
        User user2 = new User();
        user2.setId(userId2);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");

        Event event = Event.builder()
                .id(eventId)
                .initiator(user1)
                .participantLimit(3)
                .state(EventState.PUBLISHED)
                .build();

        when(userRepository.findById(userId2))
                .thenReturn(Optional.of(user2));

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        when(requestRepository.existsByRequesterIdAndEventId(userId2, eventId))
                .thenReturn(false);

        when(requestRepository.countByEventIdAndStatus(anyLong(), eq(RequestStatus.CONFIRMED)))
                .thenReturn(3L);

        ConflictException exception = assertThrows(ConflictException.class,
                () -> requestService.createRequest(userId2, eventId));

        assertEquals("The limit of participants has been reached",
                exception.getMessage());

        verify(requestRepository, never())
                .save(any(ParticipationRequest.class));
    }

    @Test
    void createRequest_shouldCreatePendingRequestWhenModerationEnabled() {
        Long userId1 = 1L;
        Long userId2 = 2L;
        Long eventId = 10L;

        User user1 = new User();
        user1.setId(userId1);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");
        User user2 = new User();
        user2.setId(userId2);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");

        Event event = Event.builder()
                .id(eventId)
                .initiator(user1)
                .participantLimit(3)
                .state(EventState.PUBLISHED)
                .requestModeration(true)
                .build();

        when(userRepository.findById(userId2))
                .thenReturn(Optional.of(user2));

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        when(requestRepository.existsByRequesterIdAndEventId(userId2, eventId))
                .thenReturn(false);

        when(requestRepository.countByEventIdAndStatus(anyLong(), eq(RequestStatus.CONFIRMED)))
                .thenReturn(2L);

        when(requestRepository.save(any(ParticipationRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ParticipationRequestDto result =
                requestService.createRequest(userId2, eventId);

        verify(requestRepository, times(1))
                .save(any(ParticipationRequest.class));
        assertEquals(userId2, result.getRequester());
        assertEquals(RequestStatus.PENDING, result.getStatus());
        assertEquals(eventId, result.getEvent());
        assertNotNull(result.getCreated());
    }

    @Test
    void createRequest_shouldConfirmWhenModerationDisabled() {
        Long userId1 = 1L;
        Long userId2 = 2L;
        Long eventId = 10L;

        User user1 = new User();
        user1.setId(userId1);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");
        User user2 = new User();
        user2.setId(userId2);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");

        Event event = Event.builder()
                .id(eventId)
                .initiator(user1)
                .participantLimit(3)
                .state(EventState.PUBLISHED)
                .requestModeration(false)
                .build();

        when(userRepository.findById(userId2))
                .thenReturn(Optional.of(user2));

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        when(requestRepository.existsByRequesterIdAndEventId(userId2, eventId))
                .thenReturn(false);

        when(requestRepository.countByEventIdAndStatus(anyLong(), eq(RequestStatus.CONFIRMED)))
                .thenReturn(2L);

        when(requestRepository.save(any(ParticipationRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ParticipationRequestDto result =
                requestService.createRequest(userId2, eventId);

        verify(requestRepository, times(1))
                .save(any(ParticipationRequest.class));
        assertEquals(userId2, result.getRequester());
        assertEquals(RequestStatus.CONFIRMED, result.getStatus());
        assertEquals(eventId, result.getEvent());
        assertNotNull(result.getCreated());
    }

    @Test
    void cancelRequest_shouldCancelOwnRequest() {
        long userId1 = 1L;
        long userId2 = 2L;
        long eventId = 10L;

        User user1 = new User();
        user1.setId(userId1);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");
        User user2 = new User();
        user2.setId(userId2);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");

        Event event = Event.builder()
                .id(eventId)
                .initiator(user1)
                .build();

        ParticipationRequest request = ParticipationRequest.builder()
                .id(100L)
                .event(event)
                .requester(user2)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        when(requestRepository.findById(100L))
                .thenReturn(Optional.of(request));

        ParticipationRequestDto result = requestService.cancelRequest(userId2, 100L);

        assertEquals(RequestStatus.CANCELED, request.getStatus());
        assertEquals(100L, result.getId());
        assertEquals(userId2, result.getRequester());

        verify(requestRepository, never())
                .save(any(ParticipationRequest.class));
    }

    @Test
    void cancelRequest_shouldThrowWhenNotOwner() {
        long userId1 = 1L;
        long userId2 = 2L;
        long userId3 = 3L;
        long eventId = 10L;

        User user1 = new User();
        user1.setId(userId1);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");
        User user2 = new User();
        user2.setId(userId2);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");

        Event event = Event.builder()
                .id(eventId)
                .initiator(user1)
                .build();

        ParticipationRequest request = ParticipationRequest.builder()
                .id(100L)
                .event(event)
                .requester(user2)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        when(requestRepository.findById(100L))
                .thenReturn(Optional.of(request));

        NotFoundException exception = assertThrows(NotFoundException.class,
                () -> requestService.cancelRequest(userId3, 100L));

        assertEquals("Request with id=" + 100L + " is not allowed", exception.getMessage());
        assertEquals(RequestStatus.PENDING, request.getStatus());
        verify(requestRepository, never())
                .save(any(ParticipationRequest.class));
    }

    @Test
    void getUserRequests_shouldReturnUserRequests() {
        long userId1 = 1L;
        long userId2 = 2L;
        long eventId1 = 10L;
        long eventId2 = 20L;

        User user1 = new User();
        user1.setId(userId1);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");
        User user2 = new User();
        user2.setId(userId2);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");

        Event event1 = Event.builder()
                .id(eventId1)
                .initiator(user1)
                .build();

        Event event2 = Event.builder()
                .id(eventId2)
                .initiator(user1)
                .build();

        ParticipationRequest request1 = ParticipationRequest.builder()
                .id(100L)
                .event(event1)
                .requester(user2)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        ParticipationRequest request2 = ParticipationRequest.builder()
                .id(200L)
                .event(event2)
                .requester(user2)
                .status(RequestStatus.CANCELED)
                .created(LocalDateTime.now())
                .build();

        when(userRepository.existsById(userId2))
                .thenReturn(true);

        when(requestRepository.findByRequesterId(userId2))
                .thenReturn(List.of(request1, request2));

        List<ParticipationRequestDto> results = requestService.getUserRequests(userId2);

        assertEquals(2, results.size());
        assertEquals(100L, results.getFirst().getId());
        assertEquals(200L, results.getLast().getId());
    }

    @Test
    void getEventRequests_shouldReturnEventRequests() {
        long userId = 1L;
        long eventId = 10L;

        User user1 = new User();
        user1.setId(userId);
        user1.setEmail("test@testmail.com");
        user1.setName("Test Name");
        User user2 = new User();
        user2.setId(userId + 1);
        user2.setEmail("test2@testmail.com");
        user2.setName("Test Name2");
        User user3 = new User();
        user3.setId(userId + 2);
        user3.setEmail("test3@testmail.com");
        user3.setName("Test Name3");
        Event event = Event.builder()
                .id(eventId)
                .initiator(user1)
                .build();

        ParticipationRequest request1 = ParticipationRequest.builder()
                .id(100L)
                .event(event)
                .requester(user2)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        ParticipationRequest request2 = ParticipationRequest.builder()
                .id(101L)
                .event(event)
                .requester(user3)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        when(eventRepository.findById(eventId))
                .thenReturn(Optional.of(event));

        when(requestRepository.findByEventId(eventId))
                .thenReturn(List.of(request1, request2));

            List<ParticipationRequestDto> results = requestService.getEventRequests(userId, eventId);

        assertEquals(2, results.size());
        assertEquals(100L, results.getFirst().getId());
        assertEquals(101L, results.getLast().getId());
    }
}