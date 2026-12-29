package com.projects.springAI.lovable_clone.repository;

import com.projects.springAI.lovable_clone.entity.Plan;
import io.micrometer.observation.ObservationFilter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlanRespository extends JpaRepository<Plan, Long> {

    Optional<Plan> findByStripePriceId(String id);
}
