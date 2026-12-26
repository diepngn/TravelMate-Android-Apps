package com.travelmate.repository;

import com.travelmate.entity.RoomChildAgeRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RoomChildAgeRuleRepository extends JpaRepository<RoomChildAgeRule, Long> {
    List<RoomChildAgeRule> findByRoom_IdOrderByMinAgeInclusiveAscIdAsc(Long roomId);

    List<RoomChildAgeRule> findByRoom_IdOrderByMinAgeInclusiveAsc(Long roomId);

    List<RoomChildAgeRule> findByRoom_IdInOrderByRoom_IdAscMinAgeInclusiveAsc(List<Long> roomIds);

    void deleteByRoom_Id(Long roomId);
}
