package ewm.service;

import ewm.dto.CommentDto;
import ewm.dto.NewCommentDto;
import ewm.dto.UpdateCommentDto;
import ewm.exception.ConflictException;
import ewm.exception.NotFoundException;
import ewm.mapper.CommentMapper;
import ewm.model.Comment;
import ewm.model.CommentState;
import ewm.model.Event;
import ewm.model.EventState;
import ewm.model.User;
import ewm.repository.CommentRepository;
import ewm.repository.EventRepository;
import ewm.repository.OffsetBasedPageRequest;
import ewm.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
            throw new NotFoundException(
                    "Комментарий не найден"
            );
        }

        return CommentMapper.toCommentDto(comment);
    }

    public List<CommentDto> getCommentsByEvent(Long eventId, int from, int size) {
        Pageable pageable = new OffsetBasedPageRequest(from, size, Sort.by(Sort.Direction.ASC, "id"));
        return commentRepository
                .findByEvent_IdAndStateOrderByPublishedOnDesc(
                        eventId,
                        CommentState.PUBLISHED,
                        pageable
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
                                    .orElseThrow(() -> new NotFoundException(
                                            "Пользователь не найден"
                                    ));

        Event event = eventRepository.findById(eventId)
                                     .orElseThrow(() -> new NotFoundException(
                                             "Событие не найдено"
                                     ));
        if (event.getState() != EventState.PUBLISHED) {
            throw new ConflictException("Нельзя оставить комментарий к неопубликованному событию");
        }

        Comment comment = Comment.builder()
                                 .author(author)
                                 .event(event)
                                 .text(newCommentDto.getText())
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
                                .orElseThrow(() -> new NotFoundException(
                                        "Комментарий не найден"
                                ));
    }

    private void checkAuthor(Comment comment, Long userId) {
        if (!comment.getAuthor().getId().equals(userId)) {
            throw new NotFoundException(
                    "Вы не автор этого комментария"
            );
        }
    }

    @Transactional
    public CommentDto adminUpdateComment(
            Long commentId,
            UpdateCommentDto updateCommentDto) {
        Comment comment = getCommentOrThrow(commentId);
        if (updateCommentDto.getText() != null) {
            comment.setText(updateCommentDto.getText());
        }
        if (updateCommentDto.getStateAction() != null) {
            switch (updateCommentDto.getStateAction()) {
                case PUBLISH_EVENT -> {
                    if (comment.getState() != CommentState.PENDING) {
                        throw new ConflictException("Нельзя опубликовать опубликованный/отменённый комментарий");
                    }
                    comment.setState(CommentState.PUBLISHED);
                    comment.setPublishedOn(LocalDateTime.now());
                }
                case REJECT_EVENT -> {
                    if (comment.getState() != CommentState.PENDING) {
                        throw new ConflictException("Нельзя отменить опубликованный/отменённый комментарий");
                    }
                    comment.setState(CommentState.CANCELED);
                }
            }
        }

        return CommentMapper.toCommentDto(commentRepository.save(comment));
    }
}