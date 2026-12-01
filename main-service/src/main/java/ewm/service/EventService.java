package ewm.service;

import client.StatClient;
import ewm.dto.*;
import ewm.exception.BadRequestException;
import ewm.exception.ConflictException;
import ewm.exception.NotFoundException;
import ewm.mapper.EventMapper;
import ewm.model.*;
import ewm.repository.CategoryRepository;
import ewm.repository.EventRepository;
import ewm.repository.ParticipationRequestRepository;
import ewm.repository.UserRepository;
import ewm.specification.EventSpecifications;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.stats.dto.EndpointHit;
import ru.practicum.stats.dto.ViewStats;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EventService {
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final StatClient statClient;
    private final ParticipationRequestRepository participationRequestRepository;

    @Transactional
    public EventFullDto create(Long userId, NewEventDto newEventDto) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Пользователь с ID: " + userId + " не найден"));
        Category category = categoryRepository.findById(newEventDto.getCategory())
                .orElseThrow(() -> new NotFoundException("Категория не найдена"));
        if (newEventDto.getEventDate().isBefore(LocalDateTime.now().plusHours(2))) {
            throw new BadRequestException("Неверная дата события");
        }
        Event event = EventMapper.toEntity(newEventDto, user, category);
        event.setCreatedOn(LocalDateTime.now());
        Event savedEvent = eventRepository.save(event);
        return EventMapper.toFullDto(savedEvent, 0L, 0L);
    }

    @Transactional(readOnly = true)
    public List<EventShortDto> findAllByUser(Long userId, int from, int size) {
        userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Пользователь с ID: " + userId + " не найден"));
        Pageable pageable = PageRequest.of(from / size, size);
        List<Event> events = eventRepository.findAllByInitiator_Id(userId, pageable);
        return events.stream()
                .map(event -> EventMapper.toShortDto(event, 0L, 0L))
                .toList();
    }

    @Transactional(readOnly = true)
    public EventFullDto findUserEvent(Long userId, Long eventId) {
        Event event = eventRepository.findByIdAndInitiator_Id(eventId, userId)
                .orElseThrow(() -> new NotFoundException("Событие с ID: " + eventId + " не найдено"));
        return EventMapper.toFullDto(event, 0L, 0L);
    }

    @Transactional
    public EventFullDto update(Long userId, Long eventId, UpdateEventUserRequest updateEventUserRequest) {
        Event event = eventRepository.findByIdAndInitiator_Id(eventId, userId)
                .orElseThrow(() -> new NotFoundException("Событие с ID: " + eventId + " не найдено"));
        if (event.getState() != EventState.PENDING && event.getState() != EventState.CANCELED) {
            throw new ConflictException("Изменить можно только со статусом PENDING или CANCELED");
        }
        if (updateEventUserRequest.getCategory() != null) {
            Category category = categoryRepository.findById(updateEventUserRequest.getCategory())
                    .orElseThrow(() -> new NotFoundException("Категория не найдена"));
            event.setCategory(category);
        }
        if (updateEventUserRequest.getEventDate() != null) {
            if (updateEventUserRequest.getEventDate().isBefore(LocalDateTime.now().plusHours(2))) {
                throw new BadRequestException("Неверная дата события");
            }
            event.setEventDate(updateEventUserRequest.getEventDate());
        }
        if (updateEventUserRequest.getStateAction() != null) {
            event.setState(switch (updateEventUserRequest.getStateAction()) {
                case SEND_TO_REVIEW -> EventState.PENDING;
                case CANCEL_REVIEW -> EventState.CANCELED;
            });
        }
        EventMapper.applyUserUpdate(event, updateEventUserRequest);
        Event savedEvent = eventRepository.save(event);
        return EventMapper.toFullDto(savedEvent, 0L, 0L);

    }

    @Transactional
    public EventFullDto adminUpdate(Long eventId, UpdateEventAdminRequest updateEventAdminRequest) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Событие с ID: " + eventId + " не найдено"));
        if (updateEventAdminRequest.getCategory() != null) {
            Category category = categoryRepository.findById(updateEventAdminRequest.getCategory())
                    .orElseThrow(() -> new NotFoundException("Категория не найдена"));
            event.setCategory(category);
        }
        if (updateEventAdminRequest.getEventDate() != null) {
            if (updateEventAdminRequest.getEventDate().isBefore(LocalDateTime.now().plusHours(2))) {
                throw new BadRequestException("Неверная дата события");
            }
            event.setEventDate(updateEventAdminRequest.getEventDate());
        }
        EventMapper.applyAdminUpdate(event, updateEventAdminRequest);
        if (updateEventAdminRequest.getStateAction() != null) {
            switch (updateEventAdminRequest.getStateAction()) {
                case PUBLISH_EVENT -> {
                    if (event.getState() != EventState.PENDING) {
                        throw new ConflictException("Нельзя изменить опубликованное событие");
                    }
                    if (event.getEventDate().isBefore(LocalDateTime.now().plusHours(1))) {
                        throw new ConflictException("Дата начала события должна быть не ранее чем через час");
                    }
                    event.setState(EventState.PUBLISHED);
                    event.setPublishedOn(LocalDateTime.now());
                }
                case REJECT_EVENT -> {
                    if (event.getState() != EventState.PENDING) {
                        throw new ConflictException("Нельзя изменить опубликованное событие");
                    }
                    event.setState(EventState.CANCELED);
                }
            }
        }
        Event savedEvent = eventRepository.save(event);
        return EventMapper.toFullDto(savedEvent, 0L, 0L);
    }

    @Transactional(readOnly = true)
    public List<EventFullDto> adminFindAll(List<Long> users, List<EventState> states, List<Long> categories,
                                           LocalDateTime start, LocalDateTime end, int from, int size) {
        if (start != null && end != null && start.isAfter(end)) {
            throw new BadRequestException("Некорректный диапазон дат");
        }
        Specification<Event> spec = EventSpecifications.build(users, states, categories, start, end);
        Pageable pageable = PageRequest.of(from / size, size);
        Page<Event> page = eventRepository.findAll(spec, pageable);
        List<Event> events = page.getContent();
        return events.stream()
                .map(event -> EventMapper.toFullDto(event, 0L, 0L))
                .toList();
    }

    @Transactional
    public List<EventShortDto> getEvents(String text,
                                         Long[] categories,
                                         Boolean paid,
                                         LocalDateTime rangeStart,
                                         LocalDateTime rangeEnd,
                                         Boolean onlyAvailable,
                                         Sort sort,
                                         Integer from,
                                         Integer size,
                                         String remoteAddr,
                                         String requestURI) {
        Page<Event> eventPage;
        Pageable pageable = PageRequest.of(from / size, size);

        EndpointHit endpointHit = new EndpointHit("ewm-main-service", requestURI, remoteAddr, LocalDateTime.now());
        statClient.hit(endpointHit);

        if (rangeStart == null) {
            rangeStart = LocalDateTime.now();
        }

        if (categories == null || categories.length == 0) {
            eventPage = eventRepository.searchEventsWithoutCategories(
                    text,
                    paid,
                    rangeStart,
                    rangeEnd,
                    EventState.PUBLISHED,
                    pageable
            );
        } else {
            eventPage = eventRepository.searchEvents(
                    text,
                    Arrays.asList(categories),
                    paid,
                    rangeStart,
                    rangeEnd,
                    EventState.PUBLISHED,
                    pageable
            );
        }

        Comparator<EventShortDto> comparator = switch (sort) {
            case EVENT_DATE -> Comparator.comparing(EventShortDto::getEventDate);

            case VIEWS -> Comparator.comparing(
                    EventShortDto::getViews,
                    Comparator.reverseOrder()
            );
        };

        List<String> uris = eventPage.getContent()
                .stream()
                .map(event -> "/events/" + event.getId())
                .toList();

        LocalDateTime start = eventPage.stream()
                .map(Event::getPublishedOn)
                .filter(Objects::nonNull)
                .min(LocalDateTime::compareTo)
                .orElse(LocalDateTime.now());

        List<ViewStats> stats = statClient.get(
                start.toString(),
                LocalDateTime.now().toString(),
                uris,
                true
        );

        Map<String, Long> viewsMap = stats.stream()
                .collect(Collectors.toMap(
                        ViewStats::getUri,
                        ViewStats::getHits,
                        (first, second) -> second
                ));

        if (!onlyAvailable) {
            return eventPage.stream()
                    .map(event -> EventMapper.toShortDto(
                            event,
                            viewsMap.getOrDefault("/events/" + event.getId(), 0L),
                            Integer.toUnsignedLong(participationRequestRepository
                                    .countByEventIdsAndStatus(
                                            Collections.singleton(event.getId()),
                                            RequestStatus.CONFIRMED
                                    ).size()
                            )
                    ))
                    .sorted(comparator)
                    .toList();
        } else {
            return eventPage.stream()
                    .filter(event -> event.getParticipantLimit() == 0
                            || event.getParticipantLimit() >= Integer.toUnsignedLong(
                            participationRequestRepository.findByEventId(event.getId()).size()))
                    .map(event -> EventMapper.toShortDto(
                            event,
                            viewsMap.getOrDefault("/events/" + event.getId(), 0L),
                            Integer.toUnsignedLong(participationRequestRepository
                                    .countByEventIdsAndStatus(
                                            Collections.singleton(event.getId()),
                                            RequestStatus.CONFIRMED
                                    ).size()
                            )
                    ))
                    .sorted(comparator)
                    .toList();
        }
    }

    @Transactional
    public EventFullDto getEventById(Long eventId, String remoteAddr, String requestURI) {
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new NotFoundException("Событие не найдено."));
        if (event.getState() != EventState.PUBLISHED) {
            throw new NotFoundException("Событие не опубликовано.");
        }
        EndpointHit endpointHit = new EndpointHit("ewm-main-service", requestURI, remoteAddr, LocalDateTime.now());
        statClient.hit(endpointHit);
        return EventMapper.toFullDto(
                event,
                statClient.get(
                                event.getPublishedOn().toString(),
                                LocalDateTime.now().toString(),
                                List.of(requestURI),
                                true
                        )
                        .stream()
                        .findFirst()
                        .map(ViewStats::getHits)
                        .orElse(0L),
                Integer.toUnsignedLong(participationRequestRepository
                        .countByEventIdsAndStatus(
                                Collections.singleton(event.getId()),
                                RequestStatus.CONFIRMED
                        ).size()
                )
        );
    }
}
