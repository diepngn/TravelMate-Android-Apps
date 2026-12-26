package com.travelmate.repository;

import com.travelmate.entity.User;
import com.travelmate.entity.UserTravelPreference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserTravelPreferenceRepository extends JpaRepository<UserTravelPreference, Long> {
    Optional<UserTravelPreference> findByUser(User user);
    void deleteByUser(User user);
}
