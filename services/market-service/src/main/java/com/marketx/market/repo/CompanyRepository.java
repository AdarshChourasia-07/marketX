package com.marketx.market.repo;

import com.marketx.market.domain.Company;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompanyRepository extends JpaRepository<Company, Long> {
    Optional<Company> findBySymbol(String symbol);
    boolean existsBySymbol(String symbol);
    List<Company> findByStatusIn(List<String> statuses);
    List<Company> findByStatusOrderBySymbol(String status);
    List<Company> findAllByOrderBySymbol();
}
