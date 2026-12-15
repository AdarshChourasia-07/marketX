package com.marketx.ipo.repo;

import com.marketx.ipo.domain.IpoBid;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface IpoBidRepository extends JpaRepository<IpoBid, Long> {
    Optional<IpoBid> findByIpoIdAndUserId(Long ipoId, Long userId);
    List<IpoBid> findByIpoIdAndStatus(Long ipoId, String status);
    List<IpoBid> findByIpoIdOrderByIdAsc(Long ipoId);
    List<IpoBid> findByUserIdOrderByIdDesc(Long userId);

    @Query("select coalesce(sum(b.lots), 0) from IpoBid b where b.ipoId = :ipoId and b.status = 'ACTIVE'")
    long activeLots(Long ipoId);

    @Query("select count(b) from IpoBid b where b.ipoId = :ipoId and b.status = 'ACTIVE'")
    long activeApplicants(Long ipoId);
}
