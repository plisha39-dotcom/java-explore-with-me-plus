package ewm.service;

import ewm.controller.RequestController;
import ewm.dto.EventRequestStatusUpdateRequest;
import ewm.dto.EventRequestStatusUpdateResult;
import ewm.dto.ParticipationRequestDto;
import ewm.exception.ConflictException;
import ewm.model.RequestStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@WebMvcTest(RequestController.class)
public class RequestControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private RequestService requestService;

    @Test
    void getUserRequests_shouldReturnOk() throws Exception {
        Long userId = 1L;

        when(requestService.getUserRequests(userId))
                .thenReturn(List.of());

        mockMvc.perform(get("/users/{userId}/requests", userId))
                .andExpect(status().isOk())
                .andExpect(content().string("[]"));

        verify(requestService).getUserRequests(userId);
    }

    @Test
    void createRequest_shouldReturnCreated() throws Exception {
        Long userId = 1L;
        Long eventId = 10L;

        ParticipationRequestDto dto = ParticipationRequestDto.builder()
                .id(100L)
                .event(eventId)
                .requester(userId)
                .status(RequestStatus.PENDING)
                .created(LocalDateTime.now())
                .build();

        when(requestService.createRequest(userId, eventId))
                .thenReturn(dto);

        mockMvc.perform(post("/users/{userId}/requests", userId)
                        .param("eventId", eventId.toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.status").value("PENDING"));

        verify(requestService).createRequest(userId, eventId);
    }

    @Test
    void cancelRequest_shouldReturnOk() throws Exception {
        Long userId = 1L;
        Long eventId = 10L;
        Long requestId = 100L;

        ParticipationRequestDto dto = ParticipationRequestDto.builder()
                .id(requestId)
                .event(eventId)
                .requester(userId)
                .status(RequestStatus.CANCELED)
                .created(LocalDateTime.now())
                .build();

        when(requestService.cancelRequest(userId, 100L))
                .thenReturn(dto);

        mockMvc.perform(patch(
                        "/users/{userId}/requests/{requestId}/cancel",
                        userId, requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));

        verify(requestService).cancelRequest(userId, requestId);
    }

    @Test
    void getEventRequests_shouldReturnOk() throws Exception {
        Long userId = 1L;
        Long eventId = 10L;

        when(requestService.getEventRequests(userId, eventId))
                .thenReturn(List.of());

        mockMvc.perform(get("/users/{userId}/events/{eventId}/requests", userId, eventId))
                .andExpect(status().isOk())
                .andExpect(content().string("[]"));

        verify(requestService).getEventRequests(userId, eventId);
    }

    @Test
    void updateRequestStatus_shouldReturnOk() throws Exception {
        Long userId = 1L;
        Long eventId = 10L;
        Long requestId = 100L;
        EventRequestStatusUpdateResult result = new EventRequestStatusUpdateResult();

        ParticipationRequestDto dto = ParticipationRequestDto.builder()
                .id(requestId)
                .event(eventId)
                .requester(userId)
                .status(RequestStatus.CONFIRMED)
                .created(LocalDateTime.now())
                .build();

        result.setConfirmedRequests(List.of(dto));
        result.setRejectedRequests(List.of());

        when(requestService.updateRequestStatus(
                eq(userId),
                eq(eventId),
                any(EventRequestStatusUpdateRequest.class)))
                .thenReturn(result);

        mockMvc.perform(patch(
                        "/users/{userId}/events/{eventId}/requests",
                        userId, eventId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestIds\": [100, 101], \"status\": \"CONFIRMED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedRequests[0].status")
                        .value("CONFIRMED"));

        verify(requestService).updateRequestStatus(
                eq(userId),
                eq(eventId),
                any(EventRequestStatusUpdateRequest.class)
        );
    }

    @Test
    void createRequest_shouldReturnConflict() throws Exception {
        Long userId = 1L;
        Long eventId = 10L;

        when(requestService.createRequest(userId, eventId))
                .thenThrow(new ConflictException(
                        "The user has already applied for the event"
                ));

        mockMvc.perform(post("/users/{userId}/requests", userId)
                        .param("eventId", eventId.toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("The user has already applied for the event"));

        verify(requestService).createRequest(userId, eventId);
    }
}
