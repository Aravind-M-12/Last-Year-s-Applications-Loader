package com.example.applicationsloader.repository;

import com.example.applicationsloader.model.Application;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link Application}.
 */
public interface ApplicationRepository extends JpaRepository<Application, Long> {

    boolean existsByExternalApplicationId(String externalApplicationId);

    Optional<Application> findByExternalApplicationId(String externalApplicationId);

    List<Application> findAllByOrderByIdDesc();
}
