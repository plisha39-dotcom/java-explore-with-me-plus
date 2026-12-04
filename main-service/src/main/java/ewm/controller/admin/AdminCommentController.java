package ewm.controller.admin;

import ewm.dto.CommentDto;
import ewm.dto.UpdateCommentDto;
import ewm.model.CommentState;
import ewm.service.CommentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminCommentController {
    private final CommentService commentService;

    @PatchMapping("/comments/{commentId}")
    public CommentDto adminUpdateComment(
            @PathVariable Long commentId,
            @Valid @RequestParam CommentState commentState,
            @Valid @RequestBody(required = false) UpdateCommentDto updateCommentDto) {

        return commentService.adminUpdateComment(commentId, updateCommentDto, commentState);
    }
}