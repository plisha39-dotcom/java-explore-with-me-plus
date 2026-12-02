package ewm.repository;

import ewm.model.Event;
import ewm.model.EventState;
import ewm.model.RequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long>,
        JpaSpecificationExecutor<Event> {
    List<Event> findAllByInitiator_Id(Long userId, Pageable pageable);

    Optional<Event> findByIdAndInitiator_Id(Long id, Long initiatorId);

    @Query("""
            SELECT e
            FROM Event e
            WHERE (
                :text IS NULL
                OR :text = ''
                OR LOWER(e.description) LIKE LOWER(CONCAT('%', :text, '%'))
                OR LOWER(e.annotation) LIKE LOWER(CONCAT('%', :text, '%'))
            )
            AND (:paid IS NULL OR e.paid = :paid)
            AND e.eventDate >= :rangeStart
            AND e.eventDate <= :rangeEnd
            AND (:onlyAvailable = FALSE
                OR e.participantLimit = 0
                OR e.participantLimit > (
                    SELECT COUNT(r) FROM ParticipationRequest r
                    WHERE r.event.id = e.id AND r.status = :confirmedStatus))
            AND e.state = :state
            """)
    Page<Event> searchEventsWithoutCategories(
            @Param("text") String text,
            @Param("paid") Boolean paid,
            @Param("rangeStart") LocalDateTime rangeStart,
            @Param("rangeEnd") LocalDateTime rangeEnd,
            @Param("onlyAvailable") Boolean onlyAvailable,
            @Param("confirmedStatus") RequestStatus confirmedStatus,
            @Param("state") EventState state,
            Pageable pageable
    );

    boolean existsByCategory_Id(Long categoryId);

    boolean existsByInitiator_Id(Long initiatorId);

    @Query("select distinct e from Event e "
            + "join fetch e.category "
            + "join fetch e.initiator "
            + "where e.id in :ids")
    List<Event> findAllWithCategoryAndInitiatorByIdIn(@Param("ids") Collection<Long> ids);

    @Query("""
            SELECT e
            FROM Event e
            WHERE (
                :text IS NULL
                OR :text = ''
                OR LOWER(e.description) LIKE LOWER(CONCAT('%', :text, '%'))
                OR LOWER(e.annotation) LIKE LOWER(CONCAT('%', :text, '%'))
            )
            AND (:paid IS NULL OR e.paid = :paid)
            AND e.category.id IN :categories
            AND e.eventDate >= :rangeStart
            AND e.eventDate <= :rangeEnd
            AND (:onlyAvailable = FALSE
                OR e.participantLimit = 0
                OR e.participantLimit > (
                    SELECT COUNT(r) FROM ParticipationRequest r
                    WHERE r.event.id = e.id AND r.status = :confirmedStatus))
            AND e.state = :state
            """)
    Page<Event> searchEvents(
            @Param("text") String text,
            @Param("categories") Collection<Long> categories,
            @Param("paid") Boolean paid,
            @Param("rangeStart") LocalDateTime rangeStart,
            @Param("rangeEnd") LocalDateTime rangeEnd,
            @Param("onlyAvailable") Boolean onlyAvailable,
            @Param("confirmedStatus") RequestStatus confirmedStatus,
            @Param("state") EventState state,
            Pageable pageable
    );
}
