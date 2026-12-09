package ewm.repository;

import ewm.model.Comment;
import ewm.model.CommentState;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CommentRepository
        extends JpaRepository<Comment, Long> {

    List<Comment> findByEvent_IdAndStateOrderByPublishedOnDesc(
            Long eventId,
            CommentState state,
            Pageable pageable
    );

    boolean existsByAuthor_Id(Long authorId);
}