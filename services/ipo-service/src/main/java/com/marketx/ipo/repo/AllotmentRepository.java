package com.marketx.ipo.repo;

import com.marketx.ipo.domain.Allotment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AllotmentRepository extends JpaRepository<Allotment, Long> {
    List<Allotment> findByIpoId(Long ipoId);
}
