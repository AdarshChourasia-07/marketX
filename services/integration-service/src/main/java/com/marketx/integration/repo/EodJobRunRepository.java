package com.marketx.integration.repo;

import com.marketx.integration.domain.EodJobRun;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EodJobRunRepository extends JpaRepository<EodJobRun, Long> {
    Page<EodJobRun> findAllByOrderByIdDesc(Pageable pageable);
}
