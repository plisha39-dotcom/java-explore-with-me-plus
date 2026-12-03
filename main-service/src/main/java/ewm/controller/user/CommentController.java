package ewm.controller.user;

import ewm.dto.CommentDto;
import ewm.dto.NewCommentDto;
import ewm.dto.UpdateCommentDto;
import ewm.service.CommentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping
@RequiredArgsConstructor
public class CommentController {
    private final CommentService commentService;

    @GetMapping("/comments/{commentId}")
    public CommentDto getComment(
            @PathVariable Long commentId) {
        return commentService.getComment(commentId);
    }

    @GetMapping("/events/{eventId}/comments")
    public List<CommentDto> getCommentsByEvent(
            @PathVariable Long eventId) {
        return commentService.getCommentsByEvent(eventId);
    }

    @PostMapping("/events/{eventId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentDto createComment(
            @PathVariable Long eventId,
            @RequestHeader("X-EWM-USER-ID") Long userId,
            @Valid @RequestBody NewCommentDto newCommentDto) {

        return commentService.createComment(
                eventId,
                userId,
                newCommentDto
        );
    }

    @PatchMapping("/comments/{commentId}")
    public CommentDto updateComment(
            @PathVariable Long commentId,
            @RequestHeader("X-EWM-USER-ID") Long userId,
            @Valid @RequestBody UpdateCommentDto updateCommentDto) {

        return commentService.updateComment(
                commentId,
                userId,
                updateCommentDto
        );
    }

    @DeleteMapping("/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(
            @PathVariable Long commentId,
            @RequestHeader("X-EWM-USER-ID") Long userId) {
        commentService.deleteComment(commentId, userId);
    }
}