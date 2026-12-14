package com.trading.backend.portfolio;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PositionRepository extends JpaRepository<Position, Long> {

    Optional<Position> findByUserIdAndSymbol(Long userId, String symbol);

    List<Position> findByUserIdAndQuantityGreaterThanOrderBySymbolAsc(Long userId, int minQuantity);
}
