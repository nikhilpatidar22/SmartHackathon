package com.smarthackathon.repository;

import com.smarthackathon.entity.Score;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

public interface ScoreRepository extends JpaRepository<Score, UUID> {

    @Override
    @EntityGraph(attributePaths = {
            "judgeAssignment", "judgeAssignment.hackathon",
            "judgeAssignment.judge", "judgeAssignment.project", "criterion"})
    Optional<Score> findById(UUID id);

    @EntityGraph(attributePaths = {"criterion", "judgeAssignment.judge"})
    Page<Score> findByJudgeAssignmentId(UUID judgeAssignmentId, Pageable pageable);

    @EntityGraph(attributePaths = {"criterion", "judgeAssignment.judge"})
    Page<Score> findByJudgeAssignmentProjectId(UUID projectId, Pageable pageable);

    @EntityGraph(attributePaths = {"criterion", "judgeAssignment.judge"})
    Optional<Score> findByJudgeAssignmentIdAndCriterionId(UUID judgeAssignmentId, UUID criterionId);

    /** Highest score ever awarded for a criterion, or null when unscored. */
    @Query("SELECT MAX(s.score) FROM Score s WHERE s.criterion.id = :criterionId")
    BigDecimal findMaxScoreByCriterionId(@Param("criterionId") UUID criterionId);

    /** Every score in a hackathon, for leaderboard aggregation. */
    @Query("""
            SELECT s FROM Score s
            JOIN FETCH s.criterion
            JOIN FETCH s.judgeAssignment ja
            JOIN FETCH ja.project p
            JOIN FETCH p.team
            WHERE ja.hackathon.id = :hackathonId
            """)
    java.util.List<Score> findAllByJudgeAssignmentHackathonId(@Param("hackathonId") UUID hackathonId);
}
