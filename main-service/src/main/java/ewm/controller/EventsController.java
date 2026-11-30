package ewm.controller;

import ewm.dto.EventFullDto;
import ewm.dto.EventShortDto;
import ewm.model.Sort;
import ewm.service.EventService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/events")
@RequiredArgsConstructor
public class EventsController {
    private final EventService eventService;

    @GetMapping
    public List<EventShortDto> getEvents(@RequestParam(required = false) String text,
                                         @RequestParam(required = false) Long[] categories,
                                         @RequestParam(required = false) boolean paid,
                                         @RequestParam(required = false) @DateTimeFormat LocalDateTime rangeStart,
                                         @RequestParam(required = false) @DateTimeFormat LocalDateTime rangeEnd,
                                         @RequestParam(required = false) boolean onlyAvailable,
                                         @RequestParam(defaultValue = "EVENT_DATE") Sort sort,
                                         @RequestParam(required = false) Integer from,
                                         @RequestParam(required = false) Integer size,
                                         HttpServletRequest request) {
        return eventService.getEvents(
                text,
                categories,
                paid,
                rangeStart,
                rangeEnd,
                onlyAvailable,
                sort,
                from,
                size,
                request.getRemoteAddr(),
                request.getRequestURI());
    }

    @GetMapping("/{id}")
    public EventFullDto getEventById(@PathVariable("id") long eventId, HttpServletRequest request) {
        return eventService.getEventById(eventId, request.getRemoteAddr(), request.getRequestURI());
    }
}
