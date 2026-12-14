package com.treasuryflow.repository;

import com.treasuryflow.entity.RiskRuleConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RiskRuleConfigRepository extends JpaRepository<RiskRuleConfig, Long> {

    Optional<RiskRuleConfig> findByCode(String code);

    List<RiskRuleConfig> findByEnabledTrue();
}
