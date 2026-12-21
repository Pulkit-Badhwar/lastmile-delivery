package com.quickdrop.delivery.repo;

import com.quickdrop.delivery.order.ProofOfDelivery;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProofRepository extends JpaRepository<ProofOfDelivery, Long> {}
