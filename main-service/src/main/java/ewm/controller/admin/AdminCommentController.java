package ewm.controller.admin;

import ewm.dto.CommentDto;
import ewm.dto.UpdateCommentDto;
import ewm.service.CommentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminCommentController {
    private final CommentService commentService;

    @PatchMapping("/comments/{commentId}")
    public CommentDto adminUpdateComment(
            @PathVariable Long commentId,
            @Valid @RequestBody(required = false) UpdateCommentDto updateCommentDto) {

        return commentService.adminUpdateComment(commentId, updateCommentDto);
    }
}