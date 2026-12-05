package ewm.mapper;

import ewm.dto.CommentDto;
import ewm.model.Comment;

public class CommentMapper {
    public static CommentDto toCommentDto(Comment comment) {
        return CommentDto.builder()
                .id(comment.getId())
                .authorId(comment.getAuthor().getId())
                .eventId(comment.getEvent().getId())
                .text(comment.getText())
                .createdOn(comment.getCreatedOn())
                .publishedOn(comment.getPublishedOn())
                .state(comment.getState())
                .build();
    }
}