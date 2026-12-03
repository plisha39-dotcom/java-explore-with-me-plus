package ewm.service;

import ewm.dto.CommentDto;
import ewm.dto.NewCommentDto;
import ewm.dto.UpdateCommentDto;
import ewm.mapper.CommentMapper;
import ewm.model.Comment;
import ewm.model.CommentState;
import ewm.model.Event;
import ewm.model.User;
import ewm.repository.CommentRepository;
import ewm.repository.EventRepository;
import ewm.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentService {
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final EventRepository eventRepository;

    public CommentDto getComment(Long commentId) {
        Comment comment = getCommentOrThrow(commentId);

        if (comment.getState() != CommentState.PUBLISHED) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Комментарий не найден"
            );
        }

        return CommentMapper.toCommentDto(comment);
    }

    public List<CommentDto> getCommentsByEvent(Long eventId) {
        return commentRepository
                .findByEvent_IdAndStateOrderByPublishedOnDesc(
                        eventId,
                        CommentState.PUBLISHED
                )
                .stream()
                .map(CommentMapper::toCommentDto)
                .toList();
    }

    @Transactional
    public CommentDto createComment(
            Long eventId,
            Long userId,
            NewCommentDto newCommentDto
    ) {
        User author = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Пользователь не найден"
                ));

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Событие не найдено"
                ));

        Comment comment = Comment.builder()
                .author(author)
                .event(event)
                .text(newCommentDto.getText())
                .createdOn(LocalDateTime.now())
                .publishedOn(null)
                .state(CommentState.PENDING)
                .build();

        Comment savedComment = commentRepository.save(comment);

        return CommentMapper.toCommentDto(savedComment);
    }

    @Transactional
    public CommentDto updateComment(
            Long commentId,
            Long userId,
            UpdateCommentDto updateCommentDto
    ) {
        Comment comment = getCommentOrThrow(commentId);

        checkAuthor(comment, userId);

        comment.setText(updateCommentDto.getText());
        comment.setState(CommentState.PENDING);
        comment.setPublishedOn(null);

        return CommentMapper.toCommentDto(commentRepository.save(comment));
    }

    @Transactional
    public void deleteComment(Long commentId, Long userId) {
        Comment comment = getCommentOrThrow(commentId);

        checkAuthor(comment, userId);

        commentRepository.delete(comment);
    }

    private Comment getCommentOrThrow(Long commentId) {
        return commentRepository.findById(commentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Комментарий не найден"
                ));
    }

    private void checkAuthor(Comment comment, Long userId) {
        if (!comment.getAuthor().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Вы не автор этого комментария"
            );
        }
    }
}